#!/opt/homebrew/bin/python3 -I
"""Tests des calculs purs : outils/paquets/test_paquets.py"""
import functools
import importlib.util
import json
import math
import operator
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))

import adresses  # noqa: E402
import arbres  # noqa: E402
import base  # noqa: E402
import courbes  # noqa: E402
import facultatives  # noqa: E402
import mvt  # noqa: E402
import noms  # noqa: E402
import portes  # noqa: E402
import satellite  # noqa: E402
import sommets  # noqa: E402
import sources  # noqa: E402
import territoire  # noqa: E402
from commun import RACINE, REGIONS, lire_json, sha256  # noqa: E402


def _script(nom):
    """Charge un script de outils/, dont le nom contient un trait d'union."""
    description = importlib.util.spec_from_file_location(nom.replace("-", "_"), RACINE / f"outils/{nom}.py")
    module = importlib.util.module_from_spec(description)
    description.loader.exec_module(module)
    return module


actualiser, publier = _script("actualiser-territoire"), _script("publier-paquets")

CARRE = [(0, 0), (100, 0), (100, 100), (0, 100)]
TROU = [(40, 40), (40, 60), (60, 60), (60, 40)]


class Mvt(unittest.TestCase):
    def test_aller_retour(self):
        attributs = {"nom": "Forêt résiduelle", "code": 1, "vrai": True, "negatif": -5, "reel": 1.5, "grand": 2 ** 40}
        couches = {"essai": (4096, [
            (mvt.POLYGONE, attributs, [CARRE, TROU]),
            (mvt.LIGNE, {}, [[(-64, 5), (4160, 9)], [(1, 1), (2, 2), (3, 1)]]),
            (mvt.POINT, {"code": 1}, [[(7, 8)]]),
        ])}
        relu = mvt.lire(mvt.ecrire(couches))
        self.assertEqual(couches, relu)
        self.assertIs(True, relu["essai"][1][0][1]["vrai"])

    def test_couche_vide_omise(self):
        self.assertEqual(b"", mvt.ecrire({"vide": (4096, [])}))

    def test_point_dans_polygone(self):
        self.assertTrue(mvt.contient([CARRE, TROU], 20, 20))
        self.assertFalse(mvt.contient([CARRE, TROU], 50, 50))
        self.assertFalse(mvt.contient([CARRE, TROU], 120, 50))

    def test_aire(self):
        self.assertGreater(mvt.aire(CARRE), 0)
        self.assertLess(mvt.aire(TROU), 0)


class Projection(unittest.TestCase):
    def test_reference(self):
        self.assertEqual((0.5, 0.5), mvt.monde(0, 0))
        x, y = mvt.monde(-71.2, 46.8)  # Québec, dans la tuile 9/154/180
        self.assertEqual((154, 180), (int(x * 512), int(y * 512)))

    def test_inverse(self):
        for point in ((-79.5, 45), (-57.1, 51.4), (-74, 62.5)):
            for attendu, obtenu in zip(point, mvt.degres(*mvt.monde(*point))):
                self.assertAlmostEqual(attendu, obtenu, places=9)


class EtapePrecedente(unittest.TestCase):
    def test_fichier_absent(self):
        with self.assertRaisesRegex(ValueError, "étape « base »"):
            noms._exiger(Path("/absent/base-01.mbtiles"), "base")


class Simplification(unittest.TestCase):
    def test_grille_et_points_alignes(self):
        self.assertEqual([[(0, 0), (100, 0), (100, 100), (0, 100)]],
                         base.simplifier([[(0, 0), (49, 1), (101, 0), (100, 99), (0, 101)]], 4))

    def test_petit_trou_retire(self):
        self.assertEqual([CARRE], base.simplifier([CARRE, [(40, 40), (40, 41), (41, 41)]], 4))

    def test_contour_disparu_emporte_ses_trous(self):
        self.assertEqual([], base.simplifier([[(0, 0), (1, 0), (1, 1)], TROU], 4))


class Allegement(unittest.TestCase):
    def test_nom_lisible(self):
        self.assertEqual("Salluit", base.nom_lisible({"name": "ᓴᓪᓗᐃᑦ", "name:fr": "Salluit"}))
        self.assertEqual("Oujé-Bougoumou", base.nom_lisible({"name": "ᐆᒉᐳᑯᒨ", "name2": "Oujé-Bougoumou"}))
        self.assertIsNone(base.nom_lisible({"name": "ᓇᖏᐊᕐᓇᑐᓕᒃ"}))
        self.assertIsNone(base.nom_lisible({}))

    def test_contenu_inutile_retire(self):
        couches = {
            "roads": (4096, [(mvt.LIGNE, {"kind": "path", "name": "Sentier", "sort_rank": 3}, [[(0, 0), (9, 9)]]),
                             (mvt.LIGNE, {"kind": "path", "name": "Sentier", "sort_rank": 4}, [[(20, 0), (9, 9)]]),
                             (mvt.LIGNE, {"kind": "aeroway"}, [[(0, 0), (9, 9)]])]),
            "buildings": (4096, [(mvt.POINT, {"addr_housenumber": "12"}, [[(5, 5)]])]),
            "transit": (4096, [(mvt.POINT, {}, [[(5, 5)]])]),
        }
        self.assertEqual(
            {"roads": (4096, [(mvt.LIGNE, {"kind": "path", "name": "Sentier"},
                               [[(0, 0), (9, 9)], [(20, 0), (9, 9)]])])},
            mvt.lire(base.alleger(mvt.ecrire(couches))))

    def test_accord_avec_le_style(self):
        """Tout ce que lit style.json doit rester dans les paquets."""
        style = json.loads((RACINE / "app/src/main/assets/style.json").read_text("utf-8"))
        for couche in style["layers"]:
            if "source-layer" not in couche:
                continue
            attributs, genres = base.COUCHES[couche["source-layer"]]
            for operateur, *arguments in _expressions(couche):
                if operateur in ("get", "has") and arguments[0] != "name:fr":
                    self.assertIn(arguments[0], attributs, couche["id"])
                if operateur == "match" and arguments[0] == ["get", "kind"] and genres and couche["type"] != "line":
                    for valeurs in arguments[1:-1:2]:
                        self.assertLessEqual({valeurs} if isinstance(valeurs, str) else set(valeurs), genres)


