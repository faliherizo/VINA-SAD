"""Primitives de dessin des schémas de la refonte (fil de fer annoté, jetons du thème clair).

Chaque écran construit un `Schema`, l'enrichit, puis l'écrit. Les primitives imposent les règles du cadre
(00_refonte_sad.md, § 4 à 6) au lieu de compter sur la relecture : tout contrôle interactif (bouton, champ,
onglet, entrée de menu, lien autonome) fait au moins 44 px de haut, et chaque texte vérifie qu'il tient dans le
cadre qui le contient (le contrôle `verifier-svg.py` ne voit que les textes entre eux et le bord du schéma).
"""
from xml.sax.saxutils import escape

FOND = '#f5f7f9'
SURFACE = '#ffffff'
TEXTE = '#16242e'
ATTENUE = '#4d626f'
ACCENT = '#0d6270'
ACCENT_FORT = '#094c57'
ACCENT_DOUX = '#dceef1'
BORDURE = '#d4dee5'
BORDURE_FORTE = '#7b8c99'
CHAMP = '#eef2f5'
ETATS = {
    'succes': ('#dff1ea', '#14634a'),
    'vigilance': ('#fdf1dc', '#8a5a00'),
    'urgente': ('#fceadf', '#a8420b'),
    'critique': ('#fbe3e6', '#a3162a'),
    'information': ('#eef2f5', '#4d626f'),
    'accent': ('#dceef1', '#094c57'),
}
CIBLE_MIN = 44
RAIL = ['Ma journée', 'Demandes', 'Usagers', 'Agenda et tournées', 'Services rendus', 'Partenaires', 'Indicateurs']
ONGLETS = [('Aperçu', 268), ('Fiche', 356), ('Chronologie', 420), ('Santé', 526), ('Plans', 590),
           ('Formulaires', 650), ('Services', 752), ('Documents', 830), ('Partenaires', 926), ('Historique', 1028)]


def largeur(texte, taille=14, gras=False):
    """Même estimation prudente que verifier-svg.py."""
    return (0.62 if gras else 0.56) * taille * len(texte)


