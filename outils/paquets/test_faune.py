#!/opt/homebrew/bin/python3 -I
"""Tests des modèles d'habitat, sur de petits milieux inventés."""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import faune  # noqa: E402  (rend numpy accessible)
import faune_modeles as modeles  # noqa: E402

np = faune.np
np.seterr(all="raise", under="ignore")
CHAMPS = ("type_couv", "gr_ess", "cl_dens", "cl_haut", "cl_age", "co_ter", "cl_drai", "dep_sur", "perturb", "type_eco")
VIDE, FEUILLUS, JEUNE, RESINEUX, CHAMP, EAU, COUPE, BATI, LIGNE = range(9)
# type_couv, gr_ess, cl_dens, cl_haut, cl_age, co_ter, cl_drai, dep_sur, perturb, an_origine
PEUPLEMENTS = [
    ("", "", "", "", "", "", "", "", "", "", 0),
    ("F", "ESBJ", "B", "2", "VIN", "", "20", "1A", "", "FE32", 0),
    ("M", "BPBPSB", "B", "5", "10", "", "20", "1A", "", "MS22", 2014),
    ("R", "SBSB", "A", "3", "70", "", "30", "1A", "", "RS22", 0),
    ("", "", "", "", "", "A", "", "", "", "", 0),
    ("", "", "", "", "", "EAU", "", "", "", "", 0),
    ("", "", "", "", "", "", "20", "1A", "", "MS22", 2024),
    ("", "", "", "", "", "HAB", "", "", "", "", 0),
    ("", "", "", "", "", "LTE", "", "", "", "", 0),
]
PRAIRIE, BLE, SOYA, POMMIERS = 122, 146, 158, 188  # codes de l'inventaire des cultures


def table():
    resultat = {"an_origine": np.array([p[-1] for p in PEUPLEMENTS], "u2"), "an_perturb": np.zeros(len(PEUPLEMENTS), "u2")}
    for i, champ in enumerate(CHAMPS):
        codes = [""] + sorted({p[i] for p in PEUPLEMENTS} - {""})
        resultat[champ] = np.array([codes.index(p[i]) for p in PEUPLEMENTS], "u2")
        resultat[f"codes_{champ}"] = np.array(codes)
    return resultat


def milieu(numeros, pente=0, sud=0, maisons=0.0, **reste):
    trame = np.zeros(numeros.shape)
    return modeles.Milieu(modeles.Peuplements(table()), numeros, trame + pente, trame + sud, (trame + maisons).astype("f4"), **reste)


def damier(a, b, cote=300, case=12):
    """Deux milieux en alternance, par carrés de 360 m."""
    y, x = np.indices((cote, cote)) // case
    return np.where((x + y) % 2, a, b)


def centre(note):
    milieu_ = note.shape[0] // 2
    return float(note[milieu_ - 24:milieu_ + 24, milieu_ - 24:milieu_ + 24].mean())


class Codes(unittest.TestCase):
    def test_age(self):
        for code, age in {"10": 10, "3010": 30, "120": 120, "12030": 120, "JIN": 50, "VIR": 120, "VIN30": 120, "": 0}.items():
            self.assertEqual(age, modeles.age_principal(code), code)

    def test_es_change_de_sens_avec_le_couvert(self):
        self.assertEqual((True, False, False, False), modeles.essences("ESFT", "F"))
        self.assertEqual((False, False, False, True), modeles.essences("ES", "R"))

    def test_melange(self):
        self.assertEqual((False, True, False, True), modeles.essences("SBSBBP", "M"))
        self.assertEqual((False, True, False, False), modeles.essences("BPBPSB", "M"))