class Sommets(unittest.TestCase):
    X, Y = -74.0, 47.0
    M = 1 / sommets.METRES_PAR_DEGRE  # un mètre vers le nord

    def noms(self, osm, officiels):
        """Places en mètres au nord du même point. Retourne {nom: (place, altitude)}."""
        reunis = sommets.reunir([(self.X, self.Y + y * self.M, nom, h) for y, nom, h in osm],
                                [(self.X, self.Y + y * self.M, nom, genre) for y, nom, genre in officiels])
        return {nom: (round((y - self.Y) / self.M), h) for _, y, nom, h, _ in reunis}

    def test_meme_montagne_dans_les_deux_sources(self):
        self.assertEqual({"Mont Bleu": (0, 500)}, self.noms([(0, "Mont-Bleu", 500)], [(2000, "Mont Bleu", "Montagne")]))
        # Trop loin : deux montagnes du même nom.
        self.assertEqual(2, len(sommets.reunir([(self.X, self.Y, "Mont Bleu", 500)],
                                               [(self.X, self.Y + 5000 * self.M, "Mont Bleu", "Montagne")])))

    def test_nom_officiel_au_meme_endroit(self):
        self.assertEqual({"Mont Bleu": (0, 500)}, self.noms([(0, None, 500)], [(200, "Mont Bleu", "Montagne")]))
        self.assertEqual({None: (0, 500), "Mont Bleu": (400, None)},
                         self.noms([(0, None, 500)], [(400, "Mont Bleu", "Montagne")]))
        # Le sommet et son pic ont chacun leur nom officiel.
        self.assertEqual({"Pic A": (0, 932), "Mont B": (40, None)},
                         self.noms([(0, "Pic A", 932)], [(0, "Pic A", "Pic"), (40, "Mont B", "Montagne")]))

    def test_doublon_retire(self):
        self.assertEqual({"Mont Bleu": (300, 500)}, self.noms([(0, "Mont Bleu", None), (300, "Mont Bleu", 500)], []))

    def test_altitude(self):
        self.assertEqual((783, False), sommets.altitude_affichee(783, 771.2))
        self.assertEqual((1652, False), sommets.altitude_affichee(1652, 1530))  # pic raboté par le modèle
        self.assertEqual((770, True), sommets.altitude_affichee(2569, 771.2))  # en pieds
        self.assertEqual((770, True), sommets.altitude_affichee(None, 771.2))
        self.assertIsNone(sommets.altitude_affichee(None, 3))
        self.assertIsNone(sommets.altitude_affichee(None, None))

    def test_une_montagne_isolee_se_voit_de_loin(self):
        pas = sommets.ESPACEMENT / 2 ** sommets.ZOOM_MIN
        haute, voisine, isolee, massif, pic = (
            sommets.importance(*s) for s in (("Mont A", 900, False), ("Mont B", 800, False), ("Mont Royal", 233, False),
                                             ("Monts C", 1000, True), ("Pic D", 902, False)))
        self.assertEqual([9, 10, 9, 13, 13], sommets.zooms([(0.5, 0.5, haute), (0.5 + pas * 0.6, 0.5, voisine),
                                                          (0.5 + pas * 3, 0.5, isolee), (0.5, 0.5, massif), (0.5, 0.5, pic)]))

    def test_tuiles(self):
        sommet = {"longitude": self.X, "latitude": self.Y, "zoom": 12, "name": "Mont Bleu", "h": 780, "a": 1}
        tuiles = sommets.tuiles([sommet], 15)
        self.assertEqual([12, 13, 14, 15], sorted(z for z, _, _ in tuiles))
        for donnees in tuiles.values():
            ((_, attributs, _),) = mvt.lire(donnees)["sommets"][1]
            self.assertEqual({"name": "Mont Bleu", "h": 780, "a": 1}, attributs)


