"""Maquettes de l'interface web sur Samsung Galaxy S21 (fenêtre CSS 360 × 800) — ADR-0195.

Produit les SVG de ../svg. Usage : python3 generer.py
Les teintes sont celles des jetons de l'interface (src/styles/jetons.css, thème clair).
"""
from pathlib import Path
from xml.sax.saxutils import escape

L, H = 360, 800
ACCENT, ACCENT_FORT, FOND, SURFACE, BORDURE = '#0e6370', '#0a4b55', '#f4f6f8', '#ffffff', '#d5dde3'
TEXTE, DISCRET, SELECTION = '#14212b', '#4a5a66', '#dcedf1'
SORTIE = Path(__file__).resolve().parent.parent / 'svg'


class Ecran:
    def __init__(self, titre):
        self.titre = titre
        self.elements = []

    def rect(self, x, y, l, h, fond=SURFACE, bord=None, rayon=8, extra=''):
        trait = f' stroke="{bord}" stroke-width="1"' if bord else ''
        self.elements.append(f'<rect x="{x}" y="{y}" width="{l}" height="{h}" rx="{rayon}" fill="{fond}"{trait} {extra}/>')

    def texte(self, x, y, contenu, taille=14, couleur=TEXTE, graisse=400, ancre='start'):
        self.elements.append(f'<text x="{x}" y="{y}" font-size="{taille}" fill="{couleur}" font-weight="{graisse}" '
                             f'text-anchor="{ancre}">{escape(contenu)}</text>')

    def note(self, x, y, contenu):
        """Annotation de maquette (hors interface), en rouge, numérotée."""
        self.elements.append(f'<circle cx="{x}" cy="{y}" r="9" fill="#c62828"/>')
        self.texte(x, y + 4, contenu, 11, '#ffffff', 700, 'middle')

    def barre_d_application(self, taches=3, messages=0):
        self.rect(0, 0, L, 56, SURFACE, None, 0)
        self.elements.append(f'<line x1="0" y1="56" x2="{L}" y2="56" stroke="{BORDURE}"/>')
        self.icone_menu(12, 16)
        self.rect(60, 12, 32, 32, ACCENT, None, 8)
        self.texte(76, 33, 'VT', 13, '#ffffff', 700, 'middle')
        self.texte(100, 33, 'Télésoin', 16, TEXTE, 700)
        for i, (glyphe, compte) in enumerate([('⌕', 0), ('✓', taches), ('✉', messages)]):
            x = 180 + i * 44
            self.texte(x + 22, 36, glyphe, 20, DISCRET, 400, 'middle')
            if compte:
                self.elements.append(f'<circle cx="{x + 34}" cy="16" r="8" fill="{ACCENT}"/>')
                self.texte(x + 34, 20, str(compte), 10, '#ffffff', 700, 'middle')
        self.elements.append(f'<circle cx="{L - 28}" cy="28" r="16" fill="{SELECTION}"/>')
        self.texte(L - 28, 33, 'DG', 12, ACCENT_FORT, 700, 'middle')

    def icone_menu(self, x, y):
        for k in range(3):
            self.rect(x + 2, y + 5 + k * 7, 20, 2.5, DISCRET, None, 1)

    def svg(self):
        corps = '\n  '.join(self.elements)
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{L}" height="{H}" viewBox="0 0 {L} {H}" '
                f'font-family="Inter, system-ui, sans-serif" role="img" aria-label="{escape(self.titre)}">\n'
                f'  <title>{escape(self.titre)}</title>\n  <rect width="{L}" height="{H}" fill="{FOND}"/>\n  {corps}\n</svg>\n')


