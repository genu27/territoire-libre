"""Avancement d'un long calcul, écrit dans un petit fichier JSON qu'une page de suivi peut lire."""
import contextlib
import json
import os
import threading
import time


class Avancement:
    """Étapes {nom: {etat, part, debut, fin}}. Une étape interrompue garde son état « erreur ».

    Une étape faite par morceaux garde leurs cadres, en mètres, et l'état de chacun : 0 à faire, 1 en cours, 2 fait."""

    def __init__(self, fichier):
        self.fichier = fichier
        self.etapes = json.loads(fichier.read_text("utf-8")) if fichier.exists() else {}
        self._ecrit = 0
        self._verrou = threading.Lock()

    def _ecrire(self):
        with self._verrou:
            self._remplacer()

    def _remplacer(self):
        partiel = self.fichier.with_suffix(".partiel")
        partiel.write_text(json.dumps(self.etapes, ensure_ascii=False), "utf-8")
        partiel.replace(self.fichier)
        self._ecrit = time.time()

    @contextlib.contextmanager
    def etape(self, nom):
        """Donne une fonction à appeler avec la part faite, de 0 à 1."""
        etape = self.etapes[nom] = {"etat": "encours", "part": 0, "debut": time.time()}
        self._ecrire()

        def avancer(part):
            etape["part"] = round(min(1, part), 4)
            if time.time() - self._ecrit > 1:
                self._ecrire()
        try:
            yield avancer
            etape.update(etat="fait", part=1)
        except BaseException:
            etape["etat"] = "erreur"
            raise
        finally:
            etape["fin"] = time.time()
            self._ecrire()

    @contextlib.contextmanager
    def morceaux(self, nom, cadres):
        """Donne un gestionnaire de contexte à ouvrir pendant le calcul du morceau de ce numéro."""
        with self.etape(nom) as avancer:
            etape = self.etapes[nom]
            etape["cadres"], etape["etats"] = [[round(v) for v in cadre] for cadre in cadres], [0] * len(cadres)
            self._ecrire()

            @contextlib.contextmanager
            def morceau(numero):
                etape["etats"][numero] = 1
                yield
                etape["etats"][numero] = 2
                avancer(etape["etats"].count(2) / len(cadres))
            yield morceau


class Ouvrier:
    """Ce que fait un processus en ce moment, dans un fichier à son numéro : la page de suivi montre chacun d'eux.

    [tache] est ce qu'il traite, et chaque appel donne la partie commencée. Un suivi impossible à écrire n'arrête jamais le calcul."""

    def __init__(self, dossier, genre, tache):
        self.fichier = dossier / "ouvriers" / f"{os.getpid()}.json"
        self.etat = {"genre": genre, "tache": tache, "debut": time.time(), "parties": []}

    def __call__(self, partie):
        maintenant = time.time()
        if self.etat["parties"]:
            self.etat["parties"][-1][2] = maintenant
        self.etat["parties"].append([partie, maintenant, None])
        self._ecrire()

    def __enter__(self):
        return self

    def __exit__(self, *_):
        if self.etat["parties"]:
            self.etat["parties"][-1][2] = time.time()
        self.etat["fin"] = time.time()
        self._ecrire()

    def _ecrire(self):
        with contextlib.suppress(OSError):
            self.fichier.parent.mkdir(parents=True, exist_ok=True)
            partiel = self.fichier.with_suffix(".partiel")
            partiel.write_text(json.dumps(self.etat, ensure_ascii=False), "utf-8")
            partiel.replace(self.fichier)
