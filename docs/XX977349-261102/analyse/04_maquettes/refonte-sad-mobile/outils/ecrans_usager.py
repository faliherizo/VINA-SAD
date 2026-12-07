"""Schémas M11 à M16 : la personne suivie et son proche aidant (02_ecrans_usager_et_proche.md).

Cibles de 56 px (`cibleMinimale` de l'application) : population âgée, gestes imprécis.
"""
from gabarit_mobile import (ACCENT, ATTENUE, BORDURE, ETATS, L, MARGE, ONGLETS_USAGER, SURFACE, barre_onglets, bouton_large,
                            carte, case, entete, note, telephone)

PASTILLES = {'Messages': 1, 'Documents': 1}
X = MARGE + 16
CIBLE = 56


def bandeau_personne(s, y, nom):
    """Pour le proche aidant : la personne affichée est toujours nommée, et se change en un geste."""
    fond, encre = ETATS['information']
    s.rect(MARGE, y, L - 2 * MARGE, 44, fond, encre, 6, cadre=f'bandeau {nom}')
    s.texte(MARGE + 12, y + 27, f'Vous consultez : {nom}', 13, True, encre)
    s.rect(L - MARGE - 92, y, 92, 44, 'none', cadre='changer de personne')
    s.texte(L - MARGE - 12, y + 27, 'Changer', 13, True, ACCENT, ancre='end')


def m11_accueil():
    s = telephone('M11 — Accueil (usager)',
                  "Ce qui compte pour la personne suivie : la prochaine visite (qui, quand), ce qu'on attend "
                  "d'elle aujourd'hui, un message non lu, puis appeler l'équipe en un geste.")
    entete(s, 'Bonjour Louise', 'Lundi 7 décembre')
    carte(s, 96, 168, 'Prochaine visite')
    s.texte(X, 150, 'Aujourd\'hui, vers 9 h 00', 20, True, ACCENT)
    s.texte(X, 178, 'Isabelle Roy, infirmière', 16)
    s.texte(X, 202, 'Soins de plaie · environ 45 min', 14, False, ATTENUE)
    s.texte(X, 240, 'Toutes mes visites ›', 16, True, ACCENT)
    s.rect(X - 4, 212, 220, 44, 'none', cadre='lien visites')
    note(s, 1, 110)
    carte(s, 280, 196, 'À faire aujourd\'hui')
    case(s, X, 316, 'Prendre ma tension (matin)', True)
    case(s, X, 362, 'Répondre au questionnaire douleur')
    bouton_large(s, 412, 'Envoyer une mesure', True, X, L - 2 * X, CIBLE)
    note(s, 2, 294)
    carte(s, 492, 108, 'Message de l\'équipe · 08 h 05')
    s.texte(X, 548, '« Je passerai vers 9 h. Isabelle »', 15)
    s.texte(X, 580, 'Lire et répondre ›', 15, True, ACCENT)
    note(s, 3, 506)
    bouton_large(s, 616, 'Appeler mon équipe', False, MARGE, L - 2 * MARGE, CIBLE)
    s.texte(MARGE, 696, 'Urgence : composez le 911.', 14, True)
    s.texte(MARGE, 720, 'Info-Santé : 811.', 14, False, ATTENUE)
    note(s, 4, 644)
    barre_onglets(s, ONGLETS_USAGER, 'Accueil', PASTILLES)
    return s


def m12_mesures():
    s = telephone('M12 — Mes mesures (usager)',
                  "Saisie d'une mesure en gros caractères, valeur et unité écrites, confirmation immédiate. "
                  "Hors réseau, la mesure attend et le témoin le dit.")
    entete(s, 'Mes mesures', 'Envoyées à votre équipe', ('1 en attente', 'vigilance'))
    note(s, 1, 92)
    s.filtre(MARGE, 116, 'Tension', True, 15)
    s.filtre(MARGE + 104, 116, 'Poids', False, 15)
    s.filtre(MARGE + 190, 116, 'Glycémie', False, 15)
    carte(s, 176, 268, 'Nouvelle tension')
    s.champ(X, 236, 150, 'Haute (systolique)', '132')
    s.champ(X + 166, 236, 160, 'Basse (diastolique)', '84')
    s.champ(X, 312, 150, 'Pouls', '72')
    s.texte(X + 166, 348, 'mm Hg · battements/min', 13, False, ATTENUE)
    bouton_large(s, 372, 'Envoyer à mon équipe', True, X, L - 2 * X, CIBLE)
    note(s, 2, 190)
    carte(s, 460, 188, 'Dernières mesures')
    lignes = [('Aujourd\'hui 07 h 40', '128 / 82 · 70', 'En attente', 'vigilance'),
              ('Hier 07 h 35', '134 / 86 · 74', 'Reçue', 'succes'),
              ('Samedi 07 h 50', '130 / 80 · 68', 'Reçue', 'succes')]
    for i, (quand, valeur, etat, couleur) in enumerate(lignes):
        y = 500 + i * 46
        s.texte(X, y + 10, quand, 13, False, ATTENUE)
        s.texte(X, y + 30, valeur, 16, True)
        s.pastille(L - MARGE - 112, y + 8, etat, couleur, 96)
    note(s, 3, 474)
    s.texte(MARGE, 676, 'Pas de réseau : la mesure part dès le retour.', 13, False, ATTENUE)
    barre_onglets(s, ONGLETS_USAGER, 'Mesures', PASTILLES)
    return s