class Adresses(unittest.TestCase):
    M = 1 / (adresses.METRES_PAR_TUILE * 0.69)  # un mètre, près de 46° N, en tuiles du zoom 15
    X, Y = 9700, 11600

    def completer(self, osm, role):
        """Places en mètres. Adresses du rôle : (numéro, x, y, dernier numéro, écart permis)."""
        place = lambda x, y: (self.X + x * self.M, self.Y + y * self.M)
        return [n for n, _, _ in adresses.completer(
            [(n, *place(x, y)) for n, x, y in osm], [(n, *place(x, y), d, e) for n, x, y, d, e in role])]

    def test_numeros(self):
        self.assertEqual(["12", "12A", "12½", None, None, None],
                         [adresses.numero_osm(n) for n in ("12", "12 a", "12 1/2", "12;14", "", "0")])
        self.assertEqual(["12", "12A", "12A", "12½", "12", None],
                         [adresses.numero_role(*n) for n in (("0012", ""), ("12", "A"), ("12", "-A"), ("12", "½"),
                                                             ("12", "101"), ("", "A"))])

    def test_osm_remplace_le_role(self):
        self.assertEqual(["14"], self.completer([("12", 0, 0)], [("12", 60, 0, 0, 100), ("14", 60, 0, 0, 100)]))

    def test_trop_loin(self):
        self.assertEqual(["12"], self.completer([("12", 0, 0)], [("12", 400, 0, 0, 100)]))
        self.assertEqual([], self.completer([("12", 0, 0)], [("12", 400, 0, 0, adresses.ecart_permis(100_000))]))

    def test_meme_numero_sur_deux_rues(self):
        """Un seul numéro d'OpenStreetMap : l'adresse la plus proche disparaît, l'autre reste."""
        self.assertEqual(1, len(self.completer([("12", 0, 0)], [("12", 80, 0, 0, 100), ("12", 20, 0, 0, 100)])))

    def test_double_de_part_et_d_autre_d_une_case(self):
        self.assertEqual([], self.completer([("12", -30, -30)], [("12", 30, 30, 0, 100)]))

    def test_immeuble_a_plusieurs_numeros(self):
        self.assertEqual([], self.completer([("122", 0, 0)], [("120", 10, 0, 124, 100)]))
        self.assertEqual(["120"], self.completer([("121", 0, 0)], [("120", 10, 0, 124, 100)]))

    def test_tuiles(self):
        """Le point garde sa place, à deux zooms, et un double n'est écrit qu'une fois."""
        points = [("12", self.X + 0.5, self.Y + 0.25)] * 2
        for zoom, colonne, rangee, place in ((15, 9700, 11600, (2048, 1024)), (13, 2425, 2900, (512, 256))):
            resultat = adresses.tuiles(points, zoom)
            self.assertEqual([(colonne, 2 ** zoom - 1 - rangee)], list(resultat))
            self.assertEqual({"adresses": (4096, [(mvt.POINT, {"n": "12"}, [[place]])])}, mvt.lire(*resultat.values()))

    def test_ajout_a_une_tuile(self):
        terre = {"earth": (4096, [(mvt.POLYGONE, {}, [CARRE])])}
        (tuile, couche), = adresses.tuiles([("12", self.X, self.Y)], 15).items()
        (*_, donnees), = base._completer([(15, *tuile, mvt.ecrire(terre))], {(15, *tuile): couche})
        self.assertEqual({"earth", "adresses"}, set(mvt.lire(donnees)))


class Satellite(unittest.TestCase):
    def test_carreaux_traverses_sans_sommet(self):
        """Un long triangle mince touche des carreaux où il n'a ni sommet ni centre."""
        self.assertEqual({(45, -75), (45, -74), (45, -73)},
                         satellite._cellules([[(-74.9, 45.1), (-72.1, 45.1), (-72.1, 45.2), (-74.9, 45.1)]]))

    def test_carreau_entierement_a_l_interieur(self):
        carre = [(-75.5, 45.5), (-72.5, 45.5), (-72.5, 48.5), (-75.5, 48.5), (-75.5, 45.5)]
        self.assertIn((47, -74), satellite._cellules([carre]))
        self.assertEqual(16, len(satellite._cellules([carre])))


class Publication(unittest.TestCase):
    MANIFESTE = {"regions": [{c: {"fichier": c, "taille": 5, "sha256": "ab"} for c in ("base", "territoire", "satellite")}]}

    def test_seuls_les_paquets_absents_sont_envoyes(self):
        en_ligne = {"base": (5, "sha256:ab"), "ancien": (9, "sha256:cd")}
        self.assertEqual(["territoire", "satellite"],
                         [f["fichier"] for f in publier.a_envoyer(self.MANIFESTE, en_ligne)])

    def test_contenu_different_refuse(self):
        with self.assertRaises(ValueError):
            publier.a_envoyer(self.MANIFESTE, {"base": (5, "sha256:cd")})

    def test_seuls_les_paquets_trop_anciens_sont_supprimes(self):
        fiches = {"base": "20260301", "territoire": "20260401", "satellite": "20260101"}
        manifeste = {"regions": [{"region": 4, **{c: {"version": v} for c, v in fiches.items()}}]}
        noms = [f"territoire-04-{v}.mbtiles.xz" for v in ("20260401", "20260101", "20260301", "20260201", "20260501")]
        gardes = ["base-04-20260301.mbtiles.xz", "base-04-20260201.mbtiles.xz", "satellite-04-20260101.pmtiles",
                  "territoire-05-20250101.mbtiles.xz", "territoire-05-20250201.mbtiles.xz", "manifest.json",
                  "autre-04-20200101.pmtiles", "territoire-04-20200101.mbtiles.xz.copie"]
        self.assertEqual(["territoire-04-20260101.mbtiles.xz", "territoire-04-20260201.mbtiles.xz"],
                         publier.a_supprimer(manifeste, noms + gardes))
        self.assertEqual([], publier.a_supprimer(manifeste, gardes))

    def test_catalogue(self):
        """Une couche facultative est un seul fichier, qui suit les mêmes règles que les cartes, sans jamais y toucher."""
        def recueil(version):
            return {"fichier": f"chemins-{version}.recueil", "taille": 5, "sha256": "ab"}

        def catalogue(version):
            fiches = [{"region": r, "version": version, "fichier": f"chemins-{r:02}-{version}.mbtiles.xz"} for r in (4, 14)]
            return {"couches": [{"id": "chemins", "recueil": recueil(version), "paquets": fiches}]}

        actuel = catalogue("20260301")
        liste = publier.en_manifeste(actuel)
        self.assertEqual(["chemins-20260301.recueil"], [f["fichier"] for f in publier.a_envoyer(liste, {})])
        self.assertEqual([], publier.a_envoyer(liste, {"chemins-20260301.recueil": (5, "sha256:ab")}))
        noms = [recueil(v)["fichier"] for v in ("20260101", "20260201", "20260301", "20260401")]
        autres = ["base-04-20200101.mbtiles.xz", "base-04-20200201.mbtiles.xz", "feux-20200101.recueil", "feux-20200201.recueil",
                  "chemins-04-20260101.mbtiles.xz", "chemins-04-20260201.mbtiles.xz"]
        self.assertEqual(["chemins-20260101.recueil"], publier.a_supprimer(liste, noms + autres))
        self.assertEqual({"feux"}, publier.couches_perdues(actuel, {"couches": [{"id": "chemins"}, {"id": "feux"}]}))

    def test_version_de_l_application(self):
        self.assertEqual("0.1.12", publier.numero_version("v0.1.12"))
        for etiquette in ("donnees", "v0.1", "v0.1.12-essai", ""):
            self.assertIsNone(publier.numero_version(etiquette))
        ancien = {"schema": 1, "application": "0.1.11"}
        self.assertEqual({"schema": 1, "application": "0.1.12"}, publier.avec_application(ancien, "0.1.12"))
        self.assertEqual({"schema": 1}, publier.avec_application(ancien, None))

    def test_date_d_une_source(self):
        connu = {"date": "2026-01-02", "sha256": "a"}
        self.assertEqual("2026-03-24", sources.date_source("Tue, 24 Mar 2026 18:17:41 GMT", "a", connu))
        self.assertEqual("2026-01-02", sources.date_source(None, "a", connu))
        aujourdhui = sources.datetime.date.today().isoformat()
        self.assertEqual(aujourdhui, sources.date_source(None, "b", connu))
        self.assertEqual(aujourdhui, sources.date_source(None, "a", None))

    def test_sources_changees(self):
        publiees = {nom: {"etag": "1", "sha256": "a"} for nom in (*actualiser.SUIVIES, "sda")}
        self.assertEqual([], actualiser.changees(publiees, "etag", {"patp": "1", "trq": "1", "stf": "1", "role": "1",
                                                                  "toponymes": "1"}))
        self.assertEqual(["trq"], actualiser.changees(publiees, "sha256", {"patp": "a", "trq": "b", "stf": "a", "role": "a",
                                                                          "toponymes": "a"}))
        del publiees["role"]
        self.assertEqual(["role"], actualiser.changees(publiees, "etag", {nom: "1" for nom in actualiser.SUIVIES}))


