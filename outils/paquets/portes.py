"""Préparation de la couche « portes » : où une voie praticable passe du reste du Québec au territoire public libre.

Demande l'étape « sources » (STF et TRQ). « Libre » a le même sens que dans l'application : statutTenure, hors de tout
territoire du TRQ. Une simple intersection marquerait chaque pont et chaque chalet enclavé. Le réseau est donc coupé aux
limites, et une porte n'est gardée que si son côté extérieur rejoint assez de vraies routes sans passer par ce territoire.
"""
import collections
import itertools
import json
import math
import multiprocessing
import os

from commun import TRAVAIL, executer, nouveau
from sources import STF, TRQ
from territoire import CATEGORIES

# Modes publics sans restriction connue, comme MODES_LIBRES dans Statut.kt : codes.json vérifie les deux.
MODES_LIBRES = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 13, 14, 28, 48, 55, 58, 64, 65, 66, 68, 69, 70, 79, 80, 81}
MODES_EAU = (52, 99)
MODES_CATEGORIE_I = (26, 36)  # Codés PR, mais jamais « Terrain privé ».

LIBRE, EAU = "libre", "eau"
PRIVE, PARTICULIER = "Terrain privé", "Territoire à statut particulier"
SANS_NOM = "Zec, parc ou autre territoire"

PROJECTION = "EPSG:3798"  # Celle du RQTT, en mètres.
BLOC = 40_000  # m : un bloc par tâche
MAILLE = 5_000  # m : les polygones y sont découpés, sinon certains ont des centaines de milliers de sommets
ROUTES_MINIMUM = 2_000  # m de vraies routes du côté extérieur. Moins : une enclave dans le territoire public.
LIBRE_MINIMUM = 250  # m de voies praticables du côté libre. Moins : un écart entre le tracé et la limite.
DIRECTION = 60  # m de voie, du côté libre, qui donnent la direction de la porte
ECART = 300  # m : les traversées plus proches, entre les deux mêmes réseaux, sont une seule porte

TERRAINS = TRAVAIL / "portes-terrains.gpkg"
SORTIE = TRAVAIL / "portes-points.geojsonl"

Voie = collections.namedtuple("Voie", "classe etat gestion nom numero")
# « vers » : point de la voie, un peu plus loin du côté libre.
Porte = collections.namedtuple("Porte", "x y vers voie avant")


def _terrains():
    """STF et TRQ dans une seule table, avec « k » : libre, eau, ou ce qu'on lit dans la fiche."""
    # -segmentize, dans l'unité de chaque source : sans points intermédiaires, un long côté droit se déplace à la conversion.
    modes = "CAST(MODE_GEST AS INTEGER)"
    commun = ("-t_srs", PROJECTION, "-makevalid", "-nln", "terrains", "-nlt", "GEOMETRY", "-dialect", "SQLITE")
    with nouveau(TERRAINS) as partiel:
        executer("ogr2ogr", "-q", "-f", "GPKG", partiel, STF, *commun, "-segmentize", "500", "-lco", "GEOMETRY_NAME=geom",
                 "-sql", f"""
            SELECT geom, CASE WHEN DOMANIALIT = 'PU' AND {modes} IN ({", ".join(map(str, sorted(MODES_LIBRES)))}) THEN '{LIBRE}'
                              WHEN {modes} IN {MODES_EAU} THEN '{EAU}'
                              WHEN DOMANIALIT = 'PR' AND {modes} NOT IN {MODES_CATEGORIE_I} THEN '{PRIVE}'
                              ELSE '{PARTICULIER}' END AS k FROM STF_STF""")
        executer("ogr2ogr", "-q", "-append", partiel, TRQ, *commun, "-segmentize", "0.002", "-sql", " UNION ALL ".join(
            f"SELECT Shape AS geom, coalesce(nullif(TRQ_NM_TER, ''), '{SANS_NOM}') AS k FROM {c}" for c in CATEGORIES))


def _rang(terrain):
    """Là où des polygones se chevauchent, le plus petit rang l'emporte. « Libre » est donc le dernier."""
    return {PRIVE: 0, PARTICULIER: 2, EAU: 3, LIBRE: 4}.get(terrain, 1)