class Outils(unittest.TestCase):
    def test_type_d_un_feuillu_sans_essence(self):
        """« FX » suit la végétation possible : érablière ou non. Un code précis n'est jamais changé."""
        lignes = [("", "", "")] + [("F", e, t) for e in ("FXFX", "BPFX") for t in ("FE32", "MS22")]
        table_ = {f"codes_{c}": np.array([""]) for c in CHAMPS} | {c: np.zeros(5, "u2") for c in (*CHAMPS, "an_origine", "an_perturb")}
        for i, champ in enumerate(("type_couv", "gr_ess", "type_eco")):
            table_[f"codes_{champ}"], table_[champ] = np.unique([ligne[i] for ligne in lignes], return_inverse=True)
        p = modeles.Peuplements(table_)
        self.assertEqual([False, True, False, False, False], p.tolerant.tolist())
        self.assertEqual([False, False, True, True, True], p.intolerant.tolist())

    def test_meme_sol_d_un_feuillet_a_l_autre(self):
        self.assertEqual({2}, {modeles.Peuplements._depot(c) for c in ("1A", "1AY", "8A", "8AY", "8CM")})
        self.assertEqual(0, modeles.Peuplements._depot("7T"))

    def test_moyenne_ronde_et_de_moins_en_moins_forte(self):
        point = np.zeros((101, 101))
        point[50, 50] = 1
        resultat = modeles.moyenne(point, 600)
        self.assertAlmostEqual(1, float(resultat.sum()), 4)
        etalement = float((resultat * (np.arange(101) - 50) ** 2).sum()) ** .5 * 30
        self.assertAlmostEqual(600 / 3 ** .5, etalement, delta=20)  # celui d'un carré de 600 m
        self.assertLess(float(resultat[50, 70]), .4 * float(resultat[50, 50]))

    def test_moyenne_comme_un_calcul_direct(self):
        valeurs = np.random.default_rng(1).random((20, 31))
        resultat = modeles._moyenne_carre(valeurs, 3)
        for y, x in ((0, 0), (10, 15), (19, 30), (3, 29)):
            attendu = valeurs[max(0, y - 3):y + 4, max(0, x - 3):x + 4].mean()
            self.assertAlmostEqual(attendu, float(resultat[y, x]), 5)

    def test_bordure(self):
        a = np.array([[True, False, False], [True, False, False]])
        self.assertEqual([[True, False, False]] * 2, modeles.bordure(a, ~a).tolist())

    def test_terrain_au_soleil_et_a_l_ombre(self):
        rangees = np.arange(20)[:, None] * 30 * np.tan(np.radians(10)) * np.ones((1, 20))
        for altitude, attendu in ((-rangees, (10, 10)), (rangees, (10, -10)), (-rangees.T, (10, 0))):
            self.assertEqual(attendu, tuple(int(t[5, 5]) for t in faune._terrain(altitude)))