class Recueils(unittest.TestCase):
    """L'application lit la tranche d'une région avec « debut » et « taille »."""
    CONTENUS = {4: b"mauricie", 14: b"lanaudiere", 16: b"m"}

    def setUp(self):
        dossier = tempfile.TemporaryDirectory()
        self.addCleanup(dossier.cleanup)
        self.dossier = Path(dossier.name)
        remplacement = mock.patch.object(facultatives, "PAQUETS", self.dossier)
        remplacement.start()
        self.addCleanup(remplacement.stop)
        self.paquets = []
        for region, contenu in self.CONTENUS.items():
            fichier = self.dossier / f"chemins-{region:02}-20260301.mbtiles.xz"
            fichier.write_bytes(contenu)
            self.paquets.append({"region": region, "version": "20260301", "fichier": fichier.name, "taille": len(contenu),
                                 "sha256": sha256(fichier)})

    def test_chaque_tranche_est_le_paquet_de_sa_region(self):
        recueil, places = facultatives.reunir("chemins", self.paquets)
        self.assertEqual("chemins-20260301.recueil", recueil["fichier"])
        octets = (self.dossier / recueil["fichier"]).read_bytes()
        self.assertEqual((len(octets), sha256(self.dossier / recueil["fichier"])), (recueil["taille"], recueil["sha256"]))
        self.assertEqual(self.CONTENUS, {p["region"]: octets[p["debut"]:p["debut"] + p["taille"]] for p in places})
        self.assertEqual(self.paquets, [{cle: v for cle, v in p.items() if cle != "debut"} for p in places])
        self.assertEqual((recueil, places), facultatives.reunir("chemins", self.paquets))

    def test_paquet_absent_ou_modifie_refuse(self):
        (self.dossier / self.paquets[1]["fichier"]).write_bytes(b"LANAUDIERE")
        with self.assertRaises(ValueError):
            facultatives.reunir("chemins", self.paquets)
        (self.dossier / self.paquets[1]["fichier"]).unlink()
        with self.assertRaises(ValueError):
            facultatives.reunir("chemins", self.paquets)
        self.assertEqual([], [f.name for f in self.dossier.iterdir() if "recueil" in f.name])

    def test_versions_melangees_refusees(self):
        with self.assertRaises(ValueError):
            facultatives.reunir("chemins", [self.paquets[0], {**self.paquets[1], "version": "20260201"}])