def distances(points):
    return [0, *itertools.accumulate(math.dist(a, b) for a, b in zip(points, points[1:]))]


def mesure(points, cumul, p):
    """Distance entre le début de la ligne et l'endroit de la ligne le plus proche de [p]."""
    proche = (math.inf, 0)
    for a, b, debut in zip(points, points[1:], cumul):
        dx, dy = b[0] - a[0], b[1] - a[1]
        carre = dx * dx + dy * dy
        t = max(0, min(1, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / carre)) if carre else 0
        proche = min(proche, (math.dist((a[0] + t * dx, a[1] + t * dy), p), debut + t * math.sqrt(carre)))
    return proche[1]


def endroit(points, cumul, distance):
    for a, b, debut, fin in zip(points, points[1:], cumul, cumul[1:]):
        if fin >= distance and fin > debut:
            t = (distance - debut) / (fin - debut)
            return a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1])
    return points[-1]


def sections(longueur, morceaux):
    """[(début, fin, terrain)] sans trou ni chevauchement. Terrain nul : aucune donnée."""
    coupes = sorted({0, longueur, *(round(m, 2) for debut, fin, _ in morceaux for m in (debut, fin) if m < longueur)})
    suite = []
    for debut, fin in zip(coupes, coupes[1:]):
        milieu = (debut + fin) / 2
        terrain = min((k for a, b, k in morceaux if a <= milieu <= b), key=_rang, default=None)
        if suite and (suite[-1][2] == terrain or fin - debut < 0.05):
            suite[-1] = (suite[-1][0], fin, suite[-1][2])
        else:
            suite.append((debut, fin, terrain))
    return suite


def _lignes(geometrie):
    if geometrie.GetGeometryCount():
        for i in range(geometrie.GetGeometryCount()):
            yield from _lignes(geometrie.GetGeometryRef(i))
    elif geometrie.GetGeometryName() == "LINESTRING":
        yield [p[:2] for p in geometrie.GetPoints()]


def _rectangle(x, y, cote):
    from osgeo import ogr
    return ogr.CreateGeometryFromWkt(
        f"POLYGON(({x} {y},{x + cote} {y},{x + cote} {y + cote},{x} {y + cote},{x} {y}))")


def _decouper(polygone, x, y, cote, utiles, terrain, mailles):
    """Découpe en quatre, puis encore, jusqu'à MAILLE. Une maille sans aucune voie est laissée de côté."""
    ouest, est, sud, nord = polygone.GetEnvelope()
    if polygone.IsEmpty() or est < x or ouest > x + cote or nord < y or sud > y + cote:
        return
    if not any(x <= i * MAILLE < x + cote and y <= j * MAILLE < y + cote for i, j in utiles):
        return
    morceau = polygone.Intersection(_rectangle(x, y, cote))
    if cote <= MAILLE:
        if not morceau.IsEmpty():
            mailles[round(x / MAILLE), round(y / MAILLE)].append(
                (terrain, morceau, morceau.CreatePreparedGeometry(), morceau.GetEnvelope()))
        return
    demi = cote / 2
    for dx in (0, demi):
        for dy in (0, demi):
            _decouper(morceau, x + dx, y + dy, demi, utiles, terrain, mailles)


def _mailles_de(points):
    x, y = zip(*points)
    return itertools.product(range(math.floor(min(x) / MAILLE), math.floor(max(x) / MAILLE) + 1),
                             range(math.floor(min(y) / MAILLE), math.floor(max(y) / MAILLE) + 1))