class Animaux(unittest.TestCase):
    def note(self, nom, numeros, **reste):
        return centre(modeles.noter(milieu(numeros, **reste))[nom])

    def test_notes_entre_0_et_1_et_rien_sur_l_eau(self):
        numeros = damier(EAU, JEUNE)
        for nom, note in modeles.noter(milieu(numeros, pente=5, maisons=.01)).items():
            self.assertTrue(np.isfinite(note).all() and note.min() >= 0 and note.max() <= 1, nom)
            self.assertEqual(0, note[numeros == EAU].max(), nom)

    def test_les_dix_ont_une_aire(self):
        self.assertEqual(set(modeles.ESPECES), set(modeles.noter(milieu(damier(JEUNE, RESINEUX)))))

    def test_milieu_prefere(self):
        foret, campagne = damier(JEUNE, RESINEUX), damier(CHAMP, FEUILLUS)
        uniforme = np.full((300, 300), RESINEUX)
        for nom in ("orignal", "lievre", "loup"):
            self.assertGreater(self.note(nom, foret), self.note(nom, campagne), nom)
        for nom in ("renard", "raton", "marmotte", "lapin"):
            self.assertGreater(self.note(nom, campagne), self.note(nom, foret), nom)
        for nom in modeles.ESPECES:
            self.assertGreater(max(self.note(nom, foret), self.note(nom, campagne)), self.note(nom, uniforme), nom)

    def test_maisons(self):
        """Dix maisons au km² : l'orignal, l'ours et le loup baissent; le cerf, le renard et le raton non."""
        numeros = damier(JEUNE, FEUILLUS)
        for nom in ("orignal", "ours", "loup"):
            self.assertLess(self.note(nom, numeros, maisons=.009), .9 * self.note(nom, numeros), nom)
        for nom in ("cerf", "renard", "raton"):
            self.assertGreaterEqual(self.note(nom, numeros, maisons=.009), .99 * self.note(nom, numeros), nom)

    def test_pente_et_soleil(self):
        numeros = damier(JEUNE, RESINEUX)
        self.assertLess(self.note("orignal", numeros, pente=20), self.note("orignal", numeros))
        self.assertGreater(self.note("cerf", damier(FEUILLUS, RESINEUX), sud=10), self.note("cerf", damier(FEUILLUS, RESINEUX), sud=-10))

    def test_coupe_recente_moins_bonne(self):
        for nom in ("coyote", "loup"):
            self.assertGreater(self.note(nom, damier(JEUNE, RESINEUX)), self.note(nom, damier(COUPE, RESINEUX)), nom)

    def test_renard_une_coupe_ne_vaut_pas_un_champ(self):
        """La campagne d'abord, puis la repousse, la vieille forêt et enfin la coupe fraîche. Aucune forêt n'est à zéro."""
        campagne, repousse, vieille, coupe = (self.note("renard", n) for n in (
            damier(CHAMP, FEUILLUS), np.full((300, 300), JEUNE), np.full((300, 300), RESINEUX), np.full((300, 300), COUPE)))
        self.assertGreater(campagne, 1.3 * repousse)
        self.assertGreater(repousse, 1.3 * vieille)
        self.assertGreater(vieille, coupe)
        self.assertGreater(coupe, .05)

    def test_renard_neige(self):
        """La neige baisse la note d'au plus 20 %, et seulement quand elle est profonde."""
        peu, moyen, beaucoup = (self.note("renard", damier(JEUNE, FEUILLUS), climat={"neige": n}) for n in (40.0, 60.0, 150.0))
        self.assertAlmostEqual(.8, beaucoup / peu, places=2)
        self.assertGreater(moyen, .9 * peu)

    def test_cerf_selon_l_hiver_ou_un_ravage(self):
        numeros = damier(FEUILLUS, RESINEUX)
        doux, froid, enneige = ({"climat": {"neige": n, "froid": f}} for n, f in ((40, -8), (40, -13), (95, -8)))
        self.assertGreater(self.note("cerf", numeros, **doux), .4)
        for dur in (froid, enneige):
            # Un hiver dur dans toute la région : bien moins de cerfs, même l'été.
            self.assertLess(self.note("cerf", numeros, **dur), .7 * self.note("cerf", numeros, **doux))
            self.assertGreater(self.note("cerf", numeros, ravage=np.ones(numeros.shape, bool), **dur), 1.2 * self.note("cerf", numeros, **dur))

    def test_cerf_l_hiver_ne_coupe_pas_l_ete(self):
        """Une colline froide, comme au centre du parc du Mont-Tremblant, dans une région où le cerf passe l'été : la note perd au
        plus ses cinq mois d'hiver. Le reste de l'année, il n'y a pas de neige."""
        numeros = damier(FEUILLUS, RESINEUX)
        vallee, colline = (self.note("cerf", numeros, climat={"neige": n, "froid": f, "neige_region": 50, "froid_region": -10})
                           for n, f in ((45, -9), (100, -13)))
        self.assertLess(colline, vallee)
        self.assertGreater(colline, vallee - 5 / 12 - .001)
        self.assertGreater(colline, .3)

    def test_orignal_selon_les_loups_et_le_froid(self):
        numeros = damier(JEUNE, FEUILLUS)
        seul, avec_loups, chaud = (self.note("orignal", numeros, climat={"loups": l, "froid": f}) for l, f in ((0, -10), (1, -10), (0, -6)))
        self.assertGreater(seul, avec_loups)
        self.assertGreater(seul, 2 * chaud)

    def test_neige_au_sol(self):
        """Un hiver froid garde toute sa neige : 30 cm par mois font 30 mm d'eau, soit 12 cm au sol de plus par mois."""
        froid = {m: (30, -20) for m in (10, 11, 12, 1, 2, 3)}
        self.assertAlmostEqual(12 * 4.5, faune._neige(froid), delta=.1)
        self.assertLess(faune._neige({m: (30, 2) for m in froid}), 5)
        self.assertLess(faune._neige({m: (30, -3) for m in froid}), faune._neige(froid))

    def test_interpolation(self):
        """Une tendance selon l'altitude est retrouvée entre les stations."""
        points = np.random.default_rng(3).uniform(0, (3e5, 3e5, 900), (60, 3))
        valeurs = 20 + points[:, 2] * .03
        cibles = np.array([[1e5, 1e5, 100.0], [1e5, 1e5, 800.0]])
        self.assertTrue(np.allclose([23, 44], faune._interpoler(points, valeurs, cibles, 12, 2e5, 1), atol=.5))

    def test_seuils(self):
        """Le seuil évite la note d'une forêt très répandue, sans sortir des parts permises."""
        comptes = np.zeros(256, int)
        comptes[101:201] = 1_000
        self.assertEqual((151, 186), faune._seuils(comptes))
        comptes[151], comptes[186] = 5_000, 4_000
        for seuil, repandue, (voulue, ecart) in zip(faune._seuils(comptes), (151, 186), faune.PARTS):
            self.assertGreater(max(seuil - repandue, repandue + 1 - seuil), 3)
            self.assertAlmostEqual(voulue, comptes[seuil:].sum() / comptes.sum(), delta=ecart + .02)
        comptes[1] = 10_000_000
        self.assertEqual(faune.MINIMUMS, faune._seuils(comptes))

    def test_rive_d_un_lac(self):
        """Une forêt au bord d'un lac vaut la même forêt au milieu des terres."""
        foret = damier(FEUILLUS, JEUNE, 300, 4)
        rive = foret.copy()
        rive[:, 150:] = EAU
        for nom in ("orignal", "cerf", "ours", "loup"):
            loin, pres = (float(modeles.noter(milieu(n))[nom][100:200, 141:149].mean()) for n in (foret, rive))
            self.assertAlmostEqual(1, pres / loin, delta=.15, msg=nom)

    def test_captures(self):
        for nom in ("renard", "raton", "coyote", "loup"):
            numeros = damier(CHAMP, FEUILLUS) if nom in ("renard", "raton") else damier(JEUNE, FEUILLUS)
            peu, beaucoup = (self.note(nom, numeros, presence={nom: v}) for v in (0, 1))
            self.assertLess(peu, beaucoup, nom)

    def test_captures_pesent_peu(self):
        """Deux endroits pareils, l'un où les trappeurs prennent beaucoup de bêtes et l'autre aucune : au plus 25 % d'écart."""
        for nom in ("renard", "raton", "coyote", "loup"):
            numeros = damier(CHAMP, FEUILLUS) if nom in ("renard", "raton") else damier(JEUNE, FEUILLUS)
            peu, beaucoup = (self.note(nom, numeros, presence={nom: v}) for v in (0, 1))
            self.assertGreater(peu, .74 * beaucoup, nom)

    def zones(self, nombres, toutes, aire=True):
        """Trois zones côte à côte, de 160 pixels de large."""
        pixels = np.repeat([[1] * 160 + [2] * 160 + [3] * 160], 200, 0)
        nombres, toutes = ({n: 0 for n in range(200)} | dict(enumerate(n, 1)) for n in (nombres, toutes))
        return faune._indice(nombres, toutes, pixels, np.ones(pixels.shape, bool) if aire is True else aire(pixels), np.sqrt)

    def test_indice_selon_les_zones(self):
        """Quatre fois plus de bêtes prises d'une zone à l'autre. Loin des limites, l'indice suit la racine."""
        indice = self.zones((25_000, 100_000, 100_000), (200_000,) * 3)
        self.assertAlmostEqual(2, float(indice[100, 400] / indice[100, 5]), delta=.1)
        self.assertLess(float(np.abs(np.diff(indice[100])).max()), .02)  # sans marche à la limite

    def test_zone_sans_trappeurs(self):
        """Une zone où rien n'est pris, comme La Vérendrye, prend l'indice de ses voisines et non zéro."""
        indice = self.zones((100_000, 0, 100_000), (200_000, 100, 200_000))
        self.assertGreater(float(indice.min()), .45)
        self.assertGreater(float(indice[100, 165]), .9)

    def test_hors_de_l_aire(self):
        """Aucune prise au-delà de l'aire de l'animal : la note de ce côté-ci ne baisse pas."""
        indice = self.zones((100_000, 100_000, 0), (200_000,) * 3, lambda pixels: pixels < 3)
        self.assertGreater(float(indice[100, 315]), .95)

    def test_trame_de_1_km_sans_marche(self):
        trame = np.array([[0.0, 1.0, 0.0], [0.0, 1.0, 0.0]])
        etalee = faune._etaler(trame, 0, 64, 0, 96)
        self.assertEqual((64, 96), etalee.shape)
        self.assertLess(float(np.abs(np.diff(etalee, axis=1)).max()), .04)
        self.assertAlmostEqual(1, float(etalee[10, 47]), delta=.05)
        self.assertTrue(np.array_equal(etalee[20:40, 30:70], faune._etaler(trame, 20, 40, 30, 70)))  # deux carrés voisins sont d'accord

    def test_cerf_toute_l_annee(self):
        """Une campagne de champs et de feuillus nourrit le cerf hors de l'hiver, même sans abri de résineux; un champ sans bois, non."""
        self.assertGreater(self.note("cerf", damier(CHAMP, FEUILLUS)), .4)
        self.assertLess(self.note("cerf", np.full((300, 300), CHAMP)), .05)

    def test_lapin_en_banlieue(self):
        """La classe « bâti » avec des maisons vaut mieux que la même sans maisons."""
        self.assertGreater(self.note("lapin", damier(BATI, FEUILLUS), maisons=.09), self.note("lapin", damier(BATI, FEUILLUS)))

    def cultures(self, nom, numeros, **reste):
        """Note du même milieu selon ce qui pousse dans ses champs."""
        return [self.note(nom, numeros, cultures=np.full(numeros.shape, c, "u1"), **reste) for c in (PRAIRIE, BLE, SOYA)]

    def test_groupes_de_cultures(self):
        groupes = modeles.CULTURES[[0, 34, 50, 110, 122, 136, 146, 147, 158, 177, 182, 188, 195, 220]]
        self.assertEqual([0, 0, 0, 1, 1, 2, 2, 3, 3, 3, 4, 4, 3, 0], groupes.tolist())
        # Une culture vue par l'inventaire dans une forêt ou un quartier ne compte pas.
        m = milieu(damier(CHAMP, FEUILLUS), cultures=np.full((300, 300), POMMIERS, "u1"))
        self.assertEqual({modeles.VERGER}, set(m.culture[m.terrain == modeles.CHAMP].tolist()))
        self.assertEqual({modeles.INCONNU}, set(m.culture[m.foret].tolist()))

    def test_marmotte_selon_les_champs(self):
        """L'ordre mesuré en Ontario : foin, blé, puis semis. Un champ de foin sans bois sur la carte reste un habitat."""
        for numeros in (np.full((300, 300), CHAMP), damier(CHAMP, FEUILLUS)):
            foin, ble, soya = self.cultures("marmotte", numeros)
            self.assertGreater(foin, ble)
            self.assertGreater(ble, 1.3 * soya)
        self.assertGreater(self.cultures("marmotte", np.full((300, 300), CHAMP), pente=5)[0], .35)

    def test_marmotte_ligne_electrique_et_banlieue(self):
        """Une ligne électrique en forêt n'est pas un champ. Une banlieue est un bon habitat, jamais excellent à elle seule."""
        foret = np.full((300, 300), FEUILLUS)
        foret[:, 148:152] = LIGNE
        self.assertLess(self.note("marmotte", foret), .1)
        for pente in (0, 10):
            banlieue = self.note("marmotte", np.full((300, 300), BATI), maisons=.4, pente=pente)
            self.assertTrue(.25 < banlieue < .455, banlieue)

    def test_lapin_selon_les_champs(self):
        foin, _, soya = self.cultures("lapin", damier(CHAMP, FEUILLUS))
        self.assertGreater(foin, 1.2 * soya)
        self.assertLess(max(self.cultures("lapin", np.full((300, 300), CHAMP))), .05)  # aucun couvert

    def test_lapin_pres_des_fermes(self):
        """Des fermes le long d'un rang donnent un couvert d'hiver au milieu des champs."""
        champs, fermes = np.full((300, 300), CHAMP), np.zeros((300, 300))
        fermes[150, ::4] = 1
        numeros = milieu(champs)
        seul, rang = (float(modeles.lapin(modeles.Milieu(numeros._p, champs, fermes * 0, fermes * 0, f.astype("f4")))[146:154, 100:200].mean())
                      for f in (fermes * 0, fermes))
        self.assertGreater(rang, seul + .15)

    def test_petits_ruisseaux(self):
        """Orignal et ours : une petite prime, 10 % au plus, et rien pour un ruisseau à sec une partie de l'année."""
        numeros = damier(FEUILLUS, RESINEUX)
        ruisseaux = np.zeros(numeros.shape, "u1")
        ruisseaux[::20] = 1
        for nom in ("orignal", "ours"):
            sans, sec, permanent, partout = (self.note(nom, numeros, ruisseaux=r) for r in (ruisseaux * 0, ruisseaux, ruisseaux * 2, ruisseaux * 0 + 2))
            self.assertEqual(sans, sec, nom)
            self.assertGreater(permanent, sans, nom)
            self.assertLess(permanent, sans + .1, nom)
            if nom == "orignal":
                self.assertLess(partout, 1.101 * sans)

    def test_deux_bassins_de_meme_etendue(self):
        with tempfile.TemporaryDirectory() as dossier:
            trames = [Path(dossier) / f"{nom}.tif" for nom in "ab"]
            for decalage in (0, 30):
                for i, trame in enumerate(trames):
                    with faune.gdal.GetDriverByName("GTiff").Create(str(trame), 4, 4) as sortie:
                        sortie.SetGeoTransform((i * decalage, 30, 0, 0, 0, -30))
                if decalage:
                    faune._verifier_bassins(trames)
                else:
                    self.assertRaises(ValueError, faune._verifier_bassins, trames)

    def test_cours_d_eau(self):
        numeros = damier(JEUNE, RESINEUX)
        ruisseaux = np.zeros(numeros.shape, "u1")
        ruisseaux[::12] = 2  # une ligne aux 360 m, soit 2,8 km au km²
        self.assertAlmostEqual(2.8, centre(modeles.densite_ruisseaux(milieu(numeros, ruisseaux=ruisseaux), 500)), delta=.4)
        self.assertGreater(self.note("loup", numeros, ruisseaux=ruisseaux), 1.2 * self.note("loup", numeros))
        campagne = damier(CHAMP, FEUILLUS)
        self.assertGreater(self.note("raton", campagne, ruisseaux=ruisseaux), self.note("raton", campagne))
        # Pour le cerf, seul un cours d'eau d'importance compte.
        self.assertEqual(self.note("cerf", numeros), self.note("cerf", numeros, ruisseaux=ruisseaux))
        self.assertGreater(self.note("cerf", numeros, ruisseaux=ruisseaux * 2), self.note("cerf", numeros))

    def test_la_marge_suffit(self):
        """Un carré calculé seul, avec sa marge, a les mêmes notes que dans une plus grande trame."""
        marge, cote = faune.MARGE, 760
        hasard = np.random.default_rng(2)
        numeros = np.kron(hasard.integers(1, 7, (76, 76)), np.ones((10, 10), int))
        # À l'ouest, rien que de l'érablière et des champs, avec un ravage : le cerf, puis le loup, le sentent de loin.
        numeros[:, :cote // 2 - 20 - 180] = damier(CHAMP, FEUILLUS, cote)[:, :cote // 2 - 20 - 180]
        ravage = np.zeros((cote, cote), bool)
        ravage[:, :cote // 2 - 20 - 180] = True
        centre_ = slice(cote // 2 - 20, cote // 2 + 20)
        large = slice(centre_.start - marge, centre_.stop + marge)
        entier = modeles.noter(milieu(numeros, pente=4, maisons=.001, ravage=ravage))
        seul = modeles.noter(milieu(numeros[large, large], pente=4, maisons=.001, ravage=ravage[large, large]))
        for nom in entier:
            ecart = np.abs(entier[nom][centre_, centre_] - seul[nom][marge:-marge, marge:-marge]).max()
            self.assertLess(ecart, 1e-4, nom)


if __name__ == "__main__":
    unittest.main()
