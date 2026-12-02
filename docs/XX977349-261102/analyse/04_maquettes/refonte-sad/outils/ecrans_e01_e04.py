"""Schémas E01 à E04 : accueil par rôle, file des demandes, détail d'une demande, recherche et inscription."""
from schema import (ACCENT, ATTENUE, BORDURE, SURFACE, TEXTE, Schema)


def ligne_intervention(s, haut, heure, usager, service, lieu, etat, couleur, consigne=None):
    s.rect(272, haut, 548, 64, 'none', cadre=f'rangée {usager}')
    s.texte(280, haut + 26, heure, 14, True)
    s.texte(392, haut + 26, f'{usager} — {service}', 14, True, ACCENT)
    s.texte(392, haut + 50, lieu, 13, False, ATTENUE)
    s.pastille(712, haut + 10, etat, couleur, 100)
    if consigne:
        s.pastille(560, haut + 34, f'⚠ Attention : {consigne}', 'vigilance')
    s.ligne(280, haut + 64, 812, haut + 64)


def tuile(s, x, y, w, libelle, nombre, etat=None):
    s.rect(x, y, w, 72, SURFACE, BORDURE, 12, cadre=f'tuile {libelle}')
    s.texte(x + 16, y + 26, libelle, 13, False, ATTENUE)
    s.texte(x + 16, y + 58, nombre, 24, True)
    if etat:
        s.pastille(x + w - 112, y + 38, etat[0], etat[1], 96)


def e01_ma_journee():
    s = Schema(1280, 800, 'E01 — Ma journée de l\'intervenante (portable, 1280 px)',
               'Barre supérieure et rail, « Ma journée » actif; titre du jour et quatre tuiles chiffrées '
               '(interventions, tâches en retard, documents à décider, brouillons); liste des cinq interventions '
               'du jour avec leur état en mots et les consignes de sécurité signalées « Attention »; tâches '
               'ouvertes avec échéance; documents à cosigner ou approuver et brouillons de notes à reprendre.')
    s.barre_superieure('Julie Tremblay')
    s.rail('Ma journée')
    s.commentaire('③ En-tête du jour et tuiles')
    s.texte(256, 96, 'Ma journée — mardi 2 décembre 2026', 24, True)
    s.texte(256, 124, 'Équipe SAD Côte-de-Gaspé · infirmière clinicienne', 14, False, ATTENUE)
    s.bouton(1102, 76, 'Nouvelle tâche')
    tuile(s, 256, 152, 238, 'Interventions aujourd\'hui', '5')
    tuile(s, 510, 152, 238, 'Tâches en retard', '1', ('En retard', 'urgente'))
    tuile(s, 764, 152, 238, 'À cosigner ou approuver', '1')
    tuile(s, 1018, 152, 238, 'Brouillons de notes', '1')
    s.annotation(3, 1268, 188)

    s.commentaire('④ Mes interventions du jour')
    s.carte(256, 240, 580, 536, 'Mes interventions du jour (5)')
    ligne_intervention(s, 288, '08:30–09:15', 'Louise Tremblay', 'Soins de plaie', 'Visite · Gaspé',
                       'Réalisée', 'succes', 'visite à deux')
    ligne_intervention(s, 352, '10:00–10:45', 'Gérard Arsenault', 'Signes vitaux', 'Visite · Rivière-au-Renard',
                       'Planifiée', 'information')
    ligne_intervention(s, 416, '11:30–12:00', 'Rita Cloutier', 'Suivi de médication', 'Appel',
                       'Planifiée', 'information')
    ligne_intervention(s, 480, '13:30–14:30', 'Jean-Guy Synnott', 'Risque de chute', 'Visite · Cap-aux-Os',
                       'Planifiée', 'information', 'escalier glacé')
    ligne_intervention(s, 544, '15:00–15:30', 'Yvette Poirier', 'Suivi', 'Téléconsultation',
                       'Reportée', 'vigilance')
    s.texte(280, 640, 'Une intervention reportée reste dans la liste, avec son état en mots.', 13, False, ATTENUE)
    s.lien(280, 748, 'Voir mon agenda')
    s.lien(440, 748, 'Confirmer les services rendus')
    s.annotation(4, 244, 264)

    s.commentaire('⑤ Mes tâches')
    s.carte(852, 240, 404, 288, 'Mes tâches (3)')
    taches = [('Réévaluer le risque de chute', 'Louise Tremblay · échéance 2026-12-01', ('En retard', 'urgente')),
              ('Rappeler la fille de l\'usager', 'Gérard Arsenault · échéance 2026-12-02', None),
              ('Remettre le PTI à l\'usager', 'Louise Tremblay · échéance 2026-12-09', None)]
    for i, (titre, detail, etat) in enumerate(taches):
        haut = 288 + 64 * i
        s.rect(868, haut, 372, 64, 'none', cadre=f'tâche {titre}')
        s.texte(876, haut + 26, titre, 14, True, ACCENT)
        s.texte(876, haut + 50, detail, 13, False, ATTENUE)
        if etat:
            s.pastille(1144, haut + 8, etat[0], etat[1], 88)
    s.lien(876, 508, 'Toutes mes tâches')
    s.annotation(5, 1268, 264)

    s.commentaire('⑥ À décider : signatures et brouillons')
    s.carte(852, 544, 404, 232, 'À décider (2)')
    s.rect(868, 588, 372, 64, 'none', cadre='signature')
    s.texte(876, 614, 'PTI — soins de plaie, version 2', 14, True, ACCENT)
    s.texte(876, 638, 'Cosignature attendue · Louise Tremblay', 13, False, ATTENUE)
    s.ligne(876, 652, 1232, 652)
    s.rect(868, 656, 372, 64, 'none', cadre='brouillon')
    s.texte(876, 682, 'Brouillon de note · Rita Cloutier', 14, True, ACCENT)
    s.texte(876, 706, 'Enregistré le 2026-12-01 à 16:42', 13, False, ATTENUE)
    s.lien(876, 756, 'Ouvrir la file des signatures')
    s.annotation(6, 1268, 568)
    return s


