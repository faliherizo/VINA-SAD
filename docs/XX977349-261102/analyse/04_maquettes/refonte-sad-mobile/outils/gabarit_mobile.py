"""Gabarit commun des schémas mobiles (390 × 844) : en-tête, témoin des envois, cartes, barre d'onglets.

Reprend les primitives de la refonte web (`../../refonte-sad/outils/schema.py`) : mêmes jetons, cibles de 44 px au
moins (48 pour l'intervenante, 56 pour l'usager, cf. 00_refonte_sad_mobile.md § 4), contrôle des débordements.
"""
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2] / 'refonte-sad' / 'outils'))

from schema import (ACCENT, ACCENT_DOUX, ACCENT_FORT, ATTENUE, BORDURE, BORDURE_FORTE, CHAMP, ETATS,  # noqa: E402,F401
                    SURFACE, TEXTE, Schema, largeur)

L, H = 390, 844
MARGE = 16
ONGLETS_INTERVENANTE = ['Journée', 'Tournée', 'Tâches', 'Messages', 'Compte']
ONGLETS_USAGER = ['Accueil', 'Mesures', 'Messages', 'Santé', 'Documents', 'Compte']
HAUT_BARRE = 772


def telephone(titre, description):
    return Schema(L, H, titre, description)


def entete(s, titre, sous_titre=None, temoin=None, retour=None):
    """Titre de l'écran (h1), sous-titre facultatif, témoin des envois en haut à droite, retour nommé."""
    s.commentaire('En-tête de l\'écran')
    s.rect(0, 0, L, 104 if (sous_titre or retour) else 80, SURFACE, BORDURE)
    haut = 0
    if retour:
        s.rect(MARGE - 4, 4, round(largeur(retour, 14, True) + 32), 44, 'none', cadre=f'retour {retour}')
        s.texte(MARGE, 32, f'‹ {retour}', 14, True, ACCENT)
        haut = 24
    s.texte(MARGE, 52 + haut, titre, 24, True)
    if sous_titre:
        s.texte(MARGE, 80 + haut if not retour else 92, sous_titre, 13, False, ATTENUE)
    if temoin:
        texte, etat = temoin
        w = round(largeur(texte, 12, True) + 24)
        fond, encre = ETATS[etat]
        s.rect(L - MARGE - w, 10, w, 44, fond, encre, 22, cadre=f'témoin {texte}')
        s.texte(L - MARGE - w + 12, 37, texte, 12, True, encre)


def carte(s, y, h, titre=None, etat=None):
    """Carte pleine largeur; un liseré d'état à gauche quand il y a lieu (jamais seul : un mot l'accompagne)."""
    s.rect(MARGE, y, L - 2 * MARGE, h, SURFACE, BORDURE, 12, cadre=f'carte {titre or ""}')
    if etat:
        s.rect(MARGE, y, 6, h, ETATS[etat][1], rx=3)
    if titre:
        s.texte(MARGE + 16, y + 28, titre, 16, True)


def bouton_large(s, y, libelle, principal=True, x=MARGE, w=L - 2 * MARGE, h=48):
    if principal:
        s.rect(x, y, w, h, ACCENT, rx=10, cadre=f'bouton {libelle}')
        s.texte(x + w / 2, y + h / 2 + 6, libelle, 16, True, '#ffffff', ancre='middle')
    else:
        s.rect(x, y, w, h, SURFACE, ACCENT, 10, cadre=f'bouton {libelle}')
        s.texte(x + w / 2, y + h / 2 + 6, libelle, 16, True, ACCENT, ancre='middle')


def barre_onglets(s, onglets, actif, pastilles=None):
    """Barre d'onglets en bas : chaque onglet est une cible pleine hauteur (72 px), libellé écrit."""
    s.commentaire('Barre d\'onglets')
    pastilles = pastilles or {}
    s.rect(0, HAUT_BARRE, L, H - HAUT_BARRE, SURFACE, BORDURE)
    w = L / len(onglets)
    taille = 12 if len(onglets) <= 5 else 11
    for i, nom in enumerate(onglets):
        x = round(i * w)
        s.rect(x, HAUT_BARRE, round(w), H - HAUT_BARRE, 'none', cadre=f'onglet {nom}')
        if nom == actif:
            s.rect(x + 8, HAUT_BARRE, round(w) - 16, 4, ACCENT)
        s.rect(round(x + w / 2 - 12), HAUT_BARRE + 14, 24, 24, ACCENT_DOUX if nom == actif else CHAMP, rx=12)
        # Six onglets de 65 px ne laissent pas la place au gras : l'onglet actif reste désigné par le trait
        # supérieur et l'icône teintée, jamais par la seule couleur du libellé.
        s.texte(x + w / 2, HAUT_BARRE + 58, nom, taille, nom == actif and len(onglets) <= 5,
                ACCENT_FORT if nom == actif else TEXTE, ancre='middle')
        if nom in pastilles:
            s.rect(round(x + w / 2 + 6), HAUT_BARRE + 8, 20, 18, '#a8420b', rx=9)
            s.texte(round(x + w / 2 + 16), HAUT_BARRE + 21, str(pastilles[nom]), 11, True, '#ffffff', ancre='middle')


def ligne_info(s, y, etiquette, valeur, x=MARGE + 16, taille=14):
    s.texte(x, y, etiquette, 12, True, ATTENUE)
    s.texte(x, y + 20, valeur, taille)


def case(s, x, y, libelle, cochee=False):
    """Case à cocher du gabarit web, cellule élargie de 8 px : la cellule d'origine a juste la largeur du texte."""
    s.case(x, y, libelle, cochee)
    x0, y0, x2, y2, nom = s.cadres[-1]
    s.cadres[-1] = (x0, y0, x2 + 8, y2, nom)


def note(s, numero, y):
    """Pastille d'annotation dans le coin droit de la carte ou du contrôle qu'elle désigne."""
    s.annotation(numero, 352, y)