class Recettes(unittest.TestCase):
    def refuse(self, message, **changements):
        with self.assertRaisesRegex(ValueError, message):
            facultatives.verifier_recette("chemins", facultatives.lire_recette("chemins") | changements)

    def test_recettes_du_depot(self):
        for nom in facultatives.recettes():
            facultatives.lire_recette(nom)

    def test_ce_que_l_application_ne_sait_pas_dessiner(self):
        classe = facultatives.lire_recette("chemins")["classes"][0]
        self.refuse("licence", licence="CC BY-NC-ND 4.0")
        self.refuse("géométrie", geometrie="image")
        self.refuse("zooms", zooms=[8, 14])
        self.refuse("répétée", classes=[classe, classe])
        self.refuse("code répété", classes=[classe, classe | {"valeur": 9}])
        self.refuse("motif", classes=[classe | {"motif": "zigzag"}])
        self.refuse("motif", geometrie="surface", classes=[classe | {"motif": "tirets"}])
        self.refuse("trop peu visible", classes=[classe | {"couleur": "#FFF1C2"}])
        self.refuse("fiche", fiche=[{"champ": "c", "nom": "Classe"}])
        self.refuse("champs", couleur="#000000")
        with self.assertRaisesRegex(ValueError, "nom de fichier"):
            facultatives.verifier_recette("base", facultatives.lire_recette("chemins"))

    def test_preparation_et_source_partagee(self):
        self.refuse("préparation", preparation="inconnue")
        recette = facultatives.lire_recette("portes")
        self.assertEqual("chemins", facultatives.dossier_source("portes", recette).name)
        self.assertEqual(recette["adresse"], facultatives.lire_recette("chemins")["adresse"])
        self.assertTrue({"preparation", "dossier"}.isdisjoint(facultatives.entree_catalogue("portes", recette, "2026-07-03", [])))

    def test_source_lue_a_distance(self):
        self.refuse("préparation", distance=True)
        recette = facultatives.lire_recette("courbes")
        self.assertEqual(sources.MODELE_TERRAIN, recette["adresse"])
        classes = facultatives.entree_catalogue("courbes", recette, "2026-06-24", [])["classes"]
        self.assertEqual(["h", None], [c.get("etiquette") for c in classes])
        maitresse, intermediaire = recette["classes"]
        self.refuse("étiquette", classes=[maitresse])
        self.refuse("zoom de classe", classes=[{c: v for c, v in maitresse.items() if c != "etiquette"} | {"zoom": 14}])

    def test_carres_des_courbes(self):
        carres = courbes.carres(1_000_000, -50_000, 1_250_000, 90_000)
        self.assertEqual({0}, {bord % courbes.PIXEL for carre in carres for bord in carre})
        self.assertLessEqual(min(c[0] for c in carres), 1_000_000)
        self.assertGreaterEqual(max(c[2] for c in carres), 1_250_000)
        self.assertLessEqual(min(c[1] for c in carres), -50_000)
        self.assertGreaterEqual(max(c[3] for c in carres), 90_000)

    def test_seconde_source(self):
        seconde = {"jeu": "a", "adresse": "https://exemple.ca/a.zip", "fichier": "a.gpkg"}
        self.refuse("seconde source", seconde={"adresse": "https://exemple.ca"})
        self.refuse("non sécurisée", seconde=seconde | {"adresse": "http://exemple.ca/a.zip"})
        entree = facultatives.entree_catalogue("vieillesforets", facultatives.lire_recette("vieillesforets"), "2026-06-03", [])
        self.assertNotIn("seconde", entree)

    def test_groupes(self):
        self.assertEqual(["foret", "vieillesforets", "chablis", "tourbieres", "baux"],
                         facultatives.ordre_catalogue(["baux", "chablis", "foret", "tourbieres", "vieillesforets"]))
        for groupe in facultatives.GROUPES.values():
            self.assertLessEqual(set(groupe["couches"]), set(facultatives.recettes()))
        entree = facultatives.entree_catalogue("foret", facultatives.lire_recette("foret"), "2026-06-12", [])
        self.assertEqual({"id", "nom", "description"}, set(entree["groupe"]))
        chemins = facultatives.entree_catalogue("chemins", facultatives.lire_recette("chemins"), "2026-07-03", [])
        self.assertEqual("Chemins et sentiers", chemins["famille"])
        self.assertNotIn("groupe", facultatives.entree_catalogue("baux", facultatives.lire_recette("baux"), "2026-12-18", []))

    def test_faune(self):
        """Dix animaux, chacun avec une couleur à lui en deux forces, et un seul interrupteur."""
        animaux = facultatives.GROUPES["faune"]["couches"]
        self.assertEqual(sorted(facultatives.FAUNE), sorted(animaux))
        recettes = [facultatives.lire_recette(nom) for nom in animaux]
        for champ in ("couleur", "couleur_sombre"):
            self.assertEqual(10, len({classe[champ] for recette in recettes for classe in recette["classes"]}))
        for nom, recette in zip(animaux, recettes):
            self.assertEqual(f"faune-{nom}", recette["preparation"])
            entree = facultatives.entree_catalogue(nom, recette, "2026-06-12", [])
            self.assertEqual([62, 32], [classe["opacite"] for classe in entree["classes"]])
            self.assertFalse(entree["classesCommutables"])
            self.assertIn("## Études", entree["methode"])
            self.assertIn("## Du calcul à la carte", entree["methode"])
            self.assertTrue(entree["masquee"])  # dix couleurs à la fois ne se lisent pas

    def test_opacite(self):
        classe = facultatives.lire_recette("orignal")["classes"][0]
        with self.assertRaisesRegex(ValueError, "opacité"):
            facultatives.verifier_recette("orignal", facultatives.lire_recette("orignal") | {"classes": [classe | {"opacite": 5}]})
        self.refuse("opacité", classes=[facultatives.lire_recette("chemins")["classes"][0] | {"opacite": 50}])

    def test_detail(self):
        self.refuse("détail", detail=13)
        self.assertEqual(10, facultatives.lire_recette("foret")["detail"])

    def test_simplification(self):
        self.refuse("simplification", simplification=0)
        # À 4, de grandes zones trouées se remplissent de faux triangles sur le téléphone.
        for nom in facultatives.GROUPES["mycologie"]["couches"]:
            self.assertEqual(1, facultatives.lire_recette(nom)["simplification"], nom)

    def test_contraste(self):
        self.assertAlmostEqual(21, facultatives.contraste("#000000", "#FFFFFF"))
        self.assertAlmostEqual(1, facultatives.contraste("#5B2A0C", "#5B2A0C"))

    def test_classes_en_nombres(self):
        recette = {"classes": [{"valeur": 1, "codes": ["A", "B"]}, {"valeur": 2, "codes": ["C"]}],
                   "fiche": [{"champ": "nom", "nom": "Nom"}], "requete": "SELECT 1"}
        self.assertEqual("SELECT geom, CASE classe WHEN 'A' THEN 1 WHEN 'B' THEN 1 WHEN 'C' THEN 2 END AS c, nom FROM (SELECT 1)",
                         facultatives.requete_finale(recette))

    def test_motif_oriente(self):
        self.assertIn(", origine, cap FROM", facultatives.requete_finale(facultatives.lire_recette("portes")))
        self.assertNotIn("cap", facultatives.requete_finale(facultatives.lire_recette("baux")))

    def test_catalogue_sans_details_de_construction(self):
        entree = facultatives.entree_catalogue("chemins", facultatives.lire_recette("chemins"), "2026-07-03", [])
        self.assertFalse(entree["incluse"])
        self.assertTrue(facultatives.entree_catalogue("baux", facultatives.lire_recette("baux"), "2026-12-18", [])["incluse"])
        self.assertEqual("chemins", entree["id"])
        self.assertTrue(entree["classesCommutables"])
        self.assertFalse(facultatives.entree_catalogue("portes", facultatives.lire_recette("portes"), "2026-07-03", [])["classesCommutables"])
        self.assertTrue({"requete", "adresse", "minimum"}.isdisjoint(entree))
        self.assertEqual([False, False, True, False], [c["masquee"] for c in entree["classes"]])
        self.assertTrue(all("codes" not in c for c in entree["classes"]))