def w01_coordination():
    e = Ecran('W01 — Tableau de coordination sur S21 : barre d\'application d\'une rangée')
    e.barre_d_application()
    e.note(14, 70, '1')
    e.texte(16, 92, '‹ Coordination', 13, ACCENT)
    e.texte(16, 122, 'Tableau de coordination', 22, TEXTE, 700)
    e.rect(16, 138, 328, 44, SURFACE, '#7a8b96')
    e.texte(28, 165, 'Rimouski (démonstration)', 15)
    e.texte(330, 165, '▾', 14, DISCRET, 400, 'end')
    e.rect(16, 190, 328, 44, SURFACE, '#7a8b96')
    e.texte(28, 217, 'Cette semaine', 15)
    e.texte(330, 217, '▾', 14, DISCRET, 400, 'end')
    e.texte(16, 256, '7 au 13 décembre 2026', 13, DISCRET)
    for i, (libelle, valeur) in enumerate([('Demandes', '0'), ('Non assignées', '0'), ('Anomalies', '0'), ('En retard', '0')]):
        x, y = 16 + (i % 2) * 168, 270 + (i // 2) * 84
        e.rect(x, y, 160, 76, SURFACE, BORDURE)
        e.texte(x + 12, y + 24, libelle, 12, DISCRET)
        e.texte(x + 12, y + 58, valeur, 26, TEXTE, 700)
    e.note(344, 270, '2')
    e.rect(16, 446, 328, 200, SURFACE, BORDURE)
    e.texte(28, 474, 'Charge de travail (heures)', 16, TEXTE, 700)
    for k in range(4):
        e.rect(28, 494 + k * 36, 80 + k * 50, 20, SELECTION, None, 4)
    return e


def w02_tiroir():
    e = Ecran('W02 — Menu en tiroir modal : voile, fermeture, langue et compte en pied')
    e.barre_d_application()
    e.rect(0, 0, L, H, '#14212b', None, 0, 'opacity="0.45"')
    e.rect(0, 0, 296, H, SURFACE, None, 0)
    e.rect(16, 12, 32, 32, ACCENT, None, 8)
    e.texte(32, 33, 'VT', 13, '#ffffff', 700, 'middle')
    e.texte(58, 26, 'VINA TÉLÉSOIN', 14, TEXTE, 700)
    e.texte(58, 42, 'Santé Québec — Capitale-Nationale', 11, DISCRET)
    e.texte(278, 34, '✕', 18, DISCRET, 400, 'end')
    e.note(282, 58, '3')
    y = 76
    for libelle, actif, sous in [('Coordination', False, False), ('Demandes', False, False), ('Usagers', False, False),
                                 ('Agenda et tournées', True, False), ('Agenda', False, True), ('Mon horaire', False, True),
                                 ('Routes de l\'équipe', False, True), ('Continuité des suivis', False, True),
                                 ('Services rendus', False, False), ('Rapports', False, False)]:
        if actif:
            e.rect(8, y - 4, 280, 44, SELECTION, None, 8)
        e.texte(32 if sous else 20, y + 22, libelle, 14 if sous else 15, ACCENT_FORT if actif else (DISCRET if sous else TEXTE),
                600 if actif else 400)
        y += 48
    e.elements.append(f'<line x1="0" y1="{H - 112}" x2="296" y2="{H - 112}" stroke="{BORDURE}"/>')
    e.texte(20, H - 80, 'English', 15, TEXTE)
    e.texte(20, H - 36, 'Docteur Gagnon — mon compte', 15, TEXTE)
    e.note(282, H - 112, '4')
    return e


def w03_agenda():
    e = Ecran('W03 — Agenda : outils groupés sur une rangée, filtres défilant horizontalement')
    e.barre_d_application()
    e.texte(16, 92, '‹ Agenda et tournées', 13, ACCENT)
    e.texte(16, 122, 'Agenda', 22, TEXTE, 700)
    e.rect(16, 138, 328, 48, ACCENT, None, 8)
    e.texte(180, 168, 'Planifier une intervention', 15, '#ffffff', 600, 'middle')
    e.rect(16, 198, 160, 44, SURFACE, '#7a8b96')
    e.rect(16, 198, 80, 44, SURFACE, None)
    e.texte(56, 225, 'Jour', 14, TEXTE, 500, 'middle')
    e.rect(96, 198, 80, 44, ACCENT, None, 8)
    e.texte(136, 225, 'Semaine', 14, '#ffffff', 600, 'middle')
    e.rect(184, 198, 160, 44, SURFACE, '#7a8b96')
    e.texte(196, 225, 'Moi', 14)
    e.texte(330, 225, '▾', 14, DISCRET, 400, 'end')
    e.rect(16, 250, 44, 44, SURFACE, '#7a8b96')
    e.texte(38, 278, '‹', 18, TEXTE, 600, 'middle')
    e.rect(68, 250, 224, 44, SURFACE, '#7a8b96')
    e.texte(180, 277, 'Aujourd\'hui · 7–13 déc.', 14, TEXTE, 500, 'middle')
    e.rect(300, 250, 44, 44, SURFACE, '#7a8b96')
    e.texte(322, 278, '›', 18, TEXTE, 600, 'middle')
    e.note(344, 250, '5')
    for k, (jour, heure, quoi) in enumerate([('Lun. 7', '18:00', 'Visite — Tremblay, Louise'), ('Mar. 8', '09:30', 'Appel — Gagnon, Roger')]):
        y = 312 + k * 84
        e.rect(16, y, 328, 76, SURFACE, BORDURE)
        e.rect(16, y, 4, 76, ACCENT, None, 2)
        e.texte(32, y + 26, f'{jour} · {heure}', 13, DISCRET)
        e.texte(32, y + 52, quoi, 15, TEXTE, 600)
    return e


def w04_taches():
    e = Ecran('W04 — Tâches : compteurs en bande, filtres en puces défilantes, action principale en bas')
    e.barre_d_application()
    e.texte(16, 92, '‹ Coordination', 13, ACCENT)
    e.texte(16, 122, 'Tâches de suivi', 22, TEXTE, 700)
    for i, (libelle, valeur) in enumerate([('Ouvertes', '3'), ('En retard', '0'), ('Achevées', '1')]):
        x = 16 + i * 112
        e.rect(x, 138, 104, 64, SURFACE, BORDURE)
        e.texte(x + 10, 158, libelle, 11, DISCRET)
        e.texte(x + 10, 190, valeur, 22, TEXTE, 700)
    x = 16
    for libelle, actif in [('À faire', True), ('En cours', False), ('Faites', False), ('Annulées', False), ('Toutes', False)]:
        largeur = 16 + len(libelle) * 8
        e.rect(x, 214, largeur, 36, ACCENT if actif else SURFACE, None if actif else '#7a8b96', 18)
        e.texte(x + largeur / 2, 237, libelle, 13, '#ffffff' if actif else TEXTE, 500, 'middle')
        x += largeur + 8
    e.note(344, 214, '6')
    for k in range(3):
        y = 264 + k * 92
        e.rect(16, y, 328, 84, SURFACE, BORDURE)
        e.texte(28, y + 26, 'Rappeler la pharmacie', 15, TEXTE, 600)
        e.texte(28, y + 48, 'Tremblay, Louise · échéance 8 déc.', 13, DISCRET)
        e.texte(28, y + 70, 'À faire', 12, ACCENT_FORT, 600)
    e.rect(16, H - 72, 328, 52, ACCENT, None, 10)
    e.texte(180, H - 40, 'Ouvrir une tâche', 16, '#ffffff', 600, 'middle')
    e.note(344, H - 72, '7')
    return e


def w05_connexion():
    e = Ecran('W05 — Connexion : une seule marque, formulaire pleine largeur')
    e.rect(0, 0, L, 56, SURFACE, None, 0)
    e.texte(16, 35, 'English', 14, DISCRET)
    e.texte(344, 35, 'Thème système', 14, DISCRET, 400, 'end')
    e.rect(148, 96, 64, 64, ACCENT, None, 14)
    e.texte(180, 137, 'VT', 22, '#ffffff', 700, 'middle')
    e.texte(180, 192, 'VINA TÉLÉSOIN', 20, TEXTE, 700, 'middle')
    e.texte(180, 214, 'Soins virtuels et télésurveillance', 13, DISCRET, 400, 'middle')
    e.note(240, 100, '8')
    for k, libelle in enumerate(['Identifiant', 'Mot de passe']):
        y = 250 + k * 84
        e.texte(16, y, libelle, 14, TEXTE, 500)
        e.rect(16, y + 10, 328, 48, SURFACE, '#7a8b96')
    e.rect(16, 432, 328, 52, ACCENT, None, 10)
    e.texte(180, 464, 'Se connecter', 16, '#ffffff', 600, 'middle')
    e.texte(180, 520, 'Comptes de démonstration', 14, ACCENT, 500, 'middle')
    return e


def w06_vitrine():
    e = Ecran('W06 — Site vitrine : en-tête d\'une rangée, rubriques derrière « Menu », pleine largeur')
    e.rect(0, 0, L, 56, SURFACE, None, 0)
    e.elements.append(f'<line x1="0" y1="56" x2="{L}" y2="56" stroke="{BORDURE}"/>')
    e.rect(16, 12, 32, 32, ACCENT, None, 8)
    e.texte(32, 33, 'VT', 13, '#ffffff', 700, 'middle')
    e.texte(56, 33, 'Télésoin', 16, TEXTE, 700)
    e.rect(196, 10, 96, 36, ACCENT, None, 8)
    e.texte(244, 33, 'Se connecter', 13, '#ffffff', 600, 'middle')
    e.icone_menu(312, 16)
    e.note(344, 62, '9')
    e.rect(0, 56, L, 220, '#e3f0f3', None, 0)
    e.rect(40, 80, 280, 170, SURFACE, BORDURE, 12)
    e.texte(16, 310, 'TÉLÉSURVEILLANCE ET SOINS VIRTUELS', 11, ACCENT, 600)
    e.texte(16, 346, 'Suivre quelqu\'un chez lui,', 26, TEXTE, 700)
    e.texte(16, 378, 'sans lui demander de', 26, TEXTE, 700)
    e.texte(16, 410, 'devenir technicien', 26, TEXTE, 700)
    e.texte(16, 446, 'Rappels, mesures, messages et visites', 15, DISCRET)
    e.texte(16, 468, 'dans un seul outil, en français.', 15, DISCRET)
    e.rect(16, 492, 328, 52, ACCENT, None, 10)
    e.texte(180, 524, 'Voir la démonstration', 16, '#ffffff', 600, 'middle')
    e.note(344, 492, '10')
    return e


if __name__ == '__main__':
    SORTIE.mkdir(parents=True, exist_ok=True)
    for fabrique, nom in [(w01_coordination, 'W01-coordination'), (w02_tiroir, 'W02-menu-en-tiroir'), (w03_agenda, 'W03-agenda'),
                          (w04_taches, 'W04-taches'), (w05_connexion, 'W05-connexion'), (w06_vitrine, 'W06-site-vitrine')]:
        (SORTIE / f'{nom}.svg').write_text(fabrique().svg(), encoding='utf-8')
        print(f'{nom}.svg')