def m13_messages():
    s = telephone('M13 — Messages et appels (usager)',
                  "Un fil unique avec l'équipe, messages datés et signés; appel vidéo planifié avec son bouton "
                  "« Rejoindre » actif dix minutes avant.")
    entete(s, 'Messages', 'Votre équipe de soins à domicile')
    carte(s, 96, 128, 'Appel vidéo · aujourd\'hui 14 h 00')
    s.texte(X, 150, 'Dre Marie Bouchard', 15)
    bouton_large(s, 160, 'Rejoindre l\'appel', True, X, L - 2 * X, CIBLE)
    note(s, 1, 144)
    s.texte(MARGE, 252, 'Lundi 7 décembre', 13, True, ATTENUE)
    s.rect(MARGE, 264, 280, 76, '#e6eef2', rx=12, cadre='message reçu')
    s.texte(MARGE + 12, 290, 'Isabelle Roy · 08 h 05', 12, True, ATTENUE)
    s.texte(MARGE + 12, 316, 'Je passerai vers 9 h.', 15)
    s.rect(L - MARGE - 240, 356, 240, 76, ACCENT, rx=12, cadre='message envoyé')
    s.texte(L - MARGE - 228, 382, 'Vous · 08 h 20', 12, True, '#ffffff')
    s.texte(L - MARGE - 228, 408, 'Merci, je serai là.', 15, False, '#ffffff')
    s.texte(L - MARGE, 452, 'Lu par l\'équipe', 12, False, ATTENUE, ancre='end')
    note(s, 2, 278)
    s.encadre(MARGE, 476, L - 2 * MARGE, 'Pas pour une urgence : composez le 911', 'vigilance', 32)
    s.champ(MARGE, 540, L - 2 * MARGE - 100, 'Votre message', 'Écrire…', indice=True)
    bouton_large(s, 548, 'Envoyer', True, L - MARGE - 92, 92, 44)
    note(s, 3, 524)
    bouton_large(s, 616, 'Appeler mon équipe', False, MARGE, L - 2 * MARGE, CIBLE)
    barre_onglets(s, ONGLETS_USAGER, 'Messages', {'Documents': 1})
    return s


def m14_sante():
    s = telephone('M14 — Ma santé (usager)',
                  "Lecture seule : allergies, médicaments en cours, objectifs du plan, tendance des mesures. "
                  "Chaque rubrique dit d'où vient l'information et quand elle a été mise à jour.")
    entete(s, 'Ma santé', 'Lecture seule · à jour le 4 décembre')
    carte(s, 96, 96, 'Allergies')
    s.encadre(X, 140, 300, 'Pénicilline : réaction grave', 'critique', 32)
    note(s, 1, 110)
    carte(s, 204, 168, 'Médicaments en cours')
    for i, (nom, poso) in enumerate([('Métoprolol 25 mg', '1 comprimé matin et soir'),
                                     ('Acétaminophène 500 mg', 'au besoin, 4 fois par jour au plus')]):
        y = 266 + i * 50
        s.texte(X, y, nom, 15, True)
        s.texte(X, y + 22, poso, 13, False, ATTENUE)
    note(s, 2, 218)
    carte(s, 384, 124, 'Mon plan de soins')
    s.texte(X, 436, 'Plaie fermée en 6 semaines', 15)
    s.texte(X, 460, 'Semaine 1 sur 6 · révisé le 2 déc.', 13, False, ATTENUE)
    s.texte(X, 490, 'Lire mon plan ›', 15, True, ACCENT)
    note(s, 3, 398)
    carte(s, 520, 164, 'Tension · 7 derniers jours')
    points = [(48, 640), (92, 628), (136, 646), (180, 620), (224, 632), (268, 624), (312, 616)]
    for (x1, y1), (x2, y2) in zip(points, points[1:]):
        s.ligne(x1, y1, x2, y2, ACCENT)
    s.texte(X, 672, 'Stable : entre 128 et 136 (haute)', 13, False, ATTENUE)
    note(s, 4, 534)
    barre_onglets(s, ONGLETS_USAGER, 'Santé', PASTILLES)
    return s


