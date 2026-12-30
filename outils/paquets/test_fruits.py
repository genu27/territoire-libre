#!/opt/homebrew/bin/python3 -I
"""Tests du modèle des fruits sauvages, sur de petites forêts inventées, et de ses textes."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import facultatives  # noqa: E402
import faune  # noqa: E402  (rend numpy accessible)
import faune_modeles  # noqa: E402
import fruits  # noqa: E402
import fruits_endroits as endroits  # noqa: E402
import fruits_modeles as modeles  # noqa: E402
import fruits_textes as textes  # noqa: E402
import fruits_verification as verification  # noqa: E402
import mycologie  # noqa: E402

np = faune.np
CHAMPS = ("type_couv", "cl_dens", "cl_haut", "co_ter", "cl_drai", "dep_sur", "perturb", "type_eco", "origine")
FORETS = {
    #                    couvert densité hauteur terrain drainage dépôt perturbation type origine
    "vide": ("", "", "", "", "", "", "", "", ""),
    "dense": ("R", "A", "2", "", "30", "1A", "", "RE22", ""),
    "claire": ("R", "D", "2", "", "30", "1A", "", "RE22", ""),
    "jeune": ("R", "B", "4", "", "30", "1A", "", "RE22", "CPR"),
    "mure": ("R", "B", "3", "", "30", "1A", "", "RE22", "CPR"),
    "coupe": ("", "", "", "", "30", "2BE", "", "RE22", "CPRS_U"),
    "brulis": ("", "", "", "", "20", "R1A", "", "RE21", "BR"),
    "tourbiere_a": ("", "", "", "DH", "60", "7T", "", "TOB9", ""),
    "tourbiere_b": ("", "", "", "DH", "60", "7T", "", "RE39", ""),
    "lac": ("", "", "", "EAU", "", "", "", "", ""),
    "champ": ("", "", "", "A", "30", "5A", "", "", ""),
}
NUMEROS = {nom: i for i, nom in enumerate(FORETS)}


def table():
    lignes, resultat = list(FORETS.values()), {}
    for i, champ in enumerate(CHAMPS):
        resultat[f"codes_{champ}"], resultat[champ] = np.unique(np.array([f[i] for f in lignes]), return_inverse=True)
    return resultat


TABLE = modeles.Table(table())


def categorie(facteur, foret):
    return TABLE.categories[facteur][TABLE.codes[facteur][NUMEROS[foret]]]


def part(fruit, foret, depuis=200):
    return float(modeles.fructification(TABLE, fruit, np.full(len(FORETS), depuis))[NUMEROS[foret]])


class Peuplements(unittest.TestCase):
    def test_ce_que_les_placettes_decrivent(self):
        """Un lac ou un champ n'a jamais été relevé : le modèle n'en dit rien."""
        self.assertEqual({"vide", "lac", "champ"}, {nom for nom, i in NUMEROS.items() if not TABLE.decrit[i]})

    def test_origines(self):
        self.assertEqual(("coupe", "coupe", "feu", ""), tuple(categorie("origine", f) for f in ("coupe", "jeune", "brulis", "dense")))
        self.assertEqual(("ouvert", "tourbiere", ""), tuple(categorie("ouvert", f) for f in ("coupe", "tourbiere_a", "dense")))

    def test_sols(self):
        self.assertEqual(("mince", "organique", "argile", ""), tuple(categorie("sol", f) for f in ("brulis", "tourbiere_a", "champ", "dense")))
        self.assertGreater(TABLE.sable[NUMEROS["coupe"]], TABLE.sable[NUMEROS["dense"]])

    def test_une_tourbiere_est_la_meme_partout(self):
        """Son type écologique change d'un feuillet à l'autre : il dessinait un faux rectangle sur la carte."""
        self.assertEqual(("", ""), (categorie("vegetation", "tourbiere_a"), categorie("vegetation", "tourbiere_b")))
        self.assertEqual("RE2", categorie("vegetation", "dense"))

    def test_colonnes_reprises(self):
        """La carte a les colonnes du modèle, même si une catégorie y manque."""
        noms = {"densite": ["A", "D"], "sol": ["mince"]}
        repris, tableau = modeles.colonnes(TABLE, noms)
        self.assertEqual((noms, (len(FORETS), 4)), (repris, tableau.shape))
        self.assertEqual([1, 0, 0], tableau[NUMEROS["dense"], :3].tolist())


class Fructification(unittest.TestCase):
    def test_lumiere(self):
        for fruit in modeles.FRUITS:
            self.assertLess(part(fruit, "dense"), part(fruit, "claire"), fruit)
            self.assertLessEqual(part(fruit, "jeune"), part(fruit, "mure"), fruit)
            self.assertEqual(1, part(fruit, "tourbiere_a"), fruit)
        self.assertLess(part("framboise", "dense"), part("catherinette", "dense"))

    def test_annees_depuis_la_coupe(self):
        self.assertAlmostEqual(modeles.DEBUT, part("bleuet", "coupe", 0), 5)
        self.assertLess(part("bleuet", "coupe", 3), part("framboise", "coupe", 3))
        self.assertEqual((1, 1), (part("framboise", "coupe", 3), part("bleuet", "brulis", 6)))
        # La date de coupe d'une forêt déjà refermée ne compte plus.
        self.assertEqual(part("bleuet", "mure", 0), part("bleuet", "mure", 100))


class Endroits(unittest.TestCase):
    def test_etendre(self):
        point = np.zeros((7, 7), bool)
        point[3, 3] = True
        self.assertEqual((9, 25), (endroits.etendre(point, 1).sum(), endroits.etendre(point, 2).sum()))
        self.assertFalse(endroits.etendre(point, 1)[0].any())

    def test_coupes_recentes(self):
        """Une coupe compte de la 2e à la 20e année, tant que ses arbres sont bas."""
        def choisies(depuis):
            dans = endroits.recentes(TABLE, np.full(len(FORETS), faune_modeles.ANNEE - depuis))
            return {nom for nom, i in NUMEROS.items() if dans[i]}
        self.assertEqual([set(), {"coupe", "brulis"}, {"coupe", "brulis"}, set()], [choisies(n) for n in (1, 2, 20, 21)])

    def test_note_minimale(self):
        """10 pixels notés 9 et 90 pixels notés 1 : les premiers font la moitié du total."""
        comptes = np.zeros(11)
        comptes[9], comptes[1] = 10, 90
        self.assertEqual((9, 1), (endroits.note_minimale(comptes, .4), endroits.note_minimale(comptes, .8)))

    def test_ouvrir_un_peuplement(self):
        """Au bord d'une route, une forêt dense et une claire du même sol ont la même note."""
        noms = {f: [c for c in TABLE.categories[f] if c] for f in modeles.FACTEURS}
        n = sum(map(len, noms.values()))
        poids = np.random.default_rng(1).normal(size=1 + 2 + n + 1).astype("f4")
        parts = np.eye(2, dtype="f4")
        telles, ouvertes = endroits.notes_peuplements(TABLE, parts, np.zeros(len(FORETS), int), poids, noms)
        dense, claire = NUMEROS["dense"], NUMEROS["claire"]
        self.assertAlmostEqual(float(ouvertes[dense]), float(ouvertes[claire]), 5)
        self.assertNotAlmostEqual(float(telles[dense]), float(telles[claire]), 3)

    def test_choix(self):
        for fruit, genres in modeles.ENDROITS.items():
            self.assertIn(fruit, modeles.FRUITS)
            self.assertLessEqual(set(genres), set(endroits.CLASSES), fruit)
        self.assertLessEqual(modeles.SANS_ZONES, set(modeles.ENDROITS))
        self.assertEqual(len(endroits.CLASSES), len(set(endroits.CLASSES.values()) - {1, 2}))


