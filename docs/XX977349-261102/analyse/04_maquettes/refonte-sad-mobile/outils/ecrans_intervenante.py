"""Schémas M01 à M10 : l'intervenante en tournée (01_ecrans_intervenante.md)."""
from gabarit_mobile import (case, note, ACCENT, ATTENUE, BORDURE, BORDURE_FORTE, CHAMP, L, MARGE, ONGLETS_INTERVENANTE,
                            SURFACE, barre_onglets, bouton_large, carte, entete, ligne_info, telephone)

PASTILLES = {'Tâches': 3, 'Messages': 1}
X = MARGE + 16


def m01_journee():
    s = telephone('M01 — Ma journée (intervenante)',
                  "Tableau du jour : état des envois, prochaine visite avec sa consigne, compteurs des visites, "
                  "tâches, signatures et messages, puis les changements reçus depuis ce matin.")
    entete(s, 'Ma journée', 'Lundi 7 décembre · Isabelle Roy, infirmière', ('Envois ✓', 'succes'))
    note(s, 1, 92)
    carte(s, 120, 196, 'Prochaine visite · 09 h 00', 'vigilance')
    s.texte(X, 172, 'Louise Tremblay, 82 ans', 18, True)
    s.texte(X, 196, '12, rue des Érables, Gaspé · 12 min', 14, False, ATTENUE)
    s.encadre(X, 210, 300, '⚠ Consigne : chien à attacher', 'vigilance')
    bouton_large(s, 252, 'Ouvrir la visite', True, X, 172)
    bouton_large(s, 252, 'Itinéraire', False, X + 180, 146)
    note(s, 2, 136)
    for i, (nombre, libelle, sous) in enumerate([('6', 'Visites', '2 faites'), ('3', 'Tâches dues', '1 en retard'),
                                                 ('1', 'À signer', 'note de vendredi'), ('1', 'Message', 'non lu')]):
        x = MARGE + (i % 2) * 183
        y = 332 + (i // 2) * 100
        s.rect(x, y, 175, 88, SURFACE, BORDURE, 12, cadre=f'compteur {libelle}')
        s.texte(x + 16, y + 38, nombre, 28, True, ACCENT)
        s.texte(x + 52, y + 34, libelle, 14, True)
        s.texte(x + 16, y + 68, sous, 13, False, ATTENUE)
    note(s, 3, 326)
    carte(s, 540, 212, 'Changements depuis 7 h')
    s.texte(X, 596, '10 h 40 · visite ajoutée', 14, True)
    s.texte(X, 616, 'Gilles Côté, remplacement de Marc Côté', 13, False, ATTENUE)
    s.ligne(X, 632, L - MARGE - 16, 632, BORDURE)
    s.texte(X, 656, '14 h 00 · visite déplacée à 15 h 30', 14, True)
    s.texte(X, 676, 'Motif : rendez-vous médical de l\'usager', 13, False, ATTENUE)
    bouton_large(s, 692, 'Voir la tournée mise à jour', False, X, 326)
    note(s, 4, 552)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Journée', PASTILLES)
    return s


def m02_tournee():
    s = telephone('M02 — Ma tournée, liste ordonnée',
                  "Les visites du jour dans l'ordre de la route : heure, personne, service, temps de déplacement, "
                  "état écrit. Bascule Liste et Carte. Un ordre modifié demande un motif (écart de route).")
    entete(s, 'Ma tournée', '6 visites · 48 km · à jour à 08 h 12', ('Envois ✓', 'succes'))
    s.filtre(MARGE, 116, 'Liste', True)
    s.filtre(MARGE + 74, 116, 'Carte')
    note(s, 1, 138)
    visites = [('1', '08 h 00', 'Roger Gagnon', 'Pansement · 30 min', 'Faite', 'succes'),
               ('2', '09 h 00', 'Louise Tremblay', 'Soins de plaie · 45 min', 'À faire', 'accent'),
               ('3', '10 h 40', 'Gilles Côté', 'Prise de sang · 20 min', 'Ajoutée', 'vigilance'),
               ('4', '13 h 15', 'Anne Pelletier', 'Évaluation · 60 min', 'À faire', 'accent')]
    for i, (n, heure, nom, service, etat, couleur) in enumerate(visites):
        y = 176 + i * 112
        carte(s, y, 100, None, 'succes' if couleur == 'succes' else None)
        s.texte(X, y + 30, f'{n}. {heure}', 16, True, ACCENT)
        s.pastille(L - MARGE - 100, y + 12, etat, couleur, 84)
        s.texte(X, y + 56, nom, 16, True)
        s.texte(X, y + 80, service, 13, False, ATTENUE)
        if i:
            s.texte(L - MARGE - 16, y + 80, f'{8 + i * 4} min', 13, False, ATTENUE, ancre='end')
    note(s, 2, 232)
    s.encadre(MARGE, 628, L - 2 * MARGE, 'Ordre changé : 3 avant 2 — dites pourquoi', 'vigilance', 32)
    bouton_large(s, 668, 'Indiquer le motif de l\'écart', False)
    note(s, 3, 692)
    s.texte(MARGE, 742, 'Hors réseau, la liste reste lisible.', 13, False, ATTENUE)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Tournée', PASTILLES)
    return s


def m03_carte():
    s = telephone('M03 — Carte de la route du jour',
                  "Carte de la route : visites numérotées dans l'ordre, position actuelle, distance et durée "
                  "estimées entre les arrêts. Hors réseau, la carte s'efface et la liste reste.")
    entete(s, 'Ma tournée', 'Route du jour · 48 km · 1 h 35 de route', ('Envois ✓', 'succes'))
    s.filtre(MARGE, 116, 'Liste')
    s.filtre(MARGE + 74, 116, 'Carte', True)
    s.rect(MARGE, 172, L - 2 * MARGE, 420, '#e6eef2', BORDURE, 12, cadre='carte géographique')
    points = [(70, 520), (150, 430), (240, 360), (300, 250), (200, 220)]
    for (x1, y1), (x2, y2) in zip(points, points[1:]):
        s.ligne(x1, y1, x2, y2, ACCENT)
    for i, (x, y) in enumerate(points, start=1):
        s.parties.append(f'<circle cx="{x}" cy="{y}" r="14" fill="{ACCENT if i > 1 else "#14634a"}"/>')
        s.texte(x, y + 5, str(i), 13, True, '#ffffff', ancre='middle')
    s.parties.append('<circle cx="110" cy="480" r="8" fill="#ffffff" stroke="#0d6270" stroke-width="4"/>')
    s.texte(126, 486, 'Vous', 12, True, ACCENT)
    note(s, 1, 186)
    carte(s, 608, 148, 'Arrêt 2 · 09 h 00')
    s.texte(X, 660, 'Louise Tremblay · 12 min · 6,4 km', 14)
    bouton_large(s, 676, 'Ouvrir la visite', True, X, 172)
    bouton_large(s, 676, 'Itinéraire', False, X + 180, 146)
    note(s, 2, 620)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Tournée', PASTILLES)
    return s


def m04_visite():
    s = telephone('M04 — Visite : arriver, lire, faire',
                  "Écran de la visite poussé depuis la tournée : identité, consignes et allergie en évidence, "
                  "ce qu'il faut faire, plan en vigueur, dernières notes, puis les gestes de la visite.")
    entete(s, 'Louise Tremblay', None, ('Envois ✓', 'succes'), retour='Ma tournée')
    s.texte(MARGE, 104, '82 ans · Soins de plaie · 09 h 00 – 09 h 45', 13, False, ATTENUE)
    s.encadre(MARGE, 116, L - 2 * MARGE, '⚠ Consigne : chien à attacher', 'vigilance', 32)
    s.encadre(MARGE, 154, L - 2 * MARGE, 'Allergie : pénicilline (grave)', 'critique', 32)
    note(s, 1, 132)
    bouton_large(s, 200, 'Je suis arrivée · 08 h 58', True)
    note(s, 2, 224)
    carte(s, 264, 184, 'À faire pendant la visite')
    for i, tache in enumerate(['Réfection du pansement, talon droit', 'Mesure de la douleur (0 à 10)',
                               'Vérifier la prise des médicaments']):
        case(s, X, 296 + i * 44, tache)
    note(s, 3, 278)
    carte(s, 460, 148, 'Plan en vigueur · PTI du 2 déc.')
    s.texte(X, 512, 'Objectif : plaie fermée en 6 semaines', 14)
    s.texte(X, 536, 'Vendredi : plaie 2 cm, douleur 3/10', 13, False, ATTENUE)
    s.rect(X - 4, 548, 132, 44, 'none', cadre='lien plan complet')
    s.texte(X, 576, 'Plan complet ›', 14, True, ACCENT)
    s.rect(X + 156, 548, 170, 44, 'none', cadre='lien notes')
    s.texte(X + 160, 576, 'Toutes les notes ›', 14, True, ACCENT)
    note(s, 4, 474)
    bouton_large(s, 624, 'Documenter', False, MARGE, 175)
    bouton_large(s, 624, 'Joindre une photo', False, MARGE + 183, 175)
    bouton_large(s, 684, 'Confirmer le service rendu', True)
    note(s, 5, 708)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Tournée', PASTILLES)
    return s


def m05_documenter():
    s = telephone('M05 — Documenter la visite',
                  "Note d'évolution selon le gabarit de la profession et formulaires préremplis; brouillon gardé "
                  "chiffré sur l'appareil; une note déjà envoyée se complète par un addenda, sans la remplacer.")
    entete(s, 'Documenter', None, ('Envois ✓', 'succes'), retour='Louise Tremblay')
    x = MARGE
    for libelle, actif in [('Note', True), ('Formulaires (2)', False), ('Addenda', False)]:
        x += s.filtre(x, 112, libelle, actif) + 12
    note(s, 1, 134)
    s.champ(MARGE, 184, L - 2 * MARGE, 'Gabarit', 'Soins de plaie — infirmière', liste=True)
    s.texte(MARGE, 264, 'Observation', 13, True)
    s.rect(MARGE, 272, L - 2 * MARGE, 132, SURFACE, BORDURE_FORTE, 8, cadre='zone de note')
    s.texte(MARGE + 12, 298, 'Plaie propre, bords rosés, 1,5 cm.', 14)
    s.texte(MARGE + 12, 320, 'Pansement refait. Douleur 2/10.', 14)
    s.texte(MARGE, 424, 'Brouillon gardé chiffré sur l\'appareil · 09 h 21', 13, False, ATTENUE)
    note(s, 2, 286)
    carte(s, 440, 132, 'Formulaire : échelle de Braden')
    s.texte(X, 492, 'Prérempli depuis l\'évaluation du 2 déc.', 13, False, ATTENUE)
    s.texte(X, 516, '6 champs sur 6 · score 17', 14)
    s.texte(X, 548, 'Revoir et confirmer ›', 14, True, ACCENT)
    note(s, 3, 454)
    bouton_large(s, 592, 'Enregistrer la note', True)
    s.texte(MARGE, 664, 'Elle part à l\'envoi suivant; hors réseau,', 13, False, ATTENUE)
    s.texte(MARGE, 684, 'elle attend sur l\'appareil.', 13, False, ATTENUE)
    note(s, 4, 616)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Tournée', PASTILLES)
    return s


def m06_confirmer():
    s = telephone('M06 — Confirmer le service rendu',
                  "Début, fin et durée relevés; tâches réalisées; statut du service en toutes lettres; motif exigé "
                  "si le service n'est pas entièrement rendu; mécanisme de preuve offert par l'établissement.")
    entete(s, 'Confirmer le service', None, ('Envois ✓', 'succes'), retour='Louise Tremblay')
    carte(s, 112, 104, 'Soins de plaie · domicile')
    s.texte(X, 164, 'Début 08 h 58 · Fin 09 h 41 · 43 min', 14)
    s.texte(X, 188, 'Corriger les heures ›', 14, True, ACCENT)
    note(s, 1, 126)
    s.texte(MARGE, 244, 'Le service a été', 13, True)
    for y, rangee in [(254, [('Rendu', False), ('Partiellement rendu', True)]),
                      (306, [('Non rendu', False), ('Refusé', False), ('Reporté', False)])]:
        x = MARGE
        for libelle, actif in rangee:
            x += s.filtre(x, y, libelle, actif) + 12
    note(s, 2, 240)
    s.champ(MARGE, 374, L - 2 * MARGE, 'Motif (exigé)', 'Usager fatigué, mesure reportée', liste=True)
    note(s, 3, 360)
    carte(s, 448, 176, 'Preuve de la visite')
    case(s, X, 480, 'Signature de l\'usager', True)
    case(s, X, 524, 'Position relevée une fois (± 50 m)')
    s.texte(X, 592, 'Offerts selon votre établissement.', 13, False, ATTENUE)
    s.texte(X, 612, 'Seul le constat est conservé.', 13, False, ATTENUE)
    note(s, 4, 462)
    bouton_large(s, 640, 'Faire signer l\'usager', False)
    bouton_large(s, 700, 'Confirmer le service', True)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Tournée', PASTILLES)
    return s


def m07_signatures():
    s = telephone('M07 — Documents à signer',
                  "Documents qui attendent la signature, la cosignature ou l'approbation de l'intervenante, avec "
                  "leur échéance; lecture du document, signature ou refus motivé; hors réseau, signature gardée.")
    entete(s, 'À signer', None, ('Envois ✓', 'succes'), retour='Ma journée')
    for i, (titre, qui, action, etat) in enumerate([
            ('Note d\'évolution du 4 déc.', 'Louise Tremblay · votre note', 'Signer', 'vigilance'),
            ('PTI de Roger Gagnon', 'Rédigé par Marie Dubé, inf.', 'Cosigner', 'information')]):
        y = 112 + i * 164
        carte(s, y, 152, titre, etat if etat != 'information' else None)
        s.texte(X, y + 52, qui, 13, False, ATTENUE)
        s.pastille(X, y + 62, 'Échéance aujourd\'hui' if i == 0 else 'Échéance mercredi',
                   'vigilance' if i == 0 else 'information')
        bouton_large(s, y + 98, f'Lire et {action.lower()}', True, X, 200, 44)
    note(s, 1, 126)
    carte(s, 452, 228, 'Signer la note du 4 déc.')
    s.texte(X, 504, 'Je confirme être l\'autrice de cette note.', 14)
    s.texte(X, 528, 'La signature date et scelle le document.', 13, False, ATTENUE)
    bouton_large(s, 548, 'Signer', True, X, 150, 44)
    bouton_large(s, 548, 'Refuser…', False, X + 162, 164, 44)
    s.texte(X, 624, 'Hors réseau : gardée sur l\'appareil,', 13, False, ATTENUE)
    s.texte(X, 644, 'envoyée au retour du réseau.', 13, False, ATTENUE)
    note(s, 2, 466)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Journée', PASTILLES)
    return s


def m08_taches():
    s = telephone('M08 — Mes tâches',
                  "Tâches de l'intervenante groupées par échéance; chaque tâche dit l'usager et l'état; un geste "
                  "change l'état (réalisée, partielle, reportée, refusée) avec motif; ajout d'une tâche ponctuelle.")
    entete(s, 'Mes tâches', 'À jour à 08 h 12', ('Envois ✓', 'succes'))
    s.filtre(MARGE + s.filtre(MARGE, 112, 'À faire (3)', True) + 12, 112, 'Faites')
    s.bouton(L - MARGE - 100, 112, '+ Ajouter', True, 100)
    note(s, 1, 166)
    s.texte(MARGE, 190, 'En retard', 14, True, '#a8420b')
    carte(s, 200, 100, None, 'urgente')
    s.texte(X, 230, 'Rappeler la pharmacie', 16, True)
    s.texte(X, 254, 'Roger Gagnon · échéance vendredi', 13, False, ATTENUE)
    s.texte(X, 284, 'Changer l\'état ›', 14, True, ACCENT)
    s.texte(MARGE, 332, 'Aujourd\'hui', 14, True)
    for i, (titre, sous) in enumerate([('Commander le matériel de plaie', 'Louise Tremblay · 17 h'),
                                       ('Réévaluer le risque de chute', 'Anne Pelletier · 17 h')]):
        y = 342 + i * 112
        carte(s, y, 100)
        s.texte(X, y + 30, titre, 16, True)
        s.texte(X, y + 54, sous, 13, False, ATTENUE)
        s.texte(X, y + 84, 'Changer l\'état ›', 14, True, ACCENT)
    note(s, 2, 214)
    carte(s, 576, 188, 'Tâche « Commander le matériel »')
    for i, libelle in enumerate(['Réalisée', 'Partielle', 'Reportée', 'Refusée']):
        s.filtre(X + (i % 2) * 112, 610 + (i // 2) * 50, libelle, i == 0)
    bouton_large(s, 712, 'Enregistrer l\'état', True, X, 326, 44)
    note(s, 3, 590)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Tâches', PASTILLES)
    return s


def m09_messages():
    s = telephone('M09 — Messages de l\'équipe',
                  "Fils sécurisés de l'équipe et des dossiers : seuls les destinataires autorisés lisent; non lus "
                  "en tête; hors réseau, les messages déjà reçus restent lisibles et la réponse attend.")
    entete(s, 'Messages', 'À jour à 08 h 12', ('Envois ✓', 'succes'))
    s.encadre(MARGE, 112, L - 2 * MARGE, 'Échanges réservés aux personnes autorisées', 'information', 32)
    note(s, 1, 92)
    fils = [('Équipe SAD — secteur Nord', 'Marie : la visite de 14 h est déplacée', '08 h 05', True),
            ('Dossier · Louise Tremblay', 'Dr Gagnon : surveiller la fièvre', 'hier', False),
            ('Dossier · Roger Gagnon', 'Vous : pansement fait, rien à signaler', 'ven.', False)]
    for i, (titre, dernier, quand, non_lu) in enumerate(fils):
        y = 160 + i * 104
        carte(s, y, 92, None, 'accent' if non_lu else None)
        s.texte(X, y + 30, titre, 16, True)
        s.texte(L - MARGE - 16, y + 30, quand, 12, False, ATTENUE, ancre='end')
        s.texte(X, y + 56, dernier, 13, False, ATTENUE)
        if non_lu:
            s.pastille(X, y + 64, 'Non lu', 'accent', 72)
    note(s, 2, 236)
    carte(s, 480, 176, 'Équipe SAD — secteur Nord')
    s.texte(X, 532, 'Marie Dubé · 08 h 05', 12, True, ATTENUE)
    s.texte(X, 552, 'La visite de 14 h est déplacée à 15 h 30.', 14)
    s.champ(X, 584, 326, 'Votre réponse', 'Bien reçu', False)
    note(s, 3, 494)
    bouton_large(s, 676, 'Envoyer', True)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Messages', PASTILLES)
    return s


def m10_envois():
    s = telephone('M10 — Envois et hors ligne',
                  "Ce qui attend sur l'appareil, ce qui est parti, et les conflits à trancher; rappel de ce que "
                  "garde l'appareil (chiffré) et jusqu'à quand.")
    entete(s, 'Envois', None, ('Hors ligne · 2 en attente', 'vigilance'), retour='Ma journée')
    s.encadre(MARGE, 104, L - 2 * MARGE, 'Hors ligne : la tournée reste lisible', 'vigilance', 32)
    note(s, 1, 120)
    carte(s, 152, 168, 'En attente sur l\'appareil (2)')
    s.texte(X, 204, 'Note · Louise Tremblay · 09 h 21', 14)
    s.texte(X, 228, 'Service confirmé · Louise Tremblay', 14)
    s.texte(X, 260, 'Partiront d\'eux-mêmes au retour du réseau.', 13, False, ATTENUE)
    bouton_large(s, 268, 'Réessayer maintenant', False, X, 326, 44)
    note(s, 2, 166)
    carte(s, 336, 192, 'À trancher (1)', 'urgente')
    s.texte(X, 388, 'Consigne de Gilles Côté modifiée', 14, True)
    s.texte(X, 410, 'au bureau pendant votre saisie.', 14, True)
    s.texte(X, 434, 'Les deux versions sont gardées.', 13, False, ATTENUE)
    bouton_large(s, 448, 'Voir', False, X, 100, 44)
    bouton_large(s, 448, 'Garder la mienne', True, X + 112, 214, 44)
    note(s, 3, 350)
    carte(s, 544, 132, 'Ce que garde l\'appareil')
    s.texte(X, 596, 'Tournée et brouillons, chiffrés;', 14)
    s.texte(X, 618, 'clé dans le trousseau du système.', 14)
    s.texte(X, 650, 'Effacés le 8 déc. à 7 h, réseau ou non.', 13, False, ATTENUE)
    note(s, 4, 558)
    barre_onglets(s, ONGLETS_INTERVENANTE, 'Journée', PASTILLES)
    return s


ECRANS = {
    'M01-ma-journee.svg': m01_journee,
    'M02-ma-tournee.svg': m02_tournee,
    'M03-carte-de-la-route.svg': m03_carte,
    'M04-visite.svg': m04_visite,
    'M05-documenter.svg': m05_documenter,
    'M06-confirmer-le-service.svg': m06_confirmer,
    'M07-documents-a-signer.svg': m07_signatures,
    'M08-mes-taches.svg': m08_taches,
    'M09-messages-de-l-equipe.svg': m09_messages,
    'M10-envois-et-hors-ligne.svg': m10_envois,
}