def e01_coordination():
    s = Schema(1280, 800, 'E01 — Tableau de coordination (portable, 1280 px)',
               'Barre supérieure et rail, « Ma journée » actif pour la coordonnatrice; choix de l\'équipe et de '
               'la période; quatre tuiles (demandes à traiter, interventions non assignées, anomalies, tâches en '
               'retard); charge de travail par intervenant en heures planifiées, réalisées et directes; décompte '
               'des interventions par état sous forme de filtres; anomalies de planification avec leur raison en '
               'mots; résumé de la file des demandes.')
    s.barre_superieure('Sophie Gagnon')
    s.rail('Ma journée')
    s.commentaire('③ En-tête, équipe et période')
    s.texte(256, 96, 'Tableau de coordination', 24, True)
    s.texte(256, 124, 'Équipe SAD Côte-de-Gaspé · semaine du 1er au 7 décembre 2026', 14, False, ATTENUE)
    s.champ(808, 74, 220, 'Équipe', 'SAD Côte-de-Gaspé', liste=True)
    s.champ(1036, 74, 220, 'Période', '2026-12-01 au 12-07', liste=True)
    tuile(s, 256, 152, 238, 'Demandes à traiter', '7', ('2 urgentes', 'urgente'))
    tuile(s, 510, 152, 238, 'Interventions non assignées', '4')
    tuile(s, 764, 152, 238, 'Anomalies de planification', '3', ('À régler', 'vigilance'))
    tuile(s, 1018, 152, 238, 'Tâches en retard', '5')
    s.annotation(3, 1268, 188)

    s.commentaire('④ Charge de travail par intervenant')
    s.carte(256, 240, 580, 300, 'Charge de travail (heures)')
    colonnes = [(280, 'Intervenant'), (500, 'Planifié'), (584, 'Réalisé'), (668, 'Écart'), (740, 'Direct')]
    for x, titre in colonnes:
        s.texte(x, 300, titre, 13, True, ATTENUE)
    s.ligne(280, 310, 812, 310)
    lignes = [('Julie Tremblay (inf.)', '28,5', '12,0', '−16,5', '22,0'),
              ('Annie Bernard (inf.)', '31,0', '14,5', '−16,5', '25,5'),
              ('Marc Côté (TS)', '18,0', '9,0', '−9,0', '12,0'),
              ('Luc Pelletier (ergo.)', '14,0', '6,0', '−8,0', '11,0'),
              ('Non assignées', '6,0', '—', '—', '5,0')]
    for i, valeurs in enumerate(lignes):
        y = 338 + 36 * i
        for (x, _), valeur in zip(colonnes, valeurs):
            s.texte(x, y, valeur, 14, x == 280 and i == 4, TEXTE)
    s.lien(280, 524, 'Ouvrir le tableau des charges')
    s.annotation(4, 244, 264)

    s.commentaire('⑤ Suivi des interventions : décompte par état (filtres)')
    s.carte(256, 556, 580, 220, 'Interventions de la semaine, par état')
    x = 280
    for libelle, actif in [('Planifiées 42', False), ('Réalisées 18', False), ('Partiellement réalisées 2', False)]:
        x += s.filtre(x, 604, libelle, actif) + 8
    x = 280
    for libelle, actif in [('Non assignées 4', True), ('Reportées 3', False), ('Refusées 1', False),
                           ('Annulées 2', False)]:
        x += s.filtre(x, 660, libelle, actif) + 8
    s.texte(280, 742, 'Filtre « Non assignées » : 4 interventions affichées dans l\'agenda.', 13, False, ATTENUE)
    s.annotation(5, 244, 580)

    s.commentaire('⑥ Anomalies de planification')
    s.carte(852, 240, 404, 352, 'Anomalies de planification (3)')
    anomalies = [('Sans intervenant', 'Gérard Arsenault · jeu. 4 déc. 10:00', 'vigilance'),
                 ('Impossible à placer', 'Rita Cloutier · hors des quarts', 'urgente'),
                 ('Chevauchement', 'Annie Bernard · ven. 5 déc. 13:00', 'vigilance')]
    for i, (raison, detail, etat) in enumerate(anomalies):
        haut = 288 + 88 * i
        s.pastille(876, haut, raison, etat)
        s.texte(876, haut + 46, detail, 13)
        s.bouton(1148, haut + 16, 'Régler')
        s.ligne(876, haut + 80, 1232, haut + 80)
    s.annotation(6, 1268, 264)

    s.commentaire('⑦ Résumé de la file des demandes')
    s.carte(852, 608, 404, 168, 'File des demandes')
    x = 876
    for libelle in ['Urgentes 2', 'Échues 1', 'Incomplètes 3']:
        x += s.filtre(x, 656, libelle) + 8
    s.lien(876, 752, 'Ouvrir la file des demandes')
    s.annotation(7, 1268, 632)
    return s


