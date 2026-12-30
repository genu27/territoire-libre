#!/opt/homebrew/bin/python3 -I
"""Tests des modèles de champignons, sur de petites forêts inventées, et de leurs textes."""
import json
import re
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import facultatives  # noqa: E402
import faune  # noqa: E402  (rend numpy accessible)
import mycologie  # noqa: E402
import mycologie_endroits as endroits  # noqa: E402
import mycologie_est as est  # noqa: E402
import mycologie_modeles as modeles  # noqa: E402
import mycologie_textes as textes  # noqa: E402
import mycologie_verification as verification  # noqa: E402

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
    "pruche_erable": ("M", "PUESES", "B", "2", "90", "", "20", "1A", "", "FE32", ""),
    "cedriere": ("R", "TOTO", "B", "3", "90", "", "50", "1A", "", "RC38", ""),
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
        attendu = {"chanterelle": "sapiniere", "cepe": "plantation", "lactaire": "sapiniere", "bolet": "tremblaie",
                   "matsutake": "pin_sable", "homard": "pin_sable", "tubulaire": "pessiere_humide", "hydne": "sapiniere",
                   "trompette": "chenaie", "morille": "frenaie", "morillefeu": "pin_sable", "chaga": "betulaie_blanche",
                   "pleurote": "tremblaie", "herisson": "hetraie", "soufre": "chenaie", "maitake": "chenaie"}
        self.assertEqual(set(modeles.MODELES), set(attendu))
        for nom, foret in attendu.items():
            meilleures = [f for f in FORETS if note(nom, f) >= max(note(nom, g) for g in FORETS) - 1e-6]
            self.assertIn(foret, meilleures, nom)
            self.assertGreater(note(nom, foret), .5, nom)

    def test_les_fiches_du_quebec(self):
        """Ce que disent les sources relues le 28 décembre 2026 : ne pas y revenir sans une source."""
        for foret in ("sapiniere", "pin_till"):  # la chanterelle n'est pas réservée au sable
            self.assertGreater(note("chanterelle", foret), .4, foret)
        self.assertGreater(note("tubulaire", "melezin"), .5)
        self.assertGreater(note("tubulaire", "pessiere_humide"), 1.3 * note("tubulaire", "pessiere"))
        self.assertGreater(note("hydne", "sapiniere"), note("hydne", "chenaie"))
        self.assertGreater(note("lactaire", "sapiniere"), .6)  # il ne dépend pas du thuya
        self.assertGreater(note("cepe", "plantation"), 1.3 * note("cepe", "sapiniere"))
        self.assertGreater(note("matsutake", "pin_sable"), 2 * note("matsutake", "pin_jeune"))
        self.assertLess(note("chanterelle", "pessiere"), .85 * note("chanterelle", "sapiniere"))

    def test_une_foret_de_40_ans_suffit_aux_champignons_du_sol(self):
        """L'ancienne règle, 0,15 à 20 ans et 1 à 110 ans, plaçait mal le cèpe, le pied-de-mouton, les bolets et le pleurote."""
        for nom in ("chanterelle", "cepe", "bolet", "hydne", "lactaire", "trompette", "homard", "morille", "pleurote"):
            self.assertEqual((.3, 10, 40), modeles.MODELES[nom].age, nom)
        for nom in ("tubulaire", "chaga", "herisson", "soufre", "maitake"):
            self.assertEqual(120, modeles.MODELES[nom].age[2], nom)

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
        self.assertGreater(note("chaga", "betulaie_jaune"), 1.8 * note("chaga", "betulaie_jeune"))  # l'âge
        self.assertGreater(note("soufre", "chenaie"), 1.6 * note("soufre", "chenaie_humide"))  # le drainage
        self.assertGreater(note("homard", "pin_sable"), 1.1 * note("homard", "pin_till"))  # le sable
        self.assertLess(note("homard", "hetraie"), .7 * note("homard", "sapiniere"))  # les arbres

    def test_chaleur(self):
        for nom in modeles.MODELES:
            chaud, froid = note(nom, "chenaie", 18), note(nom, "chenaie", 13)
            (self.assertGreater if nom in modeles.CHALEUR else self.assertEqual)(chaud, froid, nom)