class Portes(unittest.TestCase):
    LIBRE, PRIVE, EAU, ZEC = portes.LIBRE, portes.PRIVE, portes.EAU, "Zec Bessonne"

    def voie(self, debut, fin, *suite, classe=None, etat="OUI", prive=False, nom=None):
        """Ligne droite. [suite] : (terrain, longueur) successifs."""
        sections, distance = [], 0
        for terrain, longueur in suite:
            sections.append((distance, distance + longueur, terrain))
            distance += longueur
        self.assertAlmostEqual(math.dist(debut, fin), distance)
        return portes.Voie(classe, etat, prive, nom, None), [debut, fin], sections

    def route(self, *arguments, **options):
        return self.voie(*arguments, classe="Locale", **options)

    def portes(self, *voies):
        return list(portes.Reseau(voies).portes())

    def test_une_route_publique_entre_meme_entre_des_terrains_prives(self):
        attendu = (5000, 0, (5060, 0), None)
        porte, = self.portes(self.route((0, 0), (6000, 0), (self.PRIVE, 5000), (self.LIBRE, 1000)))
        self.assertEqual(attendu, (porte.x, porte.y, porte.vers, porte.origine))
        # Dans l'autre sens, la même porte.
        porte, = self.portes(self.route((6000, 0), (0, 0), (self.LIBRE, 1000), (self.PRIVE, 5000)))
        self.assertEqual(attendu, (porte.x, porte.y, porte.vers, porte.origine))

    def test_aucune_porte_s_il_faut_traverser_un_terrain_prive_par_un_chemin(self):
        route = self.route((0, 0), (5000, 0), (self.PRIVE, 5000), nom="Rang 4")
        self.assertEqual([], self.portes(route, self.voie((5000, 0), (5000, 900), (self.PRIVE, 100), (self.LIBRE, 800))))
        # Même si le terrain privé est loin avant la porte.
        self.assertEqual([], self.portes(route, self.voie((5000, 0), (5000, 900), (self.PRIVE, 100), (self.ZEC, 800)),
                                         self.voie((5000, 900), (5000, 1900), (self.LIBRE, 1000))))
        # Un chemin privé, même hors d'un terrain privé.
        self.assertEqual([], self.portes(route, self.voie((5000, 0), (5000, 900), (self.ZEC, 100), (self.LIBRE, 800), prive=True)))

    def test_un_chemin_part_d_une_route_entre_des_terrains_prives(self):
        porte, = self.portes(self.route((0, 0), (5000, 0), (self.PRIVE, 5000), nom="Route 155"),
                             self.voie((5000, 0), (5000, 1000), (self.LIBRE, 1000), etat="NON"))
        self.assertEqual((5000, 0, (5000, 60), "NON", "Route 155"), (porte.x, porte.y, porte.vers, porte.voie.etat, porte.origine))

    def test_aucune_porte_si_la_route_est_deja_dans_le_territoire_libre(self):
        porte, = self.portes(self.route((0, 0), (8000, 0), (self.PRIVE, 5000), (self.LIBRE, 3000)),
                             self.voie((8000, 0), (8000, 1000), (self.LIBRE, 1000)))
        self.assertEqual((5000, 0), (porte.x, porte.y))

    def test_un_chemin_arrive_par_une_zec(self):
        porte, = self.portes(self.route((0, 0), (5000, 0), (self.PRIVE, 5000)),
                             self.voie((5000, 0), (5000, 900), (self.ZEC, 100), (self.LIBRE, 800)))
        self.assertEqual((5000, 100, self.ZEC), (porte.x, porte.y, porte.origine))

    def test_une_enclave_privee_a_une_porte_de_chaque_cote(self):
        # Un village de 1,5 km de routes, entouré de territoire libre.
        route = self.route((0, 0), (8500, 0), (self.PRIVE, 5000), (self.LIBRE, 1000), (self.PRIVE, 1500), (self.LIBRE, 1000))
        self.assertEqual([5000, 6000, 7500], sorted(p.x for p in self.portes(route)))

    def test_ni_pont_ni_lot_isole(self):
        for milieu in (self.EAU, 3000), (self.PRIVE, 200):
            longueur = 7000 + milieu[1]
            route = self.route((0, 0), (longueur, 0), (self.PRIVE, 5000), (self.LIBRE, 1000), milieu, (self.LIBRE, 1000))
            self.assertEqual([5000], [p.x for p in self.portes(route)])
        chemin = self.voie((5000, 0), (5000, 2100), (self.LIBRE, 1000), (self.EAU, 100), (self.LIBRE, 1000))
        self.assertEqual([(5000, 0)], [(p.x, p.y) for p in self.portes(self.route((0, 0), (5000, 0), (self.PRIVE, 5000)), chemin)])

    def test_reseau_isole(self):
        self.assertEqual([], self.portes(self.route((0, 0), (500, 0), (self.PRIVE, 500)),
                                         self.voie((500, 0), (500, 900), (self.LIBRE, 900))))

    def test_trop_court(self):
        route = self.route((0, 0), (10040, 0), (self.PRIVE, 5000), (self.LIBRE, 40), (self.PRIVE, 5000))
        self.assertEqual([], self.portes(route))
        self.assertEqual([], self.portes(self.route((0, 0), (5000, 0), (self.PRIVE, 5000)),
                                         self.voie((5000, 0), (5000, 100), (self.LIBRE, 100))))

    def test_portes_rapprochees(self):
        routes = [self.route((0, 0), (5000, 0), (self.PRIVE, 5000)), self.route((5000, 0), (5050, 0), (self.PRIVE, 50))]
        chemins = [self.voie((x, 0), (x, 500), (self.LIBRE, 500)) for x in (5000, 5050)]
        # Deux chemins distincts, puis deux bouts du même chemin.
        self.assertEqual(2, len(self.portes(*routes, *chemins)))
        self.assertEqual(1, len(self.portes(*routes, *chemins, self.voie((5000, 500), (5050, 500), (self.LIBRE, 50)))))

    def test_autoroute(self):
        self.assertEqual([], self.portes(self.voie((0, 0), (6000, 0), (self.PRIVE, 5000), (self.LIBRE, 1000), classe="Autoroute")))

    def test_sections(self):
        self.assertEqual([(0, 10, self.PRIVE), (10, 30, self.LIBRE), (30, 40, None)],
                         portes.sections(40, [(0, 30, self.LIBRE), (0, 10, self.PRIVE)]))
        # Un territoire du TRQ l'emporte sur « libre », mais pas sur un terrain privé.
        self.assertEqual([(0, 5, self.PRIVE), (5, 10, "Zec Bessonne")],
                         portes.sections(10, [(0, 10, self.LIBRE), (0, 10, "Zec Bessonne"), (0, 5, self.PRIVE)]))

    def test_cap(self):
        self.assertEqual([0, 4, 8, 12], [portes.cap(-74, 46, -74 + dx, 46 + dy) for dx, dy in ((0, 1), (1, 0), (0, -1), (-1, 0))])
        self.assertEqual(2, portes.cap(-74, 60, -73.98, 60.01))  # À 60° N, un degré de longitude est deux fois plus court.
        self.assertEqual(0, portes.cap(-74, 46, -74.001, 46.1))

    def test_mesure(self):
        points = [(0, 0), (10, 0), (10, 10)]
        cumul = portes.distances(points)
        self.assertEqual(14, portes.mesure(points, cumul, (10, 4)))
        self.assertEqual((10, 4), portes.endroit(points, cumul, 14))


