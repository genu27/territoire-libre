#!/opt/homebrew/bin/python3 -I
"""Tests des modèles de champignons, sur de petites forêts inventées."""
import inspect
import re
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import faune  # noqa: E402  (rend numpy accessible)
import mycologie  # noqa: E402
import mycologie_modeles as modeles  # noqa: E402

np = faune.np
np.seterr(all="raise", under="ignore")
CHAMPS = ("type_couv", "gr_ess", "cl_dens", "cl_haut", "cl_age", "co_ter", "cl_drai", "dep_sur", "perturb", "type_eco", "origine")
FORETS = {
    #                  couvert essences densité hauteur âge terrain drainage dépôt perturbation type origine
    "vide": ("", "", "", "", "", "", "", "", "", "", ""),
    "pin_sable": ("R", "PGPG", "B", "3", "70", "", "10", "2BE", "", "RE21", ""),
    "pin_till": ("R", "PGPG", "B", "3", "70", "", "10", "1A", "", "RE21", ""),
    "pin_jeune": ("R", "PGPG", "B", "5", "10", "", "10", "2BE", "", "RE21", ""),
    "pessiere": ("R", "ENEN", "B", "3", "90", "", "20", "1A", "", "RE22", ""),
    "pessiere_humide": ("R", "ENEN", "B", "3", "90", "", "50", "1A", "", "RE25", ""),
    "plantation": ("R", "EVEV", "A", "4", "30", "", "20", "1A", "", "MS12", "P"),
    "epinettes_jeunes": ("R", "EVEV", "A", "4", "30", "", "20", "1A", "", "MS12", ""),
    "melezin": ("R", "MLML", "C", "3", "70", "", "60", "7E", "", "RE39", ""),
    "tremblaie": ("F", "PTPT", "B", "2", "90", "", "30", "1A", "", "MS22", ""),
    "betulaie_blanche": ("F", "BPBP", "B", "2", "90", "", "20", "1A", "", "MS22", ""),
    "frenaie": ("F", "FRFR", "B", "3", "90", "", "30", "5A", "", "FE22", ""),
    "brulee": ("", "", "", "", "", "", "20", "2A", "", "RE21", "BR"),
    "sapiniere": ("R", "SBSB", "B", "3", "90", "", "30", "1A", "", "MS22", ""),
    "hetraie": ("F", "HGES", "B", "2", "VIN", "", "30", "1A", "", "FE32", ""),
    "chenaie": ("F", "CRCR", "B", "2", "90", "", "20", "1A", "", "FC10", ""),
    "chenaie_humide": ("F", "CRCR", "B", "2", "90", "", "50", "1A", "", "FC10", ""),
    "betulaie_jaune": ("M", "BJSB", "B", "2", "120", "", "20", "1A", "", "MJ12", ""),
    "betulaie_jeune": ("M", "BJSB", "B", "6", "10", "", "20", "1A", "", "MJ12", ""),
    "eau": ("", "", "", "", "", "EAU", "", "", "", "", ""),
    "champ": ("", "", "", "", "", "A", "20", "1A", "", "FE32", ""),
    "indetermine": ("R", "RXRX", "B", "3", "70", "", "10", "2BE", "", "RE21", ""),
}
NUMEROS = {nom: i for i, nom in enumerate(FORETS)}


def table():
    lignes = list(FORETS.values())
    resultat = {"an_origine": np.array([2026 if f[-1] == "BR" else 0 for f in lignes], "u2"), "an_perturb": np.zeros(len(lignes), "u2")}
    for i, champ in enumerate(CHAMPS):
        codes = [""] + sorted({f[i] for f in lignes} - {""})
        resultat[champ] = np.array([codes.index(f[i]) for f in lignes], "u2")
        resultat[f"codes_{champ}"] = np.array(codes)
    return resultat


TABLE = modeles.Forets(table())
NOTES = modeles.noter(TABLE)


def note(champignon, foret, chaleur=18):
    return float(modeles.corriger(champignon, NOTES[champignon][NUMEROS[foret]], np.float32(chaleur)))