class Verification(unittest.TestCase):
    def test_comparer(self):
        """Une mention compte si au moins 20 autres plantes sont notées autour."""
        temoins = np.stack([np.arange(40) * 100., np.zeros(40)], 1)
        points = np.array([[2000., 0], [900_000., 0]])
        nombre, part, temoin = verification.comparer(points, np.array([True, True]), temoins, np.arange(40) < 10)
        self.assertEqual((1, 100, 25), (nombre, part, temoin))

    def test_moities(self):
        """Tout un carré de 50 km est du même côté, et chaque côté a sa part."""
        x, y = np.meshgrid(np.arange(40) * 50_000. + 1, np.arange(40) * 50_000. + 1)
        carres = np.stack([x.ravel(), y.ravel()], 1)
        moitie = verification.reservee(carres)
        self.assertTrue((moitie == verification.reservee(carres + 49_000)).all())
        self.assertAlmostEqual(.5, moitie.mean(), delta=.1)


class Calcul(unittest.TestCase):
    def test_ajuster(self):
        """Retrouve les poids d'une plante inventée, et reste sage quand une catégorie n'a aucune présence."""
        hasard = np.random.default_rng(2)
        x = hasard.integers(0, 2, (20000, 3)).astype("f4")
        x[:, 2] = np.arange(20000) < 40
        note = -2 + 1.5 * x[:, 0] - 1 * x[:, 1]
        y = (hasard.random(20000) < 1 / (1 + np.exp(-note))) & (x[:, 2] == 0)
        poids = modeles.ajuster(x, y, np.full(3, 3.0))
        np.testing.assert_allclose([-2, 1.5, -1], poids[:3], atol=.12)
        self.assertTrue(-5 < poids[3] < -.5)

    def test_plante_rare(self):
        """Sans réduire le pas, la méthode de Newton s'éloignait et donnait des notes à l'envers."""
        x = np.concatenate([np.eye(2, dtype="f4")[np.arange(5000) % 2], np.linspace(-6, 6, 5000, dtype="f4")[:, None]], 1)
        y = np.arange(5000) >= 4975
        poids = modeles.ajuster(x, y, np.full(3, 1.0))
        self.assertGreater(modeles.aire_sous_la_courbe(poids[0] + x @ poids[1:], y), .99)

    def test_aire_sous_la_courbe(self):
        self.assertEqual(1, modeles.aire_sous_la_courbe(np.arange(10.), np.arange(10) >= 7))
        self.assertEqual(0, modeles.aire_sous_la_courbe(-np.arange(10.), np.arange(10) >= 7))

    def test_region_sans_saut(self):
        """La région corrige la note peu à peu : jamais plus de quelques millièmes d'un carré de 300 m à l'autre."""
        x = np.arange(0, 600e3, 300.)
        lieux = modeles.lieux(x, np.zeros(len(x)), np.full(len(x), 15.), np.array([[200e3, 0], [400e3, 0]]))
        self.assertEqual(5, lieux.shape[1])
        self.assertLess(np.abs(np.diff(lieux[:, 3:], axis=0)).max(), .002)

    def test_seuil(self):
        """Les meilleurs endroits réunissent la part demandée du total."""
        notes = np.concatenate([np.zeros(100), np.full(10, 50), np.full(100, 5)])
        self.assertEqual((50, 5), (fruits.seuil(notes, .5), fruits.seuil(notes, .8)))
        self.assertGreater(*fruits.PARTS)


