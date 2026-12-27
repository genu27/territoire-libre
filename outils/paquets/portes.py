"""Préparation de la couche « portes » : où l'on entre dans le territoire public libre sans traverser de terrain privé.

Demande l'étape « sources » (STF et TRQ). « Libre » a le même sens que dans l'application : statutTenure, hors de tout
territoire du TRQ. Deux sortes de portes : un chemin qui part du réseau atteignable et entre dans ce territoire, même quand
la route publique d'où il part y est déjà, et une route publique qui franchit la limite. Le réseau atteignable comprend les
routes publiques, peu importe à qui sont les terrains voisins, et les chemins hors des terrains privés.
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
# Terres de catégorie I, réserves indiennes et terrains fédéraux : comme un terrain privé, on ne les traverse pas par un chemin.
MODES_RESERVES = (26, 36, 90, 91, 92, 93, 94, 95, 96)

LIBRE, EAU = "libre", "eau"
PRIVE, PARTICULIER = "privé", "Territoire à statut particulier"
SANS_NOM = "Zec, parc ou autre territoire"

PROJECTION = "EPSG:3798"  # Celle du RQTT, en mètres.
BLOC = 40_000  # m : un bloc par tâche
MAILLE = 5_000  # m : les polygones y sont découpés, sinon certains ont des centaines de milliers de sommets
ROUTES_MINIMUM = 2_000  # m de routes publiques reliées. Moins : un bout de réseau isolé.
DEHORS_MINIMUM = 250  # m de voies hors du territoire libre avant une porte de route. Moins : un écart de tracé, ou un lot isolé.
LIBRE_MINIMUM = 250  # m de voies du côté libre. Moins : une entrée de cour, ou un écart entre le tracé et la limite.
DIRECTION = 60  # m de voie, du côté libre, qui donnent la direction de la porte
ECART_CHEMINS, ECART_ROUTES = 150, 300  # m : les portes plus proches, vers le même réseau, n'en font qu'une

TERRAINS = TRAVAIL / "portes-terrains.gpkg"
SORTIE = TRAVAIL / "portes-points.geojsonl"

Voie = collections.namedtuple("Voie", "classe etat prive nom numero")
# « vers » : point de la voie, un peu plus loin du côté libre.
ETATS = ["OUI", "NON", "INC"]  # Du meilleur au moins sûr.

Porte = collections.namedtuple("Porte", "x y vers voie origine")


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
                              WHEN DOMANIALIT <> 'PU' OR {modes} IN {MODES_RESERVES} THEN '{PRIVE}'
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
    """Toutes les voies, sauf les impraticables, dont le coin sud-ouest est dans ce bloc : [(voie, points, sections)]."""
    from osgeo import ogr
    ogr.UseExceptions()
    source, colonne, rangee = tache
    x, y = colonne * BLOC, rangee * BLOC
    with ogr.Open(source) as fichier:
        voies = fichier.GetLayerByName("Reseau_routier")
        voies.SetAttributeFilter("CarRte IN ('OUI', 'NON', 'INC') AND CaractRte IS NOT 'Fermée'")
        voies.SetSpatialFilterRect(x, y, x + BLOC, y + BLOC)
        lues = []
        for v in voies:
            ouest, _, sud, _ = v.GetGeometryRef().GetEnvelope()
            if (math.floor(ouest / BLOC), math.floor(sud / BLOC)) == (colonne, rangee):
                voie = Voie(v["ClsRte"], v["CarRte"], v["Gestion"] == "Privé" or v["CaractRte"] == "Chemin privé",
                            v["NomRte"], v["NoRte"] or v["No_Chefor"])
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


def route_publique(voie):
    """Une route ou une rue publique, et non un chemin forestier ou d'accès aux ressources."""
    return (bool(voie.classe) and not voie.prive and not voie.classe.startswith("Accès")
            and voie.classe not in ("Sans classe", "Rue piétonne"))


ROUTE_LIBRE, ROUTE_HORS, CHEMIN_LIBRE, CHEMIN_HORS = range(4)
# Réseaux de voies reliées par leurs bouts, et les genres de sections qui les forment.
ATTEIGNABLE, EXTERIEUR, INTERIEUR, CHEMINS = range(4)
RESEAUX = {ATTEIGNABLE: (ROUTE_LIBRE, ROUTE_HORS, CHEMIN_HORS), EXTERIEUR: (ROUTE_HORS, CHEMIN_HORS),
           INTERIEUR: (ROUTE_LIBRE, CHEMIN_LIBRE), CHEMINS: (CHEMIN_LIBRE,)}


def genre(voie, terrain):
    """Nul pour une section par où l'on ne doit pas passer, ou dont on ne sait pas si elle mène plus loin."""
    if voie.prive:
        return None
    if route_publique(voie):
        return ROUTE_LIBRE if terrain == LIBRE else ROUTE_HORS
    if terrain == LIBRE:
        return CHEMIN_LIBRE
    return None if terrain in (PRIVE, None) or voie.etat == "INC" else CHEMIN_HORS