def _bloc(tache):
    """Toutes les voies praticables dont le coin sud-ouest est dans ce bloc : [(voie, points, sections)]."""
    from osgeo import ogr
    ogr.UseExceptions()
    source, colonne, rangee = tache
    x, y = colonne * BLOC, rangee * BLOC
    with ogr.Open(source) as fichier:
        voies = fichier.GetLayerByName("Reseau_routier")
        voies.SetAttributeFilter("CarRte IN ('OUI', 'NON') AND Gestion IS NOT 'Privé' AND CaractRte IS NOT 'Fermée'")
        voies.SetSpatialFilterRect(x, y, x + BLOC, y + BLOC)
        lues = []
        for v in voies:
            ouest, _, sud, _ = v.GetGeometryRef().GetEnvelope()
            if (math.floor(ouest / BLOC), math.floor(sud / BLOC)) == (colonne, rangee):
                voie = Voie(v["ClsRte"], v["CarRte"], v["Gestion"], v["NomRte"], v["NoRte"] or v["No_Chefor"])
                lues += [(voie, points) for points in _lignes(v.GetGeometryRef())]
    if not lues:
        return []
    utiles = {maille for _, points in lues for maille in _mailles_de(points)}
    i, j = zip(*utiles)
    # Une voie peut déborder du bloc : le carré découpé couvre toutes les siennes.
    origine_x, origine_y = min(i) * MAILLE, min(j) * MAILLE
    cote = MAILLE * 2 ** math.ceil(math.log2(max(max(i) - min(i), max(j) - min(j)) + 1))
    mailles = collections.defaultdict(list)
    with ogr.Open(str(TERRAINS)) as fichier:
        terrains = fichier.GetLayerByName("terrains")
        terrains.SetSpatialFilterRect(origine_x, origine_y, origine_x + cote, origine_y + cote)
        for t in terrains:
            _decouper(t.GetGeometryRef(), origine_x, origine_y, cote, utiles, t["k"], mailles)
    resultat = []
    for voie, points in lues:
        cumul = distances(points)
        if not cumul[-1]:
            continue
        ligne = ogr.Geometry(ogr.wkbLineString)
        for p in points:
            ligne.AddPoint_2D(*p)
        ouest, est, sud, nord = ligne.GetEnvelope()
        morceaux = []
        for maille in _mailles_de(points):
            for terrain, polygone, prepare, (o, e, s, n) in mailles.get(maille, ()):
                if o > est or e < ouest or s > nord or n < sud or not prepare.Intersects(ligne):
                    continue
                if prepare.Contains(ligne):
                    morceaux.append((0, cumul[-1], terrain))
                    continue
                for partie in _lignes(ligne.Intersection(polygone)):
                    bouts = sorted((mesure(points, cumul, partie[0]), mesure(points, cumul, partie[-1])))
                    morceaux.append((*bouts, terrain))
        resultat.append((voie, points, sections(cumul[-1], morceaux)))
    return resultat


def vraie_route(voie):
    """Une route ou une rue entretenue, et non un chemin forestier ou d'accès aux ressources."""
    return bool(voie.classe) and not voie.classe.startswith("Accès") and voie.classe not in ("Sans classe", "Rue piétonne")


class Reseau:
    """Voies reliées par leurs bouts, séparément du côté libre et du côté extérieur."""

    def __init__(self, voies):
        self.parents = {}
        self.libre = collections.Counter()
        self.routes = collections.Counter()
        self.passages = []  # (nœud extérieur, nœud libre, porte)
        longueurs, bouts = [], collections.defaultdict(dict)
        for numero, (voie, points, suite) in enumerate(voies):
            cumul = distances(points)
            for rang, (debut, fin, terrain) in enumerate(suite):
                cote = terrain == LIBRE
                noeuds = [(cote, numero, rang), (cote, numero, rang + 1)]
                for i, bout, extreme in ((0, points[0], rang == 0), (1, points[-1], rang == len(suite) - 1)):
                    if extreme:
                        jonction = round(bout[0]), round(bout[1])
                        noeuds[i] = (cote, *jonction, "bout")
                        loin = min(fin, debut + DIRECTION) if i == 0 else max(debut, fin - DIRECTION)
                        bouts[jonction].setdefault(cote, (noeuds[i], bout, endroit(points, cumul, loin), voie, terrain))
                self._relier(*noeuds)
                longueurs.append((noeuds[0], fin - debut, cote, vraie_route(voie) and terrain != EAU))
                if rang and (suite[rang - 1][2] == LIBRE) != cote:
                    precedent = suite[rang - 1]
                    loin = min(fin, debut + DIRECTION) if cote else max(precedent[0], debut - DIRECTION)
                    porte = Porte(*endroit(points, cumul, debut), endroit(points, cumul, loin), voie,
                                  precedent[2] if cote else terrain)
                    self.passages.append(((False, numero, rang), (True, numero, rang), porte))
        # La limite tombe exactement où deux voies se rejoignent.
        for cotes in bouts.values():
            if len(cotes) == 2:
                dehors, dedans = cotes[False], cotes[True]
                self.passages.append((dehors[0], dedans[0], Porte(*dedans[1], *dedans[2:4], dehors[4])))
        for noeud, longueur, cote, route in longueurs:
            if cote:
                self.libre[self._racine(noeud)] += longueur
            elif route:
                self.routes[self._racine(noeud)] += longueur

    def _racine(self, noeud):
        parents = self.parents
        while (parent := parents.setdefault(noeud, noeud)) != noeud:
            parents[noeud] = parents[parent]
            noeud = parent
        return noeud

    def _relier(self, a, b):
        self.parents[self._racine(a)] = self._racine(b)

    def portes(self):
        gardees = collections.defaultdict(list)
        # Une voie praticable à deux roues motrices passe d'abord, puis une vraie route.
        for dehors, dedans, porte in sorted(
                self.passages, key=lambda p: (p[2].voie.etat != "OUI", not vraie_route(p[2].voie), p[2].x, p[2].y)):
            exterieur, interieur = self._racine(dehors), self._racine(dedans)
            if self.routes[exterieur] < ROUTES_MINIMUM or self.libre[interieur] < LIBRE_MINIMUM or porte.voie.classe == "Autoroute":
                continue
            voisines = gardees[exterieur, interieur]
            if all(math.dist((porte.x, porte.y), (p.x, p.y)) >= ECART for p in voisines):
                voisines.append(porte)
        return [porte for groupe in gardees.values() for porte in groupe]