class Arbres(unittest.TestCase):
    SEUIL = {"CET": 40}

    def placette(self, *liste, date="2018-07-01T00:00:00.000Z"):
        return arbres.Placette(-72, 47, date, [arbres.Arbre(*a) for a in liste])

    def test_visite_la_plus_recente(self):
        """Une placette vide plus récente efface l'ancienne : ses arbres n'y sont plus."""
        visites = [self.placette(("PIB", 80, None), date="2008-07-01"), self.placette(date="2019-07-01"), self.placette(date="2010-07-01")]
        self.assertEqual([1, 2], sorted(arbres.plus_recentes(visites, [(0, 0), (11, 0), (30, 0)])))
        # De part et d'autre d'une limite entre deux cases.
        self.assertEqual([1], arbres.plus_recentes(visites[:2], [(-1, -1), (1, 1)]))

    def test_age_peu_vraisemblable(self):
        self.assertEqual(arbres.Arbre("SAB", 14, None), arbres._nettoyer("SAB", 140, 373.0))
        self.assertEqual(arbres.Arbre("PRU", 51.3, 395), arbres._nettoyer("PRU", 513, 395.0))

    def test_seuils(self):
        nombreux = [arbres.Arbre("CET", 25 + i / 10, None) for i in range(arbres.COMMUNE)]
        rares = [arbres.Arbre("CAF", 40, None)] * (arbres.COMMUNE - 1)
        plantes = [arbres.Arbre("EPO", 30, None)] * arbres.COMMUNE
        self.assertEqual({"CET": 30}, arbres.seuils(nombreux + rares + plantes))

    def test_arbres_retenus(self):
        for retenu, arbre in ((True, ("PIB", 50, None)), (False, ("PIB", 49.9, 199)), (True, ("EPN", 15, 200)),
                              (True, ("CET", 40, None)), (False, ("CET", 39.9, None)), (False, ("CAF", 45, None))):
            self.assertEqual(retenu, arbres.attributs(self.placette(arbre), self.SEUIL, None) is not None, arbre)

    def test_fiche(self):
        placette = self.placette(("PIB", 62.4, None), ("PRU", 51.3, 395), ("CET", 42, 90), ("SAB", 20, 60))
        self.assertEqual({"arbre": "Pruche de l'Est", "diametre": 51, "age": 395, "raison": "Sa grosseur et son âge", "annee": 2018,
                          "depuis": "Coupe partielle en 2021", "autres": "Pin blanc, 62 cm; Cerisier tardif, 42 cm, 90 ans"},
                         arbres.attributs(placette, self.SEUIL, "Coupe partielle en 2021"))
        self.assertEqual("Sa grosseur pour cette essence", arbres.raison(arbres.Arbre("CET", 42, 90), self.SEUIL))

    def test_suite(self):
        self.assertEqual(["Coupe partielle en 2020", "Chablis partiel en 2020", None, None],
                         [arbres.suite(2010, code, 2020) for code in ("CJ", "CHP", "CHL", "EL")])
        self.assertIsNone(arbres.suite(2010, "CJ", 2010))


class Affectation(unittest.TestCase):
    def test_zoom_du_contour_d_une_zone(self):
        def zone(largeur, hauteur):
            x, y = largeur / 111.32 / math.cos(math.radians(47)), hauteur / 111.2
            return {"type": "Polygon", "coordinates": [[[-73, 47 - y / 2], [-73 + x, 47 + y / 2], [-73, 47 - y / 2]]]}
        self.assertEqual([None, 7, 6, 5, 4, 4], [territoire.zoom_zone(zone(l, 10)) for l in (39, 41, 81, 161, 321, 900)])
        self.assertEqual([None, 7, 6], [territoire.zoom_zone(zone(10, h)) for h in (99, 101, 201)])
        multiple = {"type": "MultiPolygon", "coordinates": [zone(1, 1)["coordinates"], [[[-72, 47]]]]}
        self.assertEqual(7, territoire.zoom_zone(multiple))