class Est(unittest.TestCase):
    """Preuves de l'est du Canada et du nord-est des États-Unis."""

    def test_poids(self):
        for nom, m in modeles.MODELES.items():
            poids = modeles.poids_arbres(nom)
            self.assertEqual(1, max(poids.values()), nom)
            self.assertLessEqual(set(poids), set(modeles.ARBRES), nom)
            # Un arbre absent des études n'entre que si les deux autres preuves le désignent.
            for arbre in poids.keys() - (m.etudes if m else modeles.ARBRES_FEU).keys():
                preuves = modeles.est()["champignons"][nom]
                self.assertGreater(preuves["etiquettes"]["arbres"][arbre], 1, (nom, arbre))
                self.assertGreater(preuves["cartes"]["arbres"][arbre], 0, (nom, arbre))

    def test_un_champignon_par_modele(self):
        noms = {nom for nom in modeles.MODELES if nom != "morillefeu"}
        self.assertEqual(noms, set(est.ESPECES))
        self.assertEqual(noms, set(modeles.est()["champignons"]))
        for codes in (est.CODES_CANADA, est.CODES_EU, est.MOTS):
            self.assertEqual(set(modeles.ARBRES), set(codes))

    def test_arbres_nommes(self):
        self.assertEqual({"sapin": 1, "epinette_blanche": 1}, est.arbres_nommes("Under balsam fir and white spruce"))
        self.assertEqual({"epinette_norvege": 1}, est.arbres_nommes("Picea abies plantation"))
        self.assertEqual({"pruche": 1}, est.arbres_nommes("Sous les pruches"))
        self.assertEqual({"bouleau_blanc": .5, "bouleau_jaune": .5}, est.arbres_nommes("on birch"))
        self.assertEqual({"bouleau_jaune": 1}, est.arbres_nommes("on yellow birch"))
        self.assertEqual({}, est.arbres_nommes("in moss along the trail"))

    def test_rapports(self):
        """Un arbre deux fois plus souvent nommé que pour les autres champignons a un rapport près de 2, et trois étiquettes ne suffisent pas."""
        fond = [("fond", "oak")] * 100 + [("fond", "beech")] * 100
        def rapport(etiquettes):
            return est.compter_etiquettes(fond + etiquettes)[0]["soufre"]["arbres"]["chene"]
        self.assertAlmostEqual(2, rapport([("soufre", "oak")] * 200), delta=.05)
        self.assertLess(rapport([("soufre", "oak")] * 3), 1.5)


class Endroits(unittest.TestCase):
    def test_genres(self):
        attendu = {"pruche": {"pruche_erable"}, "noix": {"hetraie", "chenaie", "chenaie_humide"}, "hetraie": {"hetraie"},
                   "chenaie": {"chenaie", "chenaie_humide"}, "betulaie": {"betulaie_blanche", "betulaie_jaune"}, "cedriere": {"cedriere"},
                   "tourbiere": {"pessiere_humide", "melezin", "cedriere"}, "plantation": {"plantation"}, "pinede": {"pin_sable", "indetermine"},
                   "frenaie": {"frenaie"}}
        self.assertEqual(set(endroits.GENRES), set(attendu))
        for genre, forets in attendu.items():
            dedans = endroits.du_genre(TABLE, genre)
            self.assertEqual(forets, {nom for nom, i in NUMEROS.items() if dedans[i]}, genre)

    def test_classes(self):
        self.assertEqual(set(endroits.GENRES) | {"route"}, set(endroits.CLASSES))
        self.assertEqual(len(endroits.CLASSES), len(set(endroits.CLASSES.values()) - {0, 1}))
        classes, bords = endroits.classes_peuplements(TABLE, NOTES)
        noms = list(modeles.ENDROITS)
        self.assertEqual(endroits.CLASSES["pruche"], classes[noms.index("trompette")][NUMEROS["pruche_erable"]])
        self.assertEqual(0, classes[noms.index("trompette")][NUMEROS["pessiere"]])
        # Un bord de chemin n'est coloré que si ses arbres conviennent, et pour la chanterelle seulement.
        self.assertTrue(bords[noms.index("chanterelle")][NUMEROS["sapiniere"]])
        self.assertFalse(bords[noms.index("chanterelle")][NUMEROS["champ"]])
        self.assertEqual({"chanterelle"}, {noms[i] for i in np.flatnonzero(bords.any(1))})


class Verification(unittest.TestCase):
    def test_comparer(self):
        """Des découvertes toujours dans la carte, parmi des champignons qui y sont une fois sur deux."""
        points, fond = np.stack([np.arange(20.) * 1000, np.zeros(20)], 1), np.stack([np.arange(100.) * 100, np.full(100, 500.)], 1)
        dedans = np.arange(100) % 2 == 0
        self.assertEqual({"lieux": 20, "zone": 100, "temoin": 50, "mieux": True}, verification.comparer(points, np.ones(20, bool), fond, dedans))
        self.assertFalse(verification.comparer(points, np.arange(20) % 2 == 0, fond, dedans)["mieux"])
        self.assertFalse(verification.comparer(points[:10], np.ones(10, bool), fond, dedans)["mieux"])  # trop peu de lieux
        self.assertEqual({"lieux": 0}, verification.comparer(points + 1e6, np.ones(20, bool), fond, dedans))


