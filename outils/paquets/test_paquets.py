#!/opt/homebrew/bin/python3 -I
"""Tests des calculs purs : outils/paquets/test_paquets.py"""
import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import base  # noqa: E402
import mvt  # noqa: E402
from commun import RACINE  # noqa: E402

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