class Municipal(unittest.TestCase):
    def test_utilisations_gardees(self):
        self.assertEqual({"u": 7611, "s": 28417}, territoire.objet_municipal("7611", "28417.20"))
        self.assertEqual({"u": 7421}, territoire.objet_municipal("7421", ""))
        self.assertEqual({"u": 9220, "s": 10000}, territoire.objet_municipal("9220", "10000"))
        self.assertIsNone(territoire.objet_municipal("9100", "9999"))
        self.assertIsNone(territoire.objet_municipal("4843", "50000"))

    def test_lots(self):
        self.assertEqual({}, territoire.attributs_lots({}))
        self.assertEqual({"lots": "3461856P 3461900"}, territoire.attributs_lots({"3461900": False, "3461856": True}))
        self.assertEqual({"lots": "1000000 1000001 1000002 1000003 1000004", "nl": 7},
                         territoire.attributs_lots({str(1000000 + i): False for i in range(7)}))

    def test_nom_seulement_sans_aucun_doute(self):
        def lieu(nom, x, y=46.5, code="36033", type_entite="Parc public"):
            return {"ToponymeRedresse": nom, "Longitude": str(x), "Latitude": str(y), "Code_geographique": code,
                    "Type_entite": type_entite}

        def chercher(*lieux):
            return territoire.Noms(lieux).chercher(-72.75, 46.5, "36033")

        proche = lieu("Parc du Rocher", -72.7505)
        self.assertEqual("Parc du Rocher", chercher(proche))
        self.assertEqual("Parc du Rocher", chercher(proche, lieu("Parc Loin", -72.76)))
        self.assertIsNone(chercher(proche, lieu("Parc Briand", -72.7495)))
        self.assertIsNone(chercher(lieu("Parc voisin", -72.7505, code="36030")))
        self.assertIsNone(chercher(lieu("Parc industriel", -72.7505, type_entite="Parc industriel")))
        self.assertIsNone(chercher())


class Codes(unittest.TestCase):
    """codes.json est aussi lu par CodesPartagesTest.kt : une inversion d'un seul côté y paraît tout de suite."""
    CODES = lire_json(RACINE / "outils/paquets/codes.json")

    def _codes(self, liste):
        return {element["source"]: element["code"] for element in self.CODES[liste]}

    def test_territoire(self):
        self.assertEqual(self._codes("vocations"), territoire.VOCATIONS)
        self.assertEqual(self._codes("categories"), {c: i for i, c in enumerate(territoire.CATEGORIES, 1)})
        self.assertEqual(self._codes("domanialites"), territoire.DOMANIALITES)
        self.assertEqual(self.CODES["droits"], {nom: getattr(territoire, nom) for nom in self.CODES["droits"]})
        self.assertEqual(sum(self.CODES["droits"].values()), functools.reduce(operator.or_, territoire.DROITS.values()))

    def test_modes_libres(self):
        self.assertEqual(set(self.CODES["modes_libres"]), portes.MODES_LIBRES)

    def test_municipal(self):
        municipal = {"PARC": territoire.PARCS, "NON_AMENAGE": territoire.NON_AMENAGES}
        self.assertEqual({nom: set(codes) for nom, codes in self.CODES["municipal"].items()}, municipal)

    def test_motifs(self):
        self.assertEqual({nom: set(motifs) for nom, motifs in self.CODES["motifs"].items()}, facultatives.MOTIFS)

    def test_regions(self):
        self.assertEqual({region["code"]: region["nom"] for region in self.CODES["regions"]}, REGIONS)


class Noms(unittest.TestCase):
    def test_plier(self):
        self.assertEqual("lac a l ours", noms.plier("Lac à l'Ours"))
        self.assertEqual("ile aux coeurs", noms.plier("Île-aux-Cœurs"))

    def test_toponymes_gardes(self):
        def lieu(nom, genre, y=47.0, x=-73.0):
            return {"ToponymeRedresse": nom, "Type_entite": genre, "Municipalite": "La Tuque",
                    "Latitude": str(y), "Longitude": str(x)}

        territoires = [("Lac Castor", noms.PETIT_LAC, 47.0, -73.0, (47.1, 46.9, -72.9, -73.1))]
        lignes = [lieu("La Tuque", "Bureau de poste"), lieu("La Tuque", "Ville"), lieu("Zec X", "Réserve faunique"),
                  lieu("Lac Castor", "Lac"), lieu("Lac Castor", "Lac", y=48.0)]
        self.assertEqual([("La Tuque", "Ville", "La Tuque", 47.0, -73.0), ("Lac Castor", "Lac", "La Tuque", 48.0, -73.0)],
                         list(noms.gardes(lignes, territoires)))

    def test_encoder(self):
        """Même contenu que dans IndexNomsTest.kt, qui le relit."""
        contenu = noms.encoder([("Zec É", 1, 47.5, -73.5, (48.0, 47.0, -73.0, -74.0))],
                               [("Lac Long", "Lac", "La Tuque", 47.25, -73.25, False)])
        self.assertEqual("00000001000000034c6163" "00000001000000084c61205475717565"
                         "000000020000000f5a656320c3890a4c6163204c6f6e67" "0000000101"
                         "00075300" "00072bf0" "fff4dc70" "fff4b560" "0000" "0000" "00"
                         "00073f78" "000735b4" "fff4c8e8" "fff4d2ac", contenu.hex())


def _expressions(element):
    if isinstance(element, dict):
        element = list(element.values())
    if isinstance(element, list):
        if element and isinstance(element[0], str):
            yield element
        for enfant in element:
            yield from _expressions(enfant)


if __name__ == "__main__":
    unittest.main()