def cap(longitude, latitude, vers_longitude, vers_latitude):
    """Direction du territoire, en seizièmes de tour depuis le nord, dans le sens des aiguilles d'une montre."""
    est = (vers_longitude - longitude) * math.cos(math.radians(latitude))
    return round(math.degrees(math.atan2(est, vers_latitude - latitude)) / 22.5) % 16


def attributs(porte):
    """Champs lus par la recette, sauf la direction. Un champ vide n'a pas de ligne dans la fiche."""
    voie = porte.voie
    return {"classe": voie.etat, "voie": voie.classe or "Chemin forestier ou d'accès", "nom": voie.nom or None,
            "no": str(voie.numero) if voie.numero else None, "avant": None if porte.avant == EAU else porte.avant}


def preparer(source):
    """Écrit les portes de tout le Québec et retourne le fichier que lit la requête de la recette."""
    from osgeo import ogr, osr
    ogr.UseExceptions()
    _terrains()
    with ogr.Open(str(source)) as fichier:
        ouest, est, sud, nord = fichier.GetLayerByName("Reseau_routier").GetExtent()
    blocs = [(str(source), i, j) for i in range(math.floor(ouest / BLOC), math.floor(est / BLOC) + 1)
             for j in range(math.floor(sud / BLOC), math.floor(nord / BLOC) + 1)]
    with multiprocessing.get_context("spawn").Pool(max(1, min(8, os.cpu_count() - 2))) as taches:
        voies = [voie for bloc in taches.imap(_bloc, blocs, chunksize=1) for voie in bloc]
    reseau = Reseau(voies)
    portes = reseau.portes()
    print(f"{len(voies)} voies praticables, {len(reseau.passages)} passages de la limite, {len(portes)} portes", flush=True)
    degres = osr.SpatialReference()
    degres.ImportFromEPSG(4326)
    metres = osr.SpatialReference()
    metres.SetFromUserInput(PROJECTION)
    for reference in (degres, metres):
        reference.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    conversion = osr.CoordinateTransformation(metres, degres)
    with nouveau(SORTIE) as partiel, open(partiel, "w", encoding="utf-8") as sortie:
        for porte in portes:
            x, y, _ = conversion.TransformPoint(porte.x, porte.y)
            direction = cap(x, y, *conversion.TransformPoint(*porte.vers)[:2])
            point = {"type": "Point", "coordinates": [round(x, 6), round(y, 6)]}
            sortie.write(json.dumps({"type": "Feature", "properties": attributs(porte) | {"cap": direction}, "geometry": point}, ensure_ascii=False) + "\n")
    TERRAINS.unlink()
    return SORTIE