class Arbres(unittest.TestCase):
    def test_parts(self):
        parts = TABLE.parts[TABLE.combinaison]
        def part(foret, arbre):
            return float(parts[NUMEROS[foret], modeles.ARBRES.index(arbre)])
        self.assertAlmostEqual(1, part("pin_sable", "pin_gris"), 5)
        self.assertAlmostEqual(.5, part("hetraie", "erable_sucre"), 5)
        self.assertEqual(0, parts[NUMEROS["vide"]].sum())
        # Des résineux sans nom sont partagés comme les forêts connues du même type écologique : ici, du pin gris.
        self.assertGreater(part("indetermine", "pin_gris"), .9)
        self.assertAlmostEqual(1, parts[NUMEROS["indetermine"]].sum(), 4)

    def test_chaque_code_nomme_des_arbres_connus(self):
        for groupe in modeles.GROUPES.values():
            self.assertLessEqual(set(groupe), set(modeles.ARBRES))
        self.assertLessEqual(set(modeles.PRECIS.values()), set(modeles.ARBRES))

    def test_l_age_ne_deborde_pas(self):
        """Un âge gardé en entier de 8 bits donnait la même note à une forêt de 10 ans qu'à une forêt mûre."""
        self.assertEqual("f", TABLE.age.dtype.kind)

    def test_sable(self):
        for code, part in {"2BE": 1, "4GS": 1, "4GA": 0, "1AY": .4, "8AY": .4, "R1A": .4, "7E": 0, "5A": 0, "": 0}.items():
            self.assertEqual(part, modeles._sable(code), code)


class Champignons(unittest.TestCase):
    def test_bornes(self):
        for nom, notes in NOTES.items():
            self.assertTrue(((notes >= 0) & (notes <= 1)).all(), nom)

    def test_rien_sans_foret(self):
        for nom in NOTES:
            for foret in ("eau", "champ", "vide"):
                self.assertEqual(0, note(nom, foret), (nom, foret))

    def test_meilleure_foret(self):
        """Chaque champignon préfère la forêt que donnent les études."""
        attendu = {"chanterelle": "sapiniere", "cepe": "plantation", "lactaire": "plantation", "bolet": "betulaie_blanche",
                   "matsutake": "pin_sable", "homard": "pin_sable", "tubulaire": "pessiere_humide", "hydne": "sapiniere",
                   "trompette": "chenaie", "morille": "frenaie", "morillefeu": "pin_sable", "chaga": "betulaie_jaune",
                   "pleurote": "tremblaie", "herisson": "hetraie", "soufre": "chenaie", "maitake": "chenaie"}
        self.assertEqual(set(modeles.MODELES), set(attendu))
        for nom, foret in attendu.items():
            meilleures = [f for f in FORETS if note(nom, f) >= max(note(nom, g) for g in FORETS) - 1e-6]
            self.assertIn(foret, meilleures, nom)
            self.assertGreater(note(nom, foret), .5, nom)

    def test_les_fiches_du_quebec(self):
        """Ce que disent les sources relues le 28 décembre 2026 : ne pas y revenir sans une source."""
        for foret in ("sapiniere", "plantation", "pin_till"):  # la chanterelle n'est pas réservée au sable
            self.assertGreater(note("chanterelle", foret), .4, foret)
        self.assertGreater(note("tubulaire", "melezin"), .6)
        self.assertGreater(note("tubulaire", "pessiere_humide"), 1.3 * note("tubulaire", "pessiere"))
        self.assertGreater(note("hydne", "sapiniere"), note("hydne", "chenaie"))
        self.assertGreater(note("lactaire", "sapiniere"), .6)
        self.assertGreater(note("cepe", "plantation"), 1.3 * note("cepe", "epinettes_jeunes"))
        self.assertGreater(note("matsutake", "pin_sable"), 2 * note("matsutake", "pin_jeune"))
        self.assertLess(note("chanterelle", "pessiere"), .75 * note("chanterelle", "sapiniere"))

    def test_morille_de_feu(self):
        def force(annee, mois):
            return float(modeles.force_du_feu(np.array([(annee - 2000) * 100 + mois], "i2"))[0])
        self.assertEqual(0, float(modeles.force_du_feu(np.zeros(1, "i2"))[0]))
        self.assertEqual(1, force(2026, 6))
        self.assertGreater(force(2026, 6), force(2026, 4))
        self.assertGreater(force(2026, 6), force(2025, 6))
        self.assertEqual(0, force(2023, 6))
        self.assertGreater(note("morillefeu", "brulee"), .5)  # une forêt brûlée que la carte ne nomme plus
        self.assertEqual({0}, {note(nom, "brulee") for nom in modeles.MODELES if nom != "morillefeu"})
        self.assertEqual(modeles.ANNEE_FEU, max(mycologie.ANNEES_FEUX))
        self.assertEqual(3, len(mycologie.ANNEES_FEUX))

    def test_ce_qui_corrige(self):
        self.assertGreater(note("chaga", "betulaie_jaune"), 2 * note("chaga", "betulaie_jeune"))  # l'âge
        self.assertGreater(note("soufre", "chenaie"), 2 * note("soufre", "chenaie_humide"))  # le drainage
        self.assertGreater(note("homard", "pin_sable"), 1.1 * note("homard", "pin_till"))  # le sable
        self.assertLess(note("homard", "pessiere"), .7 * note("homard", "sapiniere"))  # les arbres

    def test_chaleur(self):
        for nom in modeles.MODELES:
            chaud, froid = note(nom, "chenaie", 18), note(nom, "chenaie", 13)
            (self.assertGreater if nom in modeles.CHALEUR else self.assertEqual)(chaud, froid, nom)


