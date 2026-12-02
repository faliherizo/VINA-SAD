"""Contrôle des maquettes SVG de la refonte : SVG valide, titre et description présents, aucun texte hors du cadre,
aucun texte qui en recouvre un autre (boîtes estimées : largeur ≈ 0,56 × taille × nombre de caractères, 0,62 en gras).

Usage : python3 -I outils/verifier-svg.py svg/*.svg — code de sortie 1 au premier défaut.
L'estimation est volontairement prudente (surestime la largeur) : un texte signalé doit être raccourci ou déplacé.
"""
import sys
import xml.etree.ElementTree as ET

NS = '{http://www.w3.org/2000/svg}'


def boites(racine):
    for texte in racine.iter(NS + 'text'):
        contenu = ''.join(texte.itertext()).strip()
        if not contenu:
            continue
        taille = float(texte.get('font-size') or 14)
        parent_gras = texte.get('font-weight') in ('650', '700', 'bold')
        facteur = 0.62 if parent_gras else 0.56
        x, y = float(texte.get('x', 0)), float(texte.get('y', 0))
        ancre = texte.get('text-anchor', 'start')
        largeur = facteur * taille * len(contenu)
        if ancre == 'middle':
            x -= largeur / 2
        elif ancre == 'end':
            x -= largeur
        yield contenu, (x, y - taille * 0.8, x + largeur, y + taille * 0.2)


def chevauche(a, b):
    return a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]


def verifier(chemin):
    defauts = []
    racine = ET.parse(chemin).getroot()
    if racine.find(NS + 'title') is None or racine.find(NS + 'desc') is None:
        defauts.append('titre ou description absents')
    largeur, hauteur = float(racine.get('width')), float(racine.get('height'))
    liste = list(boites(racine))
    for contenu, b in liste:
        if b[0] < 0 or b[2] > largeur or b[1] < 0 or b[3] > hauteur:
            defauts.append(f'hors du cadre : « {contenu[:50]} »')
    for i, (ca, ba) in enumerate(liste):
        for cb, bb in liste[i + 1:]:
            if chevauche(ba, bb):
                defauts.append(f'recouvrement : « {ca[:40]} » et « {cb[:40]} »')
    return defauts


if __name__ == '__main__':
    total = 0
    for chemin in sys.argv[1:]:
        for defaut in verifier(chemin):
            print(f'{chemin} : {defaut}')
            total += 1
    print(f'{len(sys.argv) - 1} fichier(s), {total} défaut(s).')
    sys.exit(1 if total else 0)