def m15_documents():
    s = telephone('M15 — Documents (usager)',
                  "Ce que l'équipe a remis : plan de soins à prendre connaissance, fiches d'enseignement, "
                  "questionnaires à remplir. Un document lu est marqué comme tel.")
    entete(s, 'Documents', 'Remis par votre équipe')
    w = s.filtre(MARGE, 116, 'À lire (1)', True, 15)
    s.filtre(MARGE + w + 8, 116, 'Tous', False, 15)
    carte(s, 176, 160, 'Plan de soins · 2 décembre', 'vigilance')
    s.pastille(X, 220, 'Nouveau', 'vigilance', 84)
    s.texte(X, 270, 'Lisez-le, puis confirmez.', 14, False, ATTENUE)
    bouton_large(s, 280, 'Lire et confirmer', True, X, L - 2 * X, CIBLE - 8)
    note(s, 1, 190)
    carte(s, 352, 196, 'Fiches d\'enseignement')
    for i, (titre, etat, couleur) in enumerate([('Soins de votre plaie', 'Lue', 'succes'),
                                               ('Prévenir les chutes', 'Lue', 'succes'),
                                               ('Bien prendre sa tension', 'À lire', 'accent')]):
        y = 396 + i * 48
        s.rect(X - 8, y - 4, L - 2 * X + 16, 44, 'none', cadre=f'fiche {titre}')
        s.texte(X, y + 24, titre, 15)
        s.pastille(L - MARGE - 92, y + 6, etat, couleur, 76)
    note(s, 2, 366)
    carte(s, 564, 136, 'Questionnaires')
    s.texte(X, 616, 'Douleur · 5 questions', 15)
    s.texte(X, 638, 'À remplir avant jeudi', 13, False, ATTENUE)
    bouton_large(s, 644, 'Remplir', False, L - MARGE - 128, 112, 48)
    note(s, 3, 578)
    barre_onglets(s, ONGLETS_USAGER, 'Documents', {'Messages': 1})
    return s


def m16_proche():
    s = telephone('M16 — Proche aidant : la personne accompagnée',
                  "Le proche choisit la personne qu'il accompagne; chaque carte dit ce que le consentement "
                  "permet. Ensuite, les onglets M11 à M15 portent sur cette personne, nommée en tête.")
    entete(s, 'Qui accompagnez-vous ?', 'Paul Tremblay, proche aidant')
    for i, (nom, lien, droits, echeance) in enumerate([
            ('Louise Tremblay', 'Votre mère', 'Visites, messages, mesures, documents', 'jusqu\'au 31 mars'),
            ('Henri Tremblay', 'Votre père', 'Visites et messages seulement', 'jusqu\'au 15 janvier')]):
        y = 112 + i * 172
        carte(s, y, 156, nom)
        s.texte(X, y + 52, lien, 14, False, ATTENUE)
        s.texte(X, y + 80, droits, 14)
        s.texte(X, y + 102, f'Consentement {echeance}', 13, False, ATTENUE)
        bouton_large(s, y + 108, f'Voir {nom.split()[0]}', True, X, 150, 40)
    note(s, 1, 126)
    note(s, 2, 220)
    s.texte(MARGE, 470, 'Une fois la personne choisie :', 14, True)
    bandeau_personne(s, 484, 'Louise Tremblay')
    note(s, 3, 470)
    carte(s, 544, 112, 'Ce que vous ne voyez pas')
    s.texte(X, 596, 'Notes cliniques et dossier complet :', 14)
    s.texte(X, 618, 'hors du consentement accordé.', 14)
    s.texte(MARGE, 688, 'Mes consentements ›', 16, True, ACCENT)
    s.rect(MARGE - 4, 660, 216, CIBLE, 'none', cadre='lien consentements')
    note(s, 4, 680)
    barre_onglets(s, ONGLETS_USAGER, 'Accueil', {})
    return s


ECRANS = {
    'M11-accueil-usager.svg': m11_accueil,
    'M12-mes-mesures.svg': m12_mesures,
    'M13-messages-et-appels.svg': m13_messages,
    'M14-ma-sante.svg': m14_sante,
    'M15-documents.svg': m15_documents,
    'M16-proche-aidant.svg': m16_proche,
}