def e01_telephone():
    s = Schema(390, 844, 'E01 — Ma journée (téléphone, 390 px)',
               'Barre réduite avec boutons « Rechercher » et « Menu »; titre du jour; quatre tuiles en deux '
               'rangées; interventions du jour en cartes empilées, chacune avec l\'heure, l\'usager, le service, '
               'l\'état en mots et la consigne de sécurité; la section des tâches suit, sous les interventions.')
    s.barre_telephone()
    s.annotation(1, 172, 28)
    s.texte(16, 96, 'Ma journée', 24, True)
    s.texte(16, 122, 'Mar. 2 déc. · 5 interventions', 14, False, ATTENUE)
    s.annotation(2, 270, 117)
    tuiles = [('Interventions', '5'), ('Tâches en retard', '1'), ('À décider', '1'), ('Brouillons', '1')]
    for i, (libelle, nombre) in enumerate(tuiles):
        x, y = 16 + 187 * (i % 2), 140 + 84 * (i // 2)
        s.rect(x, y, 171, 72, SURFACE, BORDURE, 12, cadre=f'tuile {libelle}')
        s.texte(x + 16, y + 26, libelle, 13, False, ATTENUE)
        s.texte(x + 16, y + 58, nombre, 24, True)
    s.texte(16, 340, 'Mes interventions du jour', 17, True)
    s.annotation(3, 300, 334)
    cartes = [('08:30–09:15', 'Louise Tremblay', 'Soins de plaie · Visite', ('Réalisée', 'succes'), 'visite à deux'),
              ('10:00–10:45', 'Gérard Arsenault', 'Signes vitaux · Visite', ('Planifiée', 'information'), None),
              ('11:30–12:00', 'Rita Cloutier', 'Suivi de médication · Appel', ('Planifiée', 'information'), None)]
    y = 356
    for heure, usager, service, etat, consigne in cartes:
        h = 112 if consigne else 84
        s.rect(16, y, 358, h, SURFACE, BORDURE, 12, cadre=f'carte {usager}')
        s.texte(32, y + 28, heure, 14, True)
        s.pastille(262, y + 10, etat[0], etat[1], 96)
        s.texte(32, y + 52, usager, 15, True, ACCENT)
        s.texte(32, y + 74, service, 13, False, ATTENUE)
        if consigne:
            s.pastille(32, y + 82, f'⚠ Attention : {consigne}', 'vigilance')
        y += h + 12
    s.texte(16, y + 30, 'Mes tâches (3)', 17, True)
    s.texte(16, y + 56, 'Réévaluer le risque de chute', 14, True, ACCENT)
    s.pastille(16, y + 68, 'En retard', 'urgente', 88)
    s.lien(16, y + 128, 'Toutes mes tâches')
    return s


def e02_file():
    s = Schema(1280, 800, 'E02 — File des demandes (portable, 1280 px)',
               'Rail « Demandes » actif; titre « Demandes de services » et bouton « Recevoir une demande »; '
               'trois vues en onglets : file de travail, listes d\'attente, orientations à traiter; catégories de '
               'la file en boutons bascule avec leur nombre; filtres service et territoire; tableau des demandes '
               'rangées par priorité, échéance et réception, chaque état écrit en mots; bouton « Afficher plus de '
               'demandes ».')
    s.barre_superieure('Nadia Bélanger')
    s.rail('Demandes')
    s.texte(256, 96, 'Demandes de services', 24, True)
    s.texte(256, 124, 'Nouvelles, urgentes, incomplètes, assignées, en attente et échues. Ouvrez une demande '
                      'pour la traiter.', 14, False, ATTENUE)
    s.bouton(1060, 76, 'Recevoir une demande', True, 196)
    s.commentaire('③ Vues de la page')
    vues = [('File de travail', True), ('Listes d\'attente', False), ('Orientations à traiter (2)', False)]
    x = 268
    for nom, actif in vues:
        largeur_onglet = round(len(nom) * 8.68 + 24)
        s.rect(x - 12, 144, largeur_onglet, 44, 'none', cadre=f'vue {nom}')
        s.texte(x, 172, nom, 14, actif, '#094c57' if actif else TEXTE)
        if actif:
            s.rect(x - 12, 184, largeur_onglet, 4, ACCENT)
        x += largeur_onglet + 8
    s.ligne(256, 188, 1256, 188)
    s.annotation(3, 1268, 166)
    s.commentaire('④ Catégories et filtres')
    x = 256
    for libelle, actif in [('Toutes (24)', False), ('Nouvelles (5)', False), ('Urgentes (2)', True),
                           ('Incomplètes (3)', False), ('Assignées (11)', False), ('En attente (4)', False),
                           ('Échues (1)', False)]:
        x += s.filtre(x, 204, libelle, actif) + 8
    s.champ(256, 272, 260, 'Service', 'Tous les services', liste=True)
    s.champ(532, 272, 260, 'Territoire', 'Tous les territoires', liste=True)
    s.texte(808, 316, '2 demandes urgentes, rangées par priorité puis échéance.', 13, False, ATTENUE)
    s.annotation(4, 1268, 226)
    s.commentaire('⑤ Tableau des demandes')
    s.carte(256, 340, 1000, 384)
    colonnes = [(280, 'Priorité'), (400, 'Usager'), (572, 'Service demandé'), (744, 'Reçue le'),
                (852, 'Échéance'), (956, 'État'), (1112, 'Assignation')]
    for xc, titre in colonnes:
        s.texte(xc, 372, titre, 13, True, ATTENUE)
    s.ligne(280, 384, 1232, 384)
    demandes = [
        (('Urgente · 1', 'critique'), 'Gérard Arsenault', 'Soins infirmiers', '2026-12-01', '2026-12-02',
         ('Reçue', 'information'), 'Non assignée'),
        (('Urgente · 1', 'critique'), 'Rita Cloutier', 'Aide à domicile', '2026-11-30', '2026-12-01 (échue)',
         ('Incomplète', 'vigilance'), 'Non assignée'),
        (('Priorité 2', None), 'Jean-Guy Synnott', 'Ergothérapie', '2026-11-28', '2026-12-12',
         ('Prise en charge', 'succes'), 'Luc Pelletier'),
        (('Priorité 2', None), 'Yvette Poirier', 'Soins infirmiers', '2026-11-27', '2026-12-10',
         ('Prise en charge', 'succes'), 'Julie Tremblay'),
        (('Priorité 3', None), 'Marcel Huet', 'Service social', '2026-11-25', 'Aucune',
         ('Suspendue', 'vigilance'), 'Marc Côté'),
    ]
    for i, (priorite, usager, service, recue, echeance, etat, assignation) in enumerate(demandes):
        haut = 392 + 56 * i
        s.rect(272, haut, 968, 56, 'none', cadre=f'demande {usager}')
        if priorite[1]:
            s.pastille(280, haut + 16, priorite[0], priorite[1], 104)
        else:
            s.texte(280, haut + 34, priorite[0], 14)
        s.texte(400, haut + 34, usager, 14, True, ACCENT)
        s.texte(572, haut + 34, service, 14)
        s.texte(744, haut + 34, recue, 14)
        s.texte(852, haut + 34, echeance.replace(' (échue)', ''), 14, '(échue)' in echeance,
                '#a3162a' if '(échue)' in echeance else TEXTE)
        if '(échue)' in echeance:
            s.texte(852, haut + 50, 'échue', 12, True, '#a3162a')
        s.pastille(956, haut + 16, etat[0], etat[1])
        s.texte(1112, haut + 34, assignation, 14, False, ATTENUE if assignation == 'Non assignée' else TEXTE)
        s.ligne(280, haut + 56, 1232, haut + 56)
    s.texte(280, 698, 'Incomplète : rapport médical manquant (Rita Cloutier).', 13, False, ATTENUE)
    s.annotation(5, 1268, 362)
    s.bouton(256, 740, 'Afficher plus de demandes', False, 240)
    s.texte(512, 768, '5 demandes affichées sur 24.', 13, False, ATTENUE)
    return s


def e02_telephone():
    s = Schema(390, 844, 'E02 — File des demandes (téléphone, 390 px)',
               'Barre réduite; titre et bouton pleine largeur « Recevoir une demande »; la vue et la catégorie '
               'deviennent deux listes déroulantes nommées; chaque demande est une carte avec sa priorité, '
               'l\'usager, le service, l\'échéance et l\'état en mots.')
    s.barre_telephone()
    s.texte(16, 96, 'Demandes de services', 24, True)
    s.bouton(16, 112, 'Recevoir une demande', True, 358)
    s.champ(16, 184, 358, 'Vue', 'File de travail', liste=True)
    s.champ(16, 256, 358, 'Catégorie', 'Urgentes (2)', liste=True)
    s.annotation(1, 360, 184)
    cartes = [(('Urgente · 1', 'critique'), 'Gérard Arsenault', 'Soins infirmiers',
               'Reçue le 2026-12-01 · échéance 2026-12-02', ('Reçue', 'information'), 'Non assignée'),
              (('Urgente · 1', 'critique'), 'Rita Cloutier', 'Aide à domicile',
               'Reçue le 2026-11-30 · échue le 2026-12-01', ('Incomplète', 'vigilance'), 'Non assignée')]
    y = 332
    for priorite, usager, service, dates, etat, assignation in cartes:
        s.rect(16, y, 358, 156, SURFACE, BORDURE, 12, cadre=f'carte {usager}')
        s.pastille(32, y + 16, priorite[0], priorite[1], 104)
        s.pastille(244, y + 16, etat[0], etat[1], 114)
        s.texte(32, y + 70, usager, 15, True, ACCENT)
        s.texte(32, y + 94, service, 14)
        s.texte(32, y + 118, dates, 13, False, ATTENUE)
        s.texte(32, y + 142, assignation, 13, False, ATTENUE)
        y += 168
    s.annotation(2, 360, 332)
    s.texte(16, y + 20, 'Les 2 demandes urgentes sont affichées.', 13, False, ATTENUE)
    return s


def e03_demande():
    s = Schema(1280, 800, 'E03 — Demande : détail, orientation et priorité (portable, 1280 px)',
               'Fil d\'Ariane vers la file; titre « Demande — Gérard Arsenault » et état en mots; barre « Traiter '
               'la demande » avec les gestes permis; carte de la demande; jalons et délais; panneau d\'assignation '
               'ouvert dans le flux de la page; orientations avec leur réponse; historique de la demande.')
    s.barre_superieure('Nadia Bélanger')
    s.rail('Demandes')
    s.fil('Demandes de services  ›  Gérard Arsenault — Soins infirmiers')
    s.texte(256, 120, 'Demande — Gérard Arsenault', 24, True)
    x = 680
    for libelle, etat in [('Urgente · priorité 1', 'critique'), ('Reçue', 'information'),
                          ('Non assignée', 'vigilance')]:
        x += s.pastille(x, 102, libelle, etat) + 8
    s.commentaire('③ Traiter la demande')
    s.texte(256, 160, 'Traiter la demande', 13, True, ATTENUE)
    x = 256
    for libelle, principal in [('Prendre en charge', True), ('Assigner', False), ('Changer la priorité', False),
                               ('Orienter', False), ('Inscrire en liste d\'attente', False),
                               ('Autres gestes ▾', False)]:
        x += s.bouton(x, 172, libelle, principal, taille=13) + 8
    s.annotation(3, 1268, 194)
    s.commentaire('④ La demande')
    s.carte(256, 232, 580, 300, 'La demande')
    champs = [('Service', 'Soins infirmiers'), ('Priorité', '1 (urgente)'),
              ('Provenance', 'Hôpital de Gaspé — congé'), ('Programme', 'SAPA'),
              ('Territoire', 'RLS de la Côte-de-Gaspé'), ('Équipe', 'SAD Côte-de-Gaspé'),
              ('Intervenant', 'Non assignée'), ('Échéance', '2026-12-02')]
    for i, (nom, valeur) in enumerate(champs):
        y = 296 + 26 * i
        s.texte(280, y, nom, 13, True, ATTENUE)
        s.texte(416, y, valeur, 14)
    s.texte(280, 508, 'Éléments manquants : aucun, la demande est complète.', 13, False, ATTENUE)
    s.annotation(4, 244, 256)
    s.commentaire('⑤ Jalons et délais')
    s.carte(256, 548, 580, 228, 'Jalons et délais')
    jalons = [('Réception', '2026-12-01 09:12', 'jour 0'), ('Première assignation', 'en attente', '1 j écoulé'),
              ('Première intervention', 'en attente', '—'), ('Prise en charge', 'en attente', '—')]
    for i, (nom, quand, delai) in enumerate(jalons):
        y = 620 + 30 * i
        s.texte(280, y, nom, 14, True)
        s.texte(480, y, quand, 14, False, TEXTE if i == 0 else ATTENUE)
        s.texte(680, y, delai, 14, False, ATTENUE)
    s.texte(280, 752, 'Délai écoulé depuis la réception : 1 jour.', 13, False, ATTENUE)
    s.annotation(5, 244, 572)
    s.commentaire('⑥ Panneau « Assigner » ouvert dans le flux')
    s.carte(852, 232, 404, 228, 'Assigner')
    s.champ(876, 288, 356, 'Intervenant de l\'équipe', 'Julie Tremblay (inf.)', liste=True)
    s.texte(876, 364, 'Motif : facultatif pour cette transition.', 13, False, ATTENUE)
    s.bouton(876, 392, 'Confirmer', True, 120)
    s.bouton(1004, 392, 'Annuler', False, 100)
    s.annotation(6, 1268, 256)
    s.commentaire('⑦ Orientations')
    s.carte(852, 476, 404, 140, 'Orientations (1)')
    s.pastille(876, 524, 'Proposée — vers EÉSAD de la Côte', 'accent')
    s.texte(876, 572, 'Par N. Bélanger, le 2026-12-01 : hygiène', 13, False, ATTENUE)
    s.lien(876, 600, 'Commenter')
    s.lien(980, 600, 'Retirer')
    s.annotation(7, 1268, 500)
    s.commentaire('⑧ Historique de la demande')
    s.carte(852, 632, 404, 144, 'Historique de la demande')
    s.texte(876, 692, '2026-12-01 09:12 · Réception · N. Bélanger', 13)
    s.texte(876, 716, '2026-12-01 09:20 · Orientation · N. Bélanger', 13)
    s.lien(876, 756, 'Voir tout l\'historique')
    s.annotation(8, 1268, 656)
    return s


def e04_recherche():
    s = Schema(1280, 800, 'E04 — Recherche et inscription d\'usager (portable, 1280 px)',
               'Rail « Usagers » actif; titre « Usagers » avec « Nouvelle fiche » et « Chercher à l\'index '
               'patient »; recherche détaillée à sept critères; usagers trouvés avec NAM masqué et numéro de '
               'dossier; volet de l\'index patient maître avec la comparaison champ par champ avant le '
               'rapatriement; doublons à décider.')
    s.barre_superieure('Nadia Bélanger')
    s.rail('Usagers')
    s.texte(256, 96, 'Usagers', 24, True)
    s.texte(256, 124, 'Cherchez avant d\'inscrire : la recherche couvre le registre et l\'index patient maître.',
            14, False, ATTENUE)
    s.bouton(836, 76, 'Chercher à l\'index patient')
    s.bouton(1102, 76, 'Nouvelle fiche', True)
    s.commentaire('③ Recherche détaillée')
    s.carte(256, 144, 1000, 200)
    s.texte(280, 176, 'Recherche détaillée', 17, True)
    criteres = [('Nom', 'Tremblay', False), ('Prénom', '', False), ('Date de naissance', 'AAAA-MM-JJ', True),
                ('Numéro d\'assurance maladie', '', False), ('Numéro de dossier', '', False),
                ('Adresse', 'Gaspé', False), ('Identifiant source', 'I-CLSC, IPM…', True)]
    for i, (nom, valeur, indice) in enumerate(criteres):
        x, y = 280 + 240 * (i % 4), 204 + 72 * (i // 4)
        s.champ(x, y, 224, nom, valeur, indice=indice)
    s.bouton(1000, 284, 'Rechercher', True, 112)
    s.bouton(1120, 284, 'Effacer', False, 112)
    s.annotation(3, 1268, 168)
    s.commentaire('④ Usagers trouvés')
    s.carte(256, 360, 580, 416, 'Usagers trouvés (3)')
    trouves = [('Tremblay, Louise', 'TREL •••• 1216 · née le 1944-03-12', 'Dossier 004512 · Gaspé'),
               ('Tremblay, Gilles', 'TREG •••• 0807 · né le 1951-07-08', 'Dossier 006231 · Gaspé'),
               ('Tremblay, Lise', 'TREL •••• 5522 · née le 1960-11-02', 'Sans numéro de dossier · Gaspé')]
    for i, (nom, identite, dossier) in enumerate(trouves):
        haut = 400 + 88 * i
        s.rect(272, haut, 548, 80, 'none', cadre=f'trouvé {nom}')
        s.texte(280, haut + 26, nom, 15, True, ACCENT)
        s.texte(280, haut + 50, identite, 13, False, ATTENUE)
        s.texte(280, haut + 70, dossier, 13, False, ATTENUE)
        s.bouton(676, haut + 18, 'Ouvrir', False, 136)
        s.ligne(280, haut + 84, 812, haut + 84)
    s.texte(280, 692, '3 usager(s) trouvé(s). Personne ne correspond ?', 13, False, ATTENUE)
    s.lien(280, 740, 'Chercher à l\'index patient')
    s.annotation(4, 244, 384)
    s.commentaire('⑤ Index patient maître et rapprochement')
    s.carte(852, 360, 404, 288, 'Index patient maître')
    s.texte(876, 416, 'Tremblay, Louise · née le 1944-03-12', 14, True)
    s.pastille(876, 428, 'Écarts à arbitrer', 'vigilance')
    s.texte(876, 488, 'Champ', 13, True, ATTENUE)
    s.texte(980, 488, 'Dossier clinique', 13, True, ATTENUE)
    s.texte(1124, 488, 'Fiche locale', 13, True, ATTENUE)
    s.texte(876, 516, 'Téléphone', 13)
    s.texte(980, 516, '418 555-0142', 13)
    s.texte(1124, 516, '418 555-0199', 13)
    s.texte(876, 540, 'Adresse', 13)
    s.texte(980, 540, '12 rue des Érables', 13)
    s.texte(1124, 540, '12, des Érables', 13)
    s.bouton(876, 580, 'Rapatrier et écraser', True)
    s.bouton(1090, 580, 'Renoncer')
    s.annotation(5, 1268, 384)
    s.commentaire('⑥ Doublons à décider')
    s.carte(852, 664, 404, 112, 'Doublons d\'usagers (1)')
    s.texte(876, 724, 'Tremblay, Lise et Tremblay, Lyse', 13)
    s.bouton(1132, 708, 'Examiner', False, 100)
    s.annotation(6, 1268, 688)
    return s


ECRANS = {
    'E01-ma-journee.svg': e01_ma_journee,
    'E01-ma-journee-390.svg': e01_telephone,
    'E01b-tableau-de-coordination.svg': e01_coordination,
    'E02-file-des-demandes.svg': e02_file,
    'E02-file-des-demandes-390.svg': e02_telephone,
    'E03-demande.svg': e03_demande,
    'E04-recherche-et-inscription.svg': e04_recherche,
}