class Reseau:
    def __init__(self, voies):
        self.parents = {}
        self.longueurs = collections.Counter()  # INTERIEUR et CHEMINS : toutes les voies. Sinon, les routes publiques.
        self.noeuds = collections.defaultdict(dict)  # {nœud: {genre: (voie, terrain, x, y, vers)}}
        bouts = []
        for numero, (voie, points, suite) in enumerate(voies):
            cumul = None
            for rang, (debut, fin, terrain) in enumerate(suite):
                sorte = genre(voie, terrain)
                if sorte is None:
                    continue
                cumul = cumul or distances(points)
                premier = self._noeud(points[0]) if rang == 0 else (numero, rang, None)
                dernier = self._noeud(points[-1]) if rang == len(suite) - 1 else (numero, rang + 1, None)
                for noeud, ici, loin in ((premier, debut, min(fin, debut + DIRECTION)), (dernier, fin, max(debut, fin - DIRECTION))):
                    connue = self.noeuds[noeud].get(sorte)
                    if connue is None or ETATS.index(voie.etat) < ETATS.index(connue[0].etat):
                        self.noeuds[noeud][sorte] = (voie, terrain, *endroit(points, cumul, ici), endroit(points, cumul, loin))
                for reseau, sortes in RESEAUX.items():
                    if sorte in sortes:
                        self._relier((reseau, premier), (reseau, dernier))
                        if reseau in (INTERIEUR, CHEMINS) or sorte in (ROUTE_LIBRE, ROUTE_HORS) and terrain != EAU:
                            bouts.append(((reseau, premier), fin - debut))
        for noeud, longueur in bouts:
            self.longueurs[self._racine(noeud)] += longueur

    @staticmethod
    def _noeud(point):
        return round(point[0]), round(point[1]), "bout"

    def _racine(self, noeud):
        parents = self.parents
        while (parent := parents.setdefault(noeud, noeud)) != noeud:
            parents[noeud] = parents[parent]
            noeud = parent
        return noeud

    def _relier(self, a, b):
        self.parents[self._racine(a)] = self._racine(b)

    def _porte(self, noeud, sortes):
        """(réseaux reliés, écart, porte), ou None si l'on n'entre pas ici dans le territoire libre."""
        origines = [sortes[s] for s in (ROUTE_LIBRE, ROUTE_HORS, CHEMIN_HORS) if s in sortes]
        if CHEMIN_LIBRE in sortes and origines:
            entree, dehors, dedans, ecart = sortes[CHEMIN_LIBRE], ATTEIGNABLE, CHEMINS, ECART_CHEMINS
        elif ROUTE_LIBRE in sortes and len(origines) > 1:
            entree, dehors, dedans, ecart = sortes[ROUTE_LIBRE], EXTERIEUR, INTERIEUR, ECART_ROUTES
            origines = origines[1:]
        else:
            return None
        # Une enclave privée compte aussi : on en sort pour entrer dans le territoire libre. Seul le réseau entier doit être assez long.
        atteignable = self._racine((ATTEIGNABLE, noeud))
        dehors, dedans = self._racine((dehors, noeud)), self._racine((dedans, noeud))
        if (self.longueurs[atteignable] < ROUTES_MINIMUM or self.longueurs[dehors] < DEHORS_MINIMUM
                or self.longueurs[dedans] < LIBRE_MINIMUM or entree[0].classe == "Autoroute"):
            return None
        voie, _, x, y, vers = entree
        return (dehors, dedans), ecart, Porte(x, y, vers, voie, origine(*origines[0][:2], voie))

    def portes(self):
        trouvees = [porte for noeud, sortes in self.noeuds.items() if (porte := self._porte(noeud, sortes))]
        gardees = collections.defaultdict(list)
        # La voie en meilleur état d'abord.
        for reseaux, ecart, porte in sorted(trouvees, key=lambda p: (ETATS.index(p[2].voie.etat), p[2].x, p[2].y)):
            # Des cases d'un écart de côté : seules les voisines peuvent être trop proches.
            i, j = math.floor(porte.x / ecart), math.floor(porte.y / ecart)
            if all(math.dist((porte.x, porte.y), autre) >= ecart for a in (-1, 0, 1) for b in (-1, 0, 1)
                   for autre in gardees.get((reseaux, i + a, j + b), ())):
                gardees[reseaux, i, j].append((porte.x, porte.y))
                yield porte


def origine(voie, terrain, entree):
    """D'où l'on arrive : le nom de la route publique ou du territoire. Nul s'il n'apprend rien de plus."""
    if route_publique(voie):
        return None if route_publique(entree) else voie.nom or "Route publique"
    return None if terrain == EAU else terrain


def cap(longitude, latitude, vers_longitude, vers_latitude):
    """Direction du territoire, en seizièmes de tour depuis le nord, dans le sens des aiguilles d'une montre."""
    est = (vers_longitude - longitude) * math.cos(math.radians(latitude))
    return round(math.degrees(math.atan2(est, vers_latitude - latitude)) / 22.5) % 16


def attributs(porte):
    """Champs lus par la recette, sauf la direction. Un champ vide n'a pas de ligne dans la fiche."""
    voie = porte.voie
    return {"classe": voie.etat, "voie": voie.classe or "Chemin forestier ou d'accès", "nom": voie.nom or None,
            "no": str(voie.numero) if voie.numero else None, "origine": porte.origine}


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
    portes = list(reseau.portes())
    print(f"{len(voies)} voies, {len(portes)} portes", flush=True)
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
