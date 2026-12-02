"""Produit les schémas SVG des écrans E01 à E08 dans ../svg/ et signale tout texte qui déborde de son cadre.

Usage (depuis refonte-sad/) : python3 -I outils/generer-e01-e08.py — puis outils/verifier-svg.py sur les fichiers.
Le schéma de référence E05-espace-usager.svg est dessiné à la main et n'est pas régénéré.
"""
import pathlib
import sys

ICI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(ICI))

import ecrans_e01_e04  # noqa: E402
import ecrans_e05_e08  # noqa: E402

if __name__ == '__main__':
    defauts = 0
    for module in (ecrans_e01_e04, ecrans_e05_e08):
        for nom, fabrique in module.ECRANS.items():
            for defaut in fabrique().ecrire(ICI.parent / 'svg' / nom):
                print(f'{nom} : {defaut}')
                defauts += 1
    print(f'{defauts} débordement(s).')
    sys.exit(1 if defauts else 0)