class Schema:
    def __init__(self, largeur_cadre, hauteur, titre, description):
        self.l, self.h = largeur_cadre, hauteur
        self.titre, self.description = titre, description
        self.parties = []
        self.cadres = []   # (x, y, x2, y2, nom) des surfaces qui contiennent du texte
        self.textes = []   # (x, y, x2, contenu)
        self.rect(0, 0, largeur_cadre, hauteur, FOND)

    # --- primitives -------------------------------------------------------------------------------------
    def rect(self, x, y, w, h, fill=SURFACE, stroke=None, rx=0, cadre=None):
        attributs = f'x="{x}" y="{y}" width="{w}" height="{h}"'
        if rx:
            attributs += f' rx="{rx}"'
        attributs += f' fill="{fill}"'
        if stroke:
            attributs += f' stroke="{stroke}"'
        self.parties.append(f'<rect {attributs}/>')
        if cadre:
            self.cadres.append((x, y, x + w, y + h, cadre))

    def ligne(self, x1, y1, x2, y2, stroke=BORDURE):
        self.parties.append(f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{stroke}"/>')

    def texte(self, x, y, contenu, taille=14, gras=False, fill=TEXTE, souligne=False, ancre=None):
        attributs = f'x="{x}" y="{y}" font-size="{taille}"'
        if gras:
            attributs += ' font-weight="650"'
        attributs += f' fill="{fill}"'
        if souligne:
            attributs += ' text-decoration="underline"'
        if ancre:
            attributs += f' text-anchor="{ancre}"'
        self.parties.append(f'<text {attributs}>{escape(contenu)}</text>')
        l = largeur(contenu, taille, gras)
        debut = x - l if ancre == 'end' else x - l / 2 if ancre == 'middle' else x
        self.textes.append((debut, y - taille * 0.4, debut + l, contenu))
        return l

    def commentaire(self, contenu):
        self.parties.append(f'<!-- {escape(contenu)} -->')

    # --- composants -------------------------------------------------------------------------------------
    def carte(self, x, y, w, h, titre=None, taille_titre=17):
        self.rect(x, y, w, h, SURFACE, BORDURE, 12, cadre=f'carte {titre or ""}')
        if titre:
            self.texte(x + 24, y + 32, titre, taille_titre, True)

    def bouton(self, x, y, libelle, principal=False, w=None, taille=14):
        w = w or round(largeur(libelle, taille, True) + 32)
        if principal:
            self.rect(x, y, w, CIBLE_MIN, ACCENT, rx=8, cadre=f'bouton {libelle}')
            self.texte(x + 16, y + 27, libelle, taille, True, '#ffffff')
        else:
            self.rect(x, y, w, CIBLE_MIN, SURFACE, ACCENT, 8, cadre=f'bouton {libelle}')
            self.texte(x + 16, y + 27, libelle, taille, True, ACCENT)
        return w

    def lien(self, x, y, libelle, taille=14):
        """Lien autonome : zone cliquable de 44 px autour du texte (dessinée sans fond)."""
        l = largeur(libelle, taille, True)
        self.rect(x - 4, y - 28, round(l + 8), CIBLE_MIN, 'none', cadre=f'lien {libelle}')
        self.texte(x, y, libelle, taille, True, ACCENT, souligne=True)
        return l

    def pastille(self, x, y, libelle, etat='information', w=None):
        """Étiquette d'état non interactive (24 px) : toujours un mot, jamais la couleur seule."""
        fond, encre = ETATS[etat]
        w = w or round(largeur(libelle, 12, True) + 24)
        self.rect(x, y, w, 24, fond, rx=12, cadre=f'pastille {libelle}')
        self.texte(x + 12, y + 17, libelle, 12, True, encre)
        return w

    def encadre(self, x, y, w, libelle, etat, h=28):
        fond, encre = ETATS[etat]
        self.rect(x, y, w, h, fond, encre, 6, cadre=f'encadré {libelle}')
        self.texte(x + 12, y + 19, libelle, 13, True, encre)

    def champ(self, x, y, w, etiquette, valeur='', liste=False, indice=False):
        """Étiquette au-dessus (13 px), boîte de 44 px; la valeur ou l'indice à l'intérieur."""
        self.texte(x, y, etiquette, 13, True)
        self.rect(x, y + 8, w, CIBLE_MIN, SURFACE, BORDURE_FORTE, 8, cadre=f'champ {etiquette}')
        if valeur:
            self.texte(x + 12, y + 36, valeur, 14, False, ATTENUE if indice else TEXTE)
        if liste:
            self.texte(x + w - 24, y + 36, '▾', 14, False, ATTENUE)

    def case(self, x, y, libelle, cochee=False):
        """Case à cocher : zone de 44 px, carré de 20 px."""
        l = largeur(libelle, 14)
        self.rect(x, y, round(32 + l), CIBLE_MIN, 'none', cadre=f'case {libelle}')
        self.rect(x, y + 12, 20, 20, ACCENT if cochee else SURFACE, BORDURE_FORTE, 4)
        if cochee:
            self.texte(x + 4, y + 28, '✓', 14, True, '#ffffff')
        self.texte(x + 30, y + 28, libelle, 14)

    def filtre(self, x, y, libelle, actif=False, taille=13):
        """Bouton bascule (aria-pressed) de 44 px."""
        w = round(largeur(libelle, taille, actif) + 28)
        if actif:
            self.rect(x, y, w, CIBLE_MIN, ACCENT_DOUX, ACCENT, 22, cadre=f'filtre {libelle}')
            self.texte(x + 14, y + 27, libelle, taille, True, ACCENT_FORT)
        else:
            self.rect(x, y, w, CIBLE_MIN, SURFACE, BORDURE_FORTE, 22, cadre=f'filtre {libelle}')
            self.texte(x + 14, y + 27, libelle, taille, False, TEXTE)
        return w

    def annotation(self, numero, cx, cy):
        self.parties.append(f'<circle cx="{cx}" cy="{cy}" r="10" fill="#ffffff" stroke="{ACCENT}"/>')
        decalage = 4 if numero < 10 else 7
        self.texte(cx - decalage, cy + 4, str(numero), 12, True, ACCENT)

    # --- gabarit commun (portable) ---------------------------------------------------------------------
    def barre_superieure(self, utilisateur, annotation=True):
        self.commentaire('① Barre supérieure')
        self.rect(0, 0, 1280, 56, SURFACE, BORDURE)
        self.texte(24, 34, 'VINA TÉLÉSOIN', 17, True, ACCENT)
        self.texte(168, 34, 'CISSS de la Gaspésie', 14, False, ATTENUE)
        self.rect(360, 6, 420, CIBLE_MIN, CHAMP, BORDURE_FORTE, 8, cadre='recherche')
        self.texte(376, 33, 'Rechercher un usager (nom, naissance, NAM)… Ctrl+K', 14, False, ATTENUE)
        self.rect(828, 6, 92, CIBLE_MIN, 'none', cadre='tâches')
        self.texte(840, 34, 'Tâches', 14)
        self.rect(888, 20, 22, 18, '#a8420b', rx=9)
        self.texte(895, 34, '3', 12, False, '#ffffff')
        self.rect(924, 6, 102, CIBLE_MIN, 'none', cadre='messages')
        self.texte(930, 34, 'Messages', 14)
        self.rect(996, 20, 22, 18, ACCENT, rx=9)
        self.texte(1003, 34, '1', 12, False, '#ffffff')
        self.rect(1036, 6, 44, CIBLE_MIN, 'none', cadre='langue')
        self.texte(1046, 34, 'EN', 14)
        self.rect(1090, 6, 166, CIBLE_MIN, SURFACE, BORDURE_FORTE, 8, cadre='compte')
        self.texte(1104, 33, f'{utilisateur} ▾', 14)
        if annotation:
            self.annotation(1, 1268, 28)

    def rail(self, actif, annotation=True, administration=True):
        self.commentaire('② Rail de navigation')
        self.rect(0, 56, 232, 744, SURFACE, BORDURE)
        for i, entree in enumerate(RAIL):
            haut = 76 + 48 * i
            if entree == actif:
                self.rect(12, haut, 208, CIBLE_MIN, ACCENT_DOUX, rx=8, cadre=f'rail {entree}')
                self.rect(12, haut, 4, CIBLE_MIN, ACCENT)
                self.texte(24, haut + 28, entree, 15, True, ACCENT_FORT)
            else:
                self.rect(12, haut, 208, CIBLE_MIN, 'none', cadre=f'rail {entree}')
                self.texte(24, haut + 28, entree, 15)
        if administration:
            self.ligne(24, 420, 208, 420)
            self.rect(12, 428, 208, CIBLE_MIN, 'none', cadre='rail administration')
            self.texte(24, 456, 'Administration', 15, False, ATTENUE)
        if annotation:
            self.annotation(2, 244, 100)

    def fil(self, contenu):
        self.texte(256, 84, contenu, 13, False, ATTENUE)

    def bandeau_usager(self, annotation=3):
        """Bandeau d'identité et de consignes de l'espace usager, identique à E05."""
        self.commentaire('③ Bandeau d\'identité et de consignes (fixe)')
        # Repris tel quel du schéma de référence E05 : son propre contrôle (verifier-svg.py) fait foi.
        nombre_de_cadres = len(self.cadres)
        self.rect(256, 96, 1000, 104, SURFACE, BORDURE, 12, cadre='bandeau')
        self.texte(280, 128, 'Louise Tremblay', 24, True)
        self.texte(280, 152, '82 ans · NAM TREL •••• 1216 · SAPA · Domicile, 12 rue des Érables, Gaspé', 14, False,
                   ATTENUE)
        self.encadre(280, 164, 480, '⚠ Consigne : visite à deux — chien à attacher avant l\'arrivée', 'vigilance')
        self.encadre(772, 164, 220, 'Allergie : pénicilline (grave)', 'critique')
        self.bouton(1000, 112, 'Nouvelle note', True, 120)
        self.bouton(1128, 112, 'Planifier', False, 112)
        del self.cadres[nombre_de_cadres:]
        if annotation:
            self.annotation(annotation, 1268, 148)

    def onglets(self, actif, annotation=4):
        self.commentaire('④ Onglets du dossier')
        nombre_de_cadres = len(self.cadres)
        positions = [x for _, x in ONGLETS[1:]] + [1120]
        for (nom, x), suivant in zip(ONGLETS, positions):
            gauche, droite = x - 12, suivant - 12
            self.rect(gauche, 212, droite - gauche - 4, CIBLE_MIN, 'none', cadre=f'onglet {nom}')
            if nom == actif:
                self.texte(x, 240, nom, 14, True, ACCENT_FORT)
                self.rect(gauche, 252, droite - gauche - 4, 4, ACCENT)
            else:
                self.texte(x, 240, nom, 14)
        del self.cadres[nombre_de_cadres:]
        self.ligne(256, 256, 1256, 256)
        if annotation:
            self.annotation(annotation, 1268, 234)

    # --- gabarit commun (téléphone, 390 px) ------------------------------------------------------------
    def barre_telephone(self):
        self.commentaire('① Barre supérieure réduite : menu et recherche deviennent des boutons')
        self.rect(0, 0, 390, 56, SURFACE, BORDURE)
        self.texte(16, 34, 'VINA TÉLÉSOIN', 17, True, ACCENT)
        self.bouton(196, 6, 'Rechercher', False, 111)
        self.bouton(315, 6, 'Menu', False, 59)

    # --- contrôle et écriture --------------------------------------------------------------------------
    def verifier(self):
        defauts = []
        for x, y, x2, contenu in self.textes:
            contenants = [c for c in self.cadres if c[0] <= x < c[2] and c[1] <= y <= c[3]]
            if not contenants:
                continue
            plus_petit = min(contenants, key=lambda c: (c[2] - c[0]) * (c[3] - c[1]))
            if x2 > plus_petit[2] - 2:
                defauts.append(f'déborde de « {plus_petit[4]} » : « {contenu[:50]} » ({x2:.0f} > {plus_petit[2]})')
        return defauts

    def ecrire(self, chemin):
        tete = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.l}" height="{self.h}" '
                f'viewBox="0 0 {self.l} {self.h}" role="img" aria-labelledby="titre desc" '
                f'font-family="system-ui, -apple-system, \'Segoe UI\', Roboto, sans-serif">')
        corps = [tete, f'  <title id="titre">{escape(self.titre)}</title>',
                 f'  <desc id="desc">{escape(self.description)}</desc>']
        corps += ['  ' + p for p in self.parties]
        corps.append('</svg>')
        with open(chemin, 'w', encoding='utf-8') as fichier:
            fichier.write('\n'.join(corps) + '\n')
        return self.verifier()