class Zones(unittest.TestCase):
    PLEIN = mycologie.MAILLE ** 2

    def test_moyenne_des_environs(self):
        """L'eau et les champs ne baissent pas la note d'une forêt, sauf si la forêt couvre moins de la moitié des environs."""
        foret = np.full((20, 20), float(self.PLEIN))
        self.assertAlmostEqual(.6, mycologie.des_environs(.6 * foret, foret)[10, 10])
        foret[:, 11:] = 0  # une rive : 60 % des carrés à la ronde sont boisés
        self.assertAlmostEqual(.6, mycologie.des_environs(.6 * foret, foret)[10, 10])
        seul = np.zeros((20, 20))
        seul[10, 10] = self.PLEIN  # un boisé isolé : un carré sur 25
        self.assertAlmostEqual(.6 * 2 / 25, mycologie.des_environs(.6 * seul, seul)[10, 10])

    def test_sommes(self):
        self.assertEqual([[4, 4]], mycologie._sommes(np.ones((3, 5)), 2).tolist())
        self.assertEqual(0, mycologie.BLOC % (mycologie.MAILLE * mycologie.FIN))

    def test_meilleur_tiers(self):
        """La limite ne compte que les endroits où poussent les arbres du champignon."""
        notes = np.concatenate([np.zeros(5000), np.arange(500, 3500)])
        self.assertAlmostEqual(1000, (notes >= mycologie.seuil(notes)).sum(), delta=2)
        self.assertAlmostEqual(2550, (notes >= mycologie.seuil(notes, .85)).sum(), delta=2)
        self.assertLessEqual(set(mycologie.LARGES), set(modeles.MODELES))


class Textes(unittest.TestCase):
    def test_une_couche_par_modele(self):
        import facultatives
        self.assertEqual(set(modeles.MODELES), set(facultatives.MYCOLOGIE))
        self.assertLessEqual(set(modeles.MODELES), set(facultatives.recettes()))

    def test_le_texte_dit_ce_que_fait_le_calcul(self):
        """Le bouton « ? » doit donner exactement les arbres et les températures du modèle."""
        import facultatives
        for nom, modele in modeles.MODELES.items():
            texte = facultatives.lire_recette(nom)["methode"].replace("\u00a0", " ")
            poids = re.findall(r"(\w+)=([\d.]+)", re.search(r"\.hote\((.*?)\)", inspect.getsource(modele), re.S)[1])
            self.assertTrue(poids, nom)
            arbres = re.search("- Arbres : (.*?)\\. Chaque arbre", texte)[1].split(", ")
            self.assertEqual({f"{modeles.NOMS_ARBRES[arbre]} {float(p) * 100:.0f} %" for arbre, p in poids}, set(arbres), nom)
            part = mycologie.LARGES.get(nom)
            self.assertIn(f"{part * 100:.0f} %" if part else "Zone colorée : le meilleur tiers", texte, nom)
            self.assertEqual(nom in modeles.CHALEUR, "Température moyenne" in texte, nom)
            for degres in modeles.CHALEUR.get(nom, ())[1:]:
                self.assertIn(f"{degres:g} °C".replace(".", ","), texte, nom)


if __name__ == "__main__":
    unittest.main()