class Zones(unittest.TestCase):
    PLEIN = mycologie.MAILLE ** 2

    def test_moyenne_des_environs(self):
        """L'eau et les champs ne baissent pas la note d'une forêt, sauf si la forêt couvre moins de la moitié des environs."""
        foret = np.full((20, 20), float(self.PLEIN))
        self.assertAlmostEqual(.6, mycologie.des_environs(.6 * foret, foret, 2)[10, 10])
        foret[:, 11:] = 0  # une rive : 60 % des carrés à la ronde sont boisés
        self.assertAlmostEqual(.6, mycologie.des_environs(.6 * foret, foret, 2)[10, 10])
        seul = np.zeros((20, 20))
        seul[10, 10] = self.PLEIN  # un boisé isolé : un carré sur 25
        self.assertAlmostEqual(.6 * 2 / 25, mycologie.des_environs(.6 * seul, seul, 2)[10, 10])
        self.assertAlmostEqual(.6, mycologie.des_environs(.6 * seul, seul, 0)[10, 10])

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
        self.assertEqual(set(modeles.MODELES), set(facultatives.MYCOLOGIE))
        self.assertLessEqual(set(modeles.MODELES), set(facultatives.recettes()))
        self.assertEqual(set(endroits.CLASSES), set(textes.ENDROITS))
        self.assertEqual(set(modeles.ARBRES), set(textes.ARBRES))

    def test_les_mesures_sont_celles_du_modele(self):
        """Le « ? » cite mycologie_mesures.json : il doit dater de ce modèle."""
        self.assertEqual(verification.sources(), {cle: textes.mesures()[cle] for cle in ("etiquettes", "mailles", "etats")})
        for nom, m in modeles.MODELES.items():
            if m:
                reglages = json.loads(json.dumps(verification.decrire(nom)))
                self.assertEqual(reglages, {cle: textes.mesures()["champignons"][nom][cle] for cle in reglages}, nom)

    def test_texte_complet(self):
        for nom in modeles.MODELES:
            recette = facultatives.lire_recette(nom)
            entree = facultatives.entree_catalogue(nom, recette, "2026-06-12", [])
            genres = modeles.ENDROITS.get(nom, ())
            titres = [ligne for ligne in entree["methode"].splitlines() if ligne.startswith("## ")]
            self.assertEqual(["## Ce qui compte", *(["## Petits endroits"] if genres else []), "## Études", "## Vérification", "## Données utilisées",
                              "## Du calcul à la carte", "## Limites"], titres, nom)
            self.assertFalse(entree["classesCommutables"], f"{nom} : un seul interrupteur par champignon")
            self.assertEqual([(endroits.CLASSES[g], textes.ENDROITS[g][0], 75) for g in genres] + [(1, "Milieu favorable", 45)],
                             [(c["valeur"], c["nom"], c["opacite"]) for c in recette["classes"]], nom)
            self.assertNotIn("{", entree["methode"], nom)
            self.assertNotRegex(entree["methode"], r" [:%»]|« |\d (?:m|km|ha|ans)\b", nom)
            self.assertEqual("route" in genres, "transport terrestre" in entree["methode"], nom)

    def test_reglages_ecrits_dans_les_textes(self):
        hectares = (mycologie.FIN * faune.PIXEL) ** 2 / 10_000
        for texte in (textes.CALCUL, textes.MORILLE_DE_FEU):
            self.assertIn(f"une ville de plus de {mycologie.TACHE_MIN * hectares:.0f} ha", texte)
            self.assertIn(f"simplifiés à {mycologie.TOLERANCE} m près", texte)
        self.assertIn(f"au moins {mycologie.ZONE_MIN / 10_000:.0f} ha", textes.MORILLE_DE_FEU)
        self.assertIn("moins de 2 ha", textes.petits_endroits(textes.mesures()["champignons"]["cepe"]))
        self.assertEqual({.5, .6}, set(mycologie.LARGES.values()))

    def test_morille_de_feu(self):
        """Son texte est écrit à la main : il doit donner les arbres du modèle."""
        texte = facultatives.lire_recette("morillefeu")["methode"].replace("\u00a0", " ")
        arbres = re.search("- Arbres : (.*?)\\. Chaque arbre", texte)[1].split(", ")
        self.assertEqual({f"{textes.ARBRES[a]} {100 * p:.0f} %" for a, p in modeles.ARBRES_FEU.items()}, set(arbres))
        self.assertIn(f"{100 * mycologie.LARGES['morillefeu']:.0f} %", texte)


if __name__ == "__main__":
    unittest.main()
