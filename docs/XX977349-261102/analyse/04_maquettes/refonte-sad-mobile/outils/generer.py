"""Produit les schémas SVG M01 à M16 dans ../svg/ et signale tout texte qui déborde de son cadre.

Usage (depuis refonte-sad-mobile/) : python3 -I outils/generer.py — puis
python3 -I ../refonte-sad/outils/verifier-svg.py svg/*.svg (textes hors cadre ou qui se recouvrent).
"""
import pathlib
import sys

ICI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(ICI))

import ecrans_intervenante  # noqa: E402

MODULES = [ecrans_intervenante]
try:
    import ecrans_usager  # noqa: E402
    MODULES.append(ecrans_usager)
except ImportError:
    pass

if __name__ == '__main__':
    defauts = 0
    for module in MODULES:
        for nom, fabrique in module.ECRANS.items():
            for defaut in fabrique().ecrire(ICI.parent / 'svg' / nom):
                print(f'{nom} : {defaut}')
                defauts += 1
    print(f'{defauts} débordement(s).')
    sys.exit(1 if defauts else 0)