class Textes(unittest.TestCase):
    def test_une_couche_par_modele(self):
        self.assertEqual(set(modeles.FRUITS), set(facultatives.FRUITS))
        self.assertEqual(set(modeles.FRUITS), set(textes.mesures()["fruits"]))
        self.assertLessEqual(set(modeles.FRUITS), set(facultatives.recettes()))

    def test_les_mesures_sont_celles_du_modele(self):
        """Le « ? » cite fruits_mesures.json : il doit dater de ce modèle."""
        self.assertEqual(round(100 * modeles.DEBUT), textes.mesures()["debut"])
        for nom, (_, besoin) in modeles.FRUITS.items():
            m = textes.mesures()["fruits"][nom]
            self.assertEqual([round(100 * p) for p in modeles.LUMIERE[besoin]], m["lumiere"], nom)
            self.assertEqual((round(100 * modeles.JEUNE[besoin]), 3 if nom in modeles.RAPIDES else 6), (m["jeune"], m["reprise"]), nom)
            self.assertEqual(list(modeles.ENDROITS.get(nom, ())), m.get("endroits", []), nom)
            self.assertEqual(nom in modeles.SANS_ZONES, "avec" not in m, nom)
            self.assertGreater(m.get("avec", 1), m.get("sans", 0), nom)

    def test_mieux_que_le_hasard(self):
        """Un fruit reste sur la carte s'il est noté plus souvent dans ses endroits que l'ensemble des plantes des environs."""
        for nom, m in textes.mesures()["fruits"].items():
            self.assertGreater(m["mentions"]["zone"], m["mentions"]["temoin"], nom)

    def test_noms(self):
        """Chaque milieu et chaque arbre des mesures a un nom français."""
        for m in textes.mesures()["fruits"].values():
            self.assertEqual((set(textes.MILIEUX), set(textes.SOLS), set(textes.CHALEURS)), (set(m["milieux"]), set(m["sols"]), set(m["chaleurs"])))
            self.assertLessEqual(set(m["arbres"]), set(textes.ARBRES))

    def test_pourcent(self):
        self.assertEqual(["43 %", "2,1 %", "2 %", "10 %", "presque 0 %"], [textes.pourcent(v) for v in (43.4, 2.1, 2.0, 9.96, 0)])

    def test_texte_complet(self):
        for nom in facultatives.FRUITS:
            recette = facultatives.lire_recette(nom)
            entree = facultatives.entree_catalogue(nom, recette, "2026-06-12", [])
            titres = [ligne for ligne in entree["methode"].splitlines() if ligne.startswith("## ")]
            petits = ["## Petits endroits"] if nom in modeles.ENDROITS else []
            self.assertEqual(["## Ce qui compte", *petits, "## Espèces", "## Études", "## Vérification", "## Données utilisées",
                              "## Du calcul à la carte", "## Limites"], titres, nom)
            self.assertEqual("fruits", entree["groupe"]["id"])
            self.assertEqual((f"fruits-{nom}", 1, True), (recette["preparation"], recette["simplification"], recette["masquee"]), nom)
            self.assertFalse(entree["classesCommutables"], f"{nom} : un seul interrupteur par fruit")
            genres, zones = modeles.ENDROITS.get(nom, ()), [] if nom in modeles.SANS_ZONES else [(2, 62), (1, 32)]
            self.assertEqual([(endroits.CLASSES[g], 75) for g in genres] + zones, [(c["valeur"], c["opacite"]) for c in recette["classes"]], nom)
            self.assertEqual([textes.ENDROITS[g][0] for g in genres], [c["nom"] for c in recette["classes"][:len(genres)]], nom)
            self.assertEqual("route" in genres, "transport terrestre" in entree["methode"], nom)
            self.assertNotIn("{", entree["methode"], nom)
            self.assertNotRegex(entree["methode"], r" [:%»]|« |\d (?:m|km|ha|ans)\b", nom)

    def test_du_calcul_a_la_carte(self):
        """La partie commune du texte donne les vrais réglages."""
        texte, hectares = textes.ZONES.replace("\u00a0", " "), (mycologie.FIN * faune.PIXEL) ** 2 / 10_000
        cote = f"{(2 * fruits.VOISINES + 1) * mycologie.MAILLE * faune.PIXEL / 1000:g} km".replace(".", ",")
        self.assertIn(f"la moyenne d'un carré de {cote}", texte)
        self.assertIn(f"Une tache de moins de {round(fruits.LISSAGE * hectares, -1):.0f} ha", texte)
        self.assertIn(f"une ville de plus de {mycologie.TACHE_MIN * hectares:.0f} ha", texte)
        self.assertIn(f"simplifiés à {mycologie.TOLERANCE} m près", texte)
        self.assertEqual((.8, .5), fruits.PARTS)
        self.assertIn("la moitié du total des notes du Québec", texte)
        self.assertIn("jusqu'à 80 %", texte)

    def test_petits_endroits(self):
        """Le texte des petits endroits donne les vrais réglages."""
        texte = textes.petits_endroits("framboise").replace("\u00a0", " ")
        self.assertIn("de {} à {} ans après".format(*endroits.ANS), texte)
        self.assertIn(f"{100 * endroits.PART:.0f} % du total", texte)
        self.assertIn(f"moins de {endroits.TACHE_MIN * faune.PIXEL ** 2 / 10_000:.0f} ha", texte)
        self.assertEqual("", textes.petits_endroits("mure"))
        self.assertIn("est un choix", texte)
        self.assertNotIn("est un choix", textes.petits_endroits("bleuet"))

    def test_couleurs(self):
        """Chaque fruit a sa couleur : celle de ses zones, ou de ses premiers endroits s'il n'a pas de zones."""
        for champ in ("couleur", "couleur_sombre"):
            couleurs = {facultatives.lire_recette(nom)["classes"][0 if nom in modeles.SANS_ZONES else -1][champ] for nom in facultatives.FRUITS}
            self.assertEqual(len(facultatives.FRUITS), len(couleurs))


if __name__ == "__main__":
    unittest.main()
