"""Lecture et écriture de tuiles vectorielles (Mapbox Vector Tile 2), sans dépendance."""
import math
import struct

POINT, LIGNE, POLYGONE = 1, 2, 3


def _varint(donnees, i):
    valeur = decalage = 0
    while True:
        octet = donnees[i]
        i += 1
        valeur |= (octet & 0x7F) << decalage
        if octet < 0x80:
            return valeur, i
        decalage += 7


def _champs(donnees):
    """Champs d'un message protobuf : (numéro, valeur)."""
    i, fin = 0, len(donnees)
    while i < fin:
        cle, i = _varint(donnees, i)
        genre = cle & 7
        if genre == 0:
            valeur, i = _varint(donnees, i)
        elif genre in (1, 2, 5):
            longueur, i = _varint(donnees, i) if genre == 2 else ((8 if genre == 1 else 4), i)
            valeur = donnees[i:i + longueur]
            i += longueur
        else:
            raise ValueError("Tuile invalide")
        yield cle >> 3, valeur


def _entiers(donnees):
    resultat, valeur, decalage = [], 0, 0
    for octet in donnees:
        if octet < 0x80:
            resultat.append(valeur | octet << decalage)
            valeur = decalage = 0
        else:
            valeur |= (octet & 0x7F) << decalage
            decalage += 7
    return resultat


def _signe(n):
    return (n >> 1) ^ -(n & 1)


def _valeur(donnees):
    for champ, v in _champs(donnees):
        if champ == 1:
            return v.decode("utf-8")
        if champ == 2:
            return struct.unpack("<f", v)[0]
        if champ == 3:
            return struct.unpack("<d", v)[0]
        if champ == 4:
            return v - (1 << 64) if v >> 63 else v
        if champ == 5:
            return v
        if champ == 6:
            return _signe(v)
        if champ == 7:
            return bool(v)
    return None


def _parties(entiers):
    """Suites de points d'une géométrie, en coordonnées absolues. Un anneau n'est pas refermé."""
    parties, partie, x, y, i = [], [], 0, 0, 0
    while i < len(entiers):
        commande, nombre = entiers[i] & 7, entiers[i] >> 3
        i += 1
        if commande == 7:
            continue
        for _ in range(nombre):
            x += _signe(entiers[i])
            y += _signe(entiers[i + 1])
            i += 2
            if commande == 1:
                partie = []
                parties.append(partie)
            partie.append((x, y))
    return parties


def lire(donnees):
    """{couche: (étendue, [(type, attributs, parties)])}"""
    couches = {}
    for champ, message in _champs(donnees):
        if champ != 3:
            continue
        nom, etendue, cles, valeurs, brutes = "", 4096, [], [], []
        for c, v in _champs(message):
            if c == 1:
                nom = v.decode("utf-8")
            elif c == 2:
                brutes.append(v)
            elif c == 3:
                cles.append(v.decode("utf-8"))
            elif c == 4:
                valeurs.append(_valeur(v))
            elif c == 5:
                etendue = v
        objets = []
        for brute in brutes:
            genre, etiquettes, geometrie = 0, [], []
            for c, v in _champs(brute):
                if c == 2:
                    etiquettes = _entiers(v)
                elif c == 3:
                    genre = v
                elif c == 4:
                    geometrie = _entiers(v)
            attributs = {cles[k]: valeurs[v] for k, v in zip(etiquettes[::2], etiquettes[1::2])}
            objets.append((genre, attributs, _parties(geometrie)))
        couches[nom] = (etendue, objets)
    return couches


def _ecrire_varint(sortie, n):
    while n > 0x7F:
        sortie.append(n & 0x7F | 0x80)
        n >>= 7
    sortie.append(n)


def _bloc(numero, contenu):
    sortie = bytearray()
    _ecrire_varint(sortie, numero << 3 | 2)
    _ecrire_varint(sortie, len(contenu))
    return bytes(sortie) + bytes(contenu)


def _entier(numero, n):
    sortie = bytearray()
    _ecrire_varint(sortie, numero << 3)
    _ecrire_varint(sortie, n)
    return bytes(sortie)


def _ecrire_valeur(v):
    if isinstance(v, bool):
        return _entier(7, int(v))
    if isinstance(v, int):
        return _entier(5, v) if v >= 0 else _entier(6, (-v << 1) - 1)
    if isinstance(v, float):
        return b"\x19" + struct.pack("<d", v)
    return _bloc(1, v.encode("utf-8"))


def _ecrire_geometrie(genre, parties):
    sortie, x, y = bytearray(), 0, 0

    def tracer(commande, points):
        nonlocal x, y
        _ecrire_varint(sortie, len(points) << 3 | commande)
        for px, py in points:
            dx, dy = px - x, py - y
            _ecrire_varint(sortie, dx << 1 if dx >= 0 else (-dx << 1) - 1)
            _ecrire_varint(sortie, dy << 1 if dy >= 0 else (-dy << 1) - 1)
            x, y = px, py

    if genre == POINT:
        tracer(1, [p for partie in parties for p in partie])
    else:
        for partie in parties:
            tracer(1, partie[:1])
            tracer(2, partie[1:])
            if genre == POLYGONE:
                sortie.append(1 << 3 | 7)
    return sortie


def ecrire(couches):
    """Inverse de [lire]. Les couches vides sont omises."""
    tuile = b""
    for nom, (etendue, objets) in couches.items():
        if not objets:
            continue
        cles, valeurs, corps = {}, {}, [_bloc(1, nom.encode("utf-8"))]
        for genre, attributs, parties in objets:
            etiquettes = bytearray()
            for cle, valeur in attributs.items():
                _ecrire_varint(etiquettes, cles.setdefault(cle, len(cles)))
                # Le type fait partie de la clé, car 1 == True en Python.
                _ecrire_varint(etiquettes, valeurs.setdefault((type(valeur), valeur), len(valeurs)))
            objet = _bloc(2, etiquettes) if etiquettes else b""
            corps.append(_bloc(2, objet + _entier(3, genre) + _bloc(4, _ecrire_geometrie(genre, parties))))
        corps += [_bloc(3, cle.encode("utf-8")) for cle in cles]
        corps += [_bloc(4, _ecrire_valeur(valeur)) for _, valeur in valeurs]
        corps += [_entier(5, etendue), _entier(15, 2)]
        tuile += _bloc(3, b"".join(corps))
    return tuile


def aire(anneau):
    """Double de l'aire signée : positive pour un contour extérieur, négative pour un trou."""
    return sum(x1 * y2 - x2 * y1 for (x1, y1), (x2, y2) in zip(anneau, anneau[1:] + anneau[:1]))


def contient(parties, x, y):
    """Vrai si le point est dans le polygone, trous exclus (règle pair-impair)."""
    dedans = False
    for anneau in parties:
        for (x1, y1), (x2, y2) in zip(anneau, anneau[1:] + anneau[:1]):
            if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
                dedans = not dedans
    return dedans


def monde(longitude, latitude):
    """Projection Web Mercator : place dans le monde entier, de 0 à 1 vers l'est et vers le sud."""
    return (longitude + 180) / 360, (1 - math.asinh(math.tan(math.radians(latitude))) / math.pi) / 2


def degres(x, y):
    """Inverse de [monde] : (longitude, latitude)."""
    return x * 360 - 180, math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * y))))
