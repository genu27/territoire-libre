#!/opt/homebrew/bin/python3 -I
"""Sert donnees/paquets/ sur ce Mac, pour essayer les téléchargements sans rien publier.

    outils/servir-paquets.py             http://localhost:8765/manifest.json
    outils/servir-paquets.py --debit 2   limite chaque téléchargement à 2 Mo/s, pour essayer une interruption

Depuis l'émulateur ou un téléphone branché, lancer d'abord : adb reverse tcp:8765 tcp:8765
"""
import argparse
import http.server
import re
import time
from pathlib import Path

PAQUETS = Path(__file__).resolve().parents[1] / "donnees/paquets"
PORT = 8765
BLOC = 1 << 16


class Serveur(http.server.SimpleHTTPRequestHandler):
    """Ajoute la reprise d'un téléchargement (Range), absente du serveur de Python mais offerte par GitHub."""
    protocol_version = "HTTP/1.1"
    debit = 0

    def send_head(self):
        self.reste = None
        plage = re.fullmatch(r"bytes=(\d+)-(\d*)", self.headers.get("Range", ""))
        chemin = Path(self.translate_path(self.path))
        if not plage or not chemin.is_file():
            return super().send_head()
        taille = chemin.stat().st_size
        debut, fin = int(plage[1]), min(int(plage[2] or taille - 1), taille - 1)
        if debut > fin:
            self.send_response(416)
            self.send_header("Content-Range", f"bytes */{taille}")
            self.send_header("Content-Length", "0")
            self.end_headers()
            return None
        fichier = open(chemin, "rb")
        fichier.seek(debut)
        self.reste = fin - debut + 1
        self.send_response(206)
        self.send_header("Content-Type", self.guess_type(str(chemin)))
        self.send_header("Content-Range", f"bytes {debut}-{fin}/{taille}")
        self.send_header("Content-Length", str(self.reste))
        self.end_headers()
        return fichier

    def end_headers(self):
        self.send_header("Accept-Ranges", "bytes")
        super().end_headers()

    def copyfile(self, source, outputfile):
        try:
            while bloc := source.read(BLOC if self.reste is None else min(BLOC, self.reste)):
                outputfile.write(bloc)
                if self.reste is not None:
                    self.reste -= len(bloc)
                if self.debit:
                    time.sleep(len(bloc) / self.debit)
        except (BrokenPipeError, ConnectionResetError):
            self.close_connection = True


def main():
    analyse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    analyse.add_argument("--debit", type=float, default=0, help="limite en Mo/s")
    Serveur.debit = analyse.parse_args().debit * 1e6
    # Accessible de ce Mac seulement : adb reverse relie le téléphone.
    with http.server.ThreadingHTTPServer(("127.0.0.1", PORT), lambda *a: Serveur(*a, directory=PAQUETS)) as serveur:
        print(f"http://localhost:{PORT}/manifest.json (Ctrl+C pour arrêter)", flush=True)
        try:
            serveur.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == "__main__":
    main()
