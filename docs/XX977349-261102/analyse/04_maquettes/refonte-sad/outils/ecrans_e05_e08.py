"""Schémas E05 (onglet Fiche, téléphone) à E08 : espace usager — fiche, chronologie, documents, santé, formulaires
et notes, plans. Le bandeau et les onglets sont ceux du schéma de référence E05-espace-usager.svg."""
from schema import (ACCENT, ACCENT_DOUX, ATTENUE, BORDURE, BORDURE_FORTE, ETATS, SURFACE, TEXTE, Schema)


def espace_usager(titre, description, onglet, fil):
    s = Schema(1280, 800, titre, description)
    s.barre_superieure('Julie Tremblay')
    s.rail('Usagers')
    s.fil(f'Usagers  ›  Louise Tremblay  ›  {fil}')
    s.bandeau_usager()
    s.onglets(onglet)
    return s


def paire(s, x, y, etiquette, valeur, decalage=220):
    s.texte(x, y, etiquette, 13, True, ATTENUE)
    s.texte(x + decalage, y, valeur, 14)


def e05_fiche():
    s = espace_usager('E05 — Espace usager, onglet Fiche (portable, 1280 px)',
                      'Bandeau d\'identité et onglets de l\'espace usager, « Fiche » actif; identité et '
                      'coordonnées avec « Modifier la fiche »; personnes-ressources, lieu de prestation et '
                      'identifiants sources; consignes de sécurité avec auteur et période; milieu de vie déclaré; '
                      'heures autorisées en allocation directe (CES/AAD); dernière évaluation du RSIPA avec sa '
                      'provenance.', 'Fiche', 'Fiche')
    s.commentaire('⑤ Identité et coordonnées')
    s.carte(256, 272, 490, 248, 'Identité et coordonnées')
    s.bouton(542, 280, 'Modifier la fiche', False, 180)
    valeurs = [('Numéro d\'assurance maladie', 'TREL 4403 1216'), ('Date de naissance', '1944-03-12'),
               ('Téléphone', '418 555-0142'), ('Courriel', 'Non indiqué'), ('Numéro de dossier', '004512'),
               ('Langue de communication', 'Français'), ('Préférences', 'Visites en matinée'),
               ('Origine de la fiche', 'Index patient maître')]
    for i, (etiquette, valeur) in enumerate(valeurs):
        paire(s, 280, 348 + 22 * i, etiquette, valeur)
    s.annotation(5, 244, 296)
    s.commentaire('⑥ Personnes-ressources, adresses, identifiants sources')
    s.carte(256, 536, 490, 240, 'Personnes-ressources')
    s.texte(280, 596, 'Chantal Tremblay · fille · proche aidante', 14)
    s.texte(280, 616, '418 555-0187', 13, False, ATTENUE)
    s.texte(280, 652, 'Lieu de prestation des services', 14, True)
    s.texte(280, 674, '12 rue des Érables, Gaspé (Québec) G4X 1A1', 13)
    s.texte(280, 694, 'Accès : porte arrière, sonnette hors d\'usage', 13, False, ATTENUE)
    s.texte(280, 726, 'Identifiants sources', 14, True)
    s.texte(280, 748, 'I-CLSC 7781234 · IPM 0045-221', 13)
    s.lien(530, 748, 'Historique de la fiche')
    s.annotation(6, 244, 560)
    s.commentaire('⑦ Consignes de sécurité')
    s.carte(766, 272, 490, 136, 'Consignes de sécurité')
    s.bouton(1026, 280, 'Ajouter une consigne', False, 206)
    s.texte(790, 352, 'Intervention à deux · chien à attacher', 14, True)
    s.lien(1176, 352, 'Retirer')
    s.texte(790, 378, 'Du 2026-10-01 · consignée par M. Côté (TS)', 13, False, ATTENUE)
    s.annotation(7, 1268, 296)
    s.commentaire('⑧ Milieu de vie')
    s.carte(766, 424, 490, 104, 'Milieu de vie')
    s.bouton(983, 432, 'Déclarer un milieu de vie', False, 249)
    s.texte(790, 496, 'Domicile · 12 rue des Érables, Gaspé', 14)
    s.texte(790, 518, 'Depuis le 2019-05-01 · En vigueur', 13, False, ATTENUE)
    s.annotation(8, 1268, 448)
    s.commentaire('⑨ Heures autorisées en allocation directe (CES/AAD)')
    s.carte(766, 544, 490, 128)
    s.texte(790, 574, 'Heures autorisées en allocation directe (CES/AAD)', 14, True)
    s.texte(790, 602, '12 h par semaine · Aide à domicile', 14)
    s.pastille(1136, 586, 'En vigueur', 'succes', 96)
    s.texte(790, 624, 'Du 2026-09-01 au 2027-08-31 · Décision du 2026-08-25', 13, False, ATTENUE)
    s.lien(790, 656, 'Remplacer')
    s.lien(900, 656, 'Historique des heures autorisées')
    s.annotation(9, 1268, 568)
    s.commentaire('⑩ Évaluations du RSIPA (lecture)')
    s.carte(766, 688, 490, 88, 'Évaluations du RSIPA')
    s.texte(790, 744, 'OEMC du 2026-11-28 · profil ISO-SMAF 4 · SMAF −32', 14)
    s.texte(790, 766, 'Provenance : RSIPA, fichier du 2026-11-28, ligne 7', 13, False, ATTENUE)
    s.annotation(10, 1268, 712)
    return s


def e05_telephone():
    s = Schema(390, 844, 'E05 — Espace usager, Aperçu (téléphone, 390 px)',
               'Barre réduite; bandeau d\'identité empilé : nom, âge, NAM masqué, programme et milieu de vie, '
               'consigne de sécurité sur deux lignes, allergie; boutons « Nouvelle note » et « Planifier »; liste '
               'déroulante « Section du dossier » à la place des onglets; cartes de l\'aperçu empilées.')
    s.barre_telephone()
    s.commentaire('③ Bandeau empilé')
    s.rect(16, 72, 358, 264, SURFACE, BORDURE, 12, cadre='bandeau')
    s.texte(32, 106, 'Louise Tremblay', 24, True)
    s.texte(32, 132, '82 ans · NAM TREL •••• 1216', 14, False, ATTENUE)
    s.texte(32, 154, 'SAPA · Domicile, Gaspé', 14, False, ATTENUE)
    fond, encre = ETATS['vigilance']
    s.rect(32, 168, 326, 52, fond, encre, 6, cadre='consigne')
    s.texte(44, 188, '⚠ Consigne : visite à deux —', 13, True, encre)
    s.texte(44, 208, 'chien à attacher avant l\'arrivée', 13, True, encre)
    s.encadre(32, 228, 326, 'Allergie : pénicilline (grave)', 'critique')
    s.bouton(32, 272, 'Nouvelle note', True, 159)
    s.bouton(199, 272, 'Planifier', False, 159)
    s.annotation(3, 352, 96)
    s.commentaire('④ Section du dossier')
    s.champ(16, 360, 358, 'Section du dossier', 'Aperçu', liste=True)
    s.annotation(4, 360, 354)
    s.commentaire('⑤ Cartes de l\'aperçu, empilées')
    s.carte(16, 428, 358, 196, 'Prochaines interventions')
    s.texte(40, 488, 'Mar. 2 déc. · 09:30–10:15', 14, True)
    s.texte(40, 508, 'Soins de plaie · J. Tremblay', 13, False, ATTENUE)
    s.texte(40, 540, 'Jeu. 4 déc. · 14:00–15:00', 14, True)
    s.texte(40, 560, 'Aide à l\'hygiène · EÉSAD de la Côte', 13, False, ATTENUE)
    s.lien(40, 604, 'Voir l\'agenda de l\'usager')
    s.annotation(5, 352, 452)
    s.carte(16, 640, 358, 152, 'Plans en vigueur')
    s.texte(40, 700, 'PTI — soins de plaie · version 2', 14)
    s.pastille(40, 712, 'Signé et approuvé', 'succes')
    s.lien(40, 776, 'Ouvrir les plans')
    return s


def e06_chronologie():
    s = espace_usager('E06 — Espace usager, onglet Chronologie (portable, 1280 px)',
                      'Bandeau et onglets, « Chronologie » actif; volet de filtres (texte cherché, période, '
                      'service, acte réalisé) avec « Appliquer les filtres »; éléments du dossier du plus récent '
                      'au plus ancien : note d\'évolution avec addenda et rectification, note tardive en mots, '
                      'version de plan, fiche de formulaire préremplie, demande; « Afficher plus ».',
                      'Chronologie', 'Chronologie')
    s.commentaire('⑤ Filtres')
    s.carte(256, 272, 280, 504, 'Filtres (2 actifs)')
    champs = [('Texte cherché', 'plaie', False), ('Du (jour compris)', '2026-11-01', False),
              ('Au (jour compris)', 'AAAA-MM-JJ', True), ('Service', 'Soins infirmiers', False),
              ('Acte réalisé', 'Tous les actes', False)]
    for i, (etiquette, valeur, indice) in enumerate(champs):
        s.champ(280, 332 + 72 * i, 232, etiquette, valeur, liste=etiquette in ('Service', 'Acte réalisé'),
                indice=indice)
    s.bouton(280, 684, 'Appliquer les filtres', True, 232)
    s.lien(280, 760, 'Effacer les filtres')
    s.annotation(5, 244, 296)
    s.commentaire('⑥ Éléments de la chronologie')
    s.carte(552, 272, 704, 504, 'Chronologie du dossier')
    s.texte(840, 304, '18 éléments · 2 filtres actifs', 13, False, ATTENUE)
    s.annotation(6, 1268, 296)
    s.texte(576, 352, '2026-12-01 10:42 · Note d\'évolution · J. Tremblay (inf.)', 14, True)
    s.texte(576, 376, 'Plaie en voie de cicatrisation, pansement refait. Douleur 2 sur 10.', 13)
    s.lien(576, 408, 'Ajouter un addenda')
    s.lien(740, 408, 'Rectifier')
    s.lien(836, 408, 'Signature')
    s.ligne(576, 424, 1232, 424)
    s.texte(576, 452, '2026-11-30 · Note d\'intervention · A. Bernard', 14, True)
    s.pastille(1000, 436, 'Note tardive', 'vigilance')
    s.pastille(1124, 436, 'Rectifiée', 'information', 96)
    s.texte(576, 476, 'Motif : dose transcrite en erreur. L\'originale reste lisible.', 13, False, ATTENUE)
    s.texte(576, 500, 'Addenda du 2026-12-01 · A. Bernard : pansement changé à 16 h.', 13)
    s.ligne(576, 516, 1232, 516)
    s.texte(576, 544, '2026-11-30 · PTI — soins de plaie, version 2 · A. Bernard', 14, True)
    s.texte(576, 568, '2 éléments ajoutés, 1 modifié · en vigueur', 13, False, ATTENUE)
    s.ligne(576, 584, 1232, 584)
    s.texte(576, 612, '2026-11-28 · Évaluation du risque de chute (version 3)', 14, True)
    s.texte(576, 636, 'Prérempli depuis : fiche de l\'usager, dossier de santé', 13, False, ATTENUE)
    s.ligne(576, 652, 1232, 652)
    s.texte(576, 680, '2026-11-26 · Demande — Soins infirmiers · prise en charge', 14, True)
    s.texte(576, 704, 'Service : soins infirmiers · équipe SAD Côte-de-Gaspé', 13, False, ATTENUE)
    s.bouton(576, 720, 'Afficher plus', False, 140)
    s.texte(732, 748, '5 éléments affichés sur 18.', 13, False, ATTENUE)
    return s


def e06_documents():
    s = espace_usager('E06 — Espace usager, onglet Documents (portable, 1280 px)',
                      'Bandeau et onglets, « Documents » actif; pièces jointes au dossier avec type, fichier, '
                      'taille, auteur, état « Non analysée » ou « Retirée » en mots, boutons « Télécharger » et '
                      '« Retirer »; formulaire « Joindre une pièce au dossier » ouvert; carte « Exporter le '
                      'dossier » avec le contenu de l\'archive.', 'Documents', 'Documents')
    s.commentaire('⑤ Pièces jointes au dossier')
    s.carte(256, 272, 580, 504, 'Pièces jointes au dossier (3)')
    pieces = [('Photo de la plaie', 'Photo · plaie.jpg · 1,8 Mo', 'Déposée par J. Tremblay le 2026-12-01',
               None, True),
              ('Rapport médical de congé', 'Document · conge.pdf · 240 Ko', 'Déposée par N. Bélanger le 2026-12-01',
               ('Non analysée', 'vigilance'), True),
              ('Ancienne ordonnance', 'Document · ordonnance.pdf · 96 Ko', 'Retirée par A. Bernard : doublon',
               ('Retirée', 'information'), False)]
    for i, (titre, fichier, auteur, etat, actions) in enumerate(pieces):
        haut = 320 + 96 * i
        s.texte(280, haut + 24, titre, 14, True)
        if etat:
            s.pastille(280 + round(len(titre) * 8.68) + 12, haut + 8, etat[0], etat[1])
        s.texte(280, haut + 48, fichier, 13, False, ATTENUE)
        s.texte(280, haut + 70, auteur, 13, False, ATTENUE)
        if actions:
            s.bouton(584, haut + 30, 'Télécharger', False, 128)
            s.bouton(720, haut + 30, 'Retirer', False, 92)
        s.ligne(280, haut + 88, 812, haut + 88)
    s.texte(280, 636, 'Chaque pièce passe l\'antivirus à la réception;', 13, False, ATTENUE)
    s.texte(280, 656, 'les formats et la taille dépendent du type de pièce.', 13, False, ATTENUE)
    s.annotation(5, 244, 296)
    s.commentaire('⑥ Joindre une pièce au dossier (formulaire ouvert)')
    s.carte(852, 272, 404, 328, 'Joindre une pièce au dossier')
    s.champ(876, 328, 356, 'Type de pièce', 'Photo (JPEG, PNG · 10 Mo au plus)', liste=True)
    s.champ(876, 400, 356, 'Titre de la pièce', 'Plaie, 2 décembre', indice=False)
    s.texte(876, 472, 'Fichier à joindre', 13, True)
    s.bouton(876, 480, 'Choisir un fichier', False, 180)
    s.texte(1068, 508, 'plaie-2.jpg', 13, False, ATTENUE)
    s.bouton(876, 540, 'Joindre au dossier', True, 180)
    s.bouton(1064, 540, 'Annuler', False, 100)
    s.annotation(6, 1268, 296)
    s.commentaire('⑦ Export du dossier')
    s.carte(852, 616, 404, 160, 'Export du dossier')
    s.texte(876, 672, 'Archive ZIP : dossier.pdf, une rubrique', 13)
    s.texte(876, 692, 'par fichier JSON et manifeste d\'empreintes.', 13)
    s.bouton(876, 712, 'Exporter le dossier', True, 196)
    s.annotation(7, 1268, 640)
    return s


def e07_sante():
    s = espace_usager('E07 — Espace usager, onglet Santé (portable, 1280 px)',
                      'Bandeau et onglets, « Santé » actif; liens vers les volets du dossier de santé; problèmes '
                      'de santé actifs; allergies et intolérances; médication en SAD : administrations prévues, '
                      'données ou non données avec leur motif, et suivi infirmier de l\'adhésion avec écart, '
                      'intervention et tâche de suivi.', 'Santé', 'Santé')
    s.commentaire('⑤ Volets du dossier de santé (liens d\'ancrage)')
    s.texte(256, 278, 'Volets du dossier de santé', 13, True, ATTENUE)
    x = 256
    for libelle, actif in [('Problèmes (2)', False), ('Allergies (1)', False), ('Profil médicamenteux (3)', False),
                           ('Consultations', False), ('Mesures', False), ('Médication en SAD', True)]:
        x += s.filtre(x, 286, libelle, actif) + 8
    s.annotation(5, 1268, 308)
    s.commentaire('⑥ Problèmes de santé')
    s.carte(256, 344, 490, 200, 'Problèmes de santé')
    s.bouton(508, 352, 'Consigner un problème', False, 214)
    s.texte(280, 420, 'Ulcère veineux de la jambe gauche', 14, True)
    s.texte(280, 442, 'Actif · constaté le 2026-10-14 · consigné par J. Tremblay', 13, False, ATTENUE)
    s.texte(280, 470, 'Diabète de type 2', 14, True)
    s.texte(280, 492, 'Actif · constaté le 2012-05-03 · consigné par Dr Roy', 13, False, ATTENUE)
    s.lien(280, 526, 'Résoudre')
    s.lien(372, 526, 'Signaler une erreur')
    s.annotation(6, 244, 368)
    s.commentaire('⑦ Allergies et intolérances')
    s.carte(256, 560, 490, 216, 'Allergies et intolérances')
    s.texte(280, 624, 'Pénicilline · médicament', 14, True)
    s.pastille(500, 608, 'Criticité élevée', 'critique')
    s.texte(280, 648, 'Réaction : urticaire · déclarée le 2019-02-11', 13, False, ATTENUE)
    s.texte(280, 678, 'Une réaction observée au suivi s\'ajoute ici', 13, False, ATTENUE)
    s.texte(280, 698, 'sans écraser l\'allergie connue.', 13, False, ATTENUE)
    s.bouton(280, 716, 'Consigner une allergie', False, 223)
    s.annotation(7, 244, 584)
    s.commentaire('⑧ Médication en SAD : administrations et suivi infirmier')
    s.carte(766, 344, 490, 432, 'Médication en SAD')
    s.texte(790, 398, 'Administrations et suivi infirmier', 13, False, ATTENUE)
    s.texte(790, 428, 'Administrations', 14, True)
    s.texte(790, 456, 'Metformine 500 mg · prévue à 08:00', 14)
    s.pastille(790, 466, 'À faire', 'vigilance', 72)
    s.bouton(1112, 436, 'Documenter', False, 120)
    s.texte(790, 518, 'Apixaban 5 mg — orale · 08:10', 14)
    s.pastille(1040, 502, 'Donnée', 'succes', 76)
    s.texte(790, 540, 'Consignée par J. Tremblay le 2026-12-02', 13, False, ATTENUE)
    s.texte(790, 570, 'Furosémide 20 mg · prévue à 08:00', 14)
    s.pastille(1072, 554, 'Non donnée', 'urgente')
    s.texte(790, 592, 'Motif : usagère absente au passage', 13, False, ATTENUE)
    s.ligne(790, 606, 1232, 606)
    s.texte(790, 632, 'Suivi infirmier de la médication', 14, True)
    s.texte(790, 656, 'Observé le 2026-12-01 · Adhésion : oublis', 14)
    s.pastille(1144, 640, 'Écart', 'urgente', 64)
    s.texte(790, 678, 'Intervention : pilulier hebdomadaire. Tâche de suivi ouverte.', 13, False, ATTENUE)
    s.bouton(790, 716, 'Consigner une administration', True, 258, taille=13)
    s.bouton(1054, 716, 'Consigner un suivi', False, 177, taille=13)
    s.annotation(8, 1268, 368)
    return s


def e07_formulaires_et_notes():
    s = espace_usager('E07 — Espace usager, onglet Formulaires : notes et formulaires (portable, 1280 px)',
                      'Bandeau et onglets, « Formulaires » actif; rédaction d\'une nouvelle note ouverte : contexte, '
                      'gabarit, nature, service, durée, texte, brouillon enregistré automatiquement et annoncé, '
                      '« Inscrire la note »; mes brouillons; formulaires cliniques : saisie en cours à reprendre, '
                      'formulaire à remplir, fiches remplies avec leur provenance, correction et signature.',
                      'Formulaires', 'Formulaires')
    s.commentaire('⑤ Nouvelle note (formulaire ouvert)')
    s.carte(256, 272, 490, 504, 'Nouvelle note')
    s.champ(280, 336, 214, 'Contexte d\'intervention', 'Visite à domicile', liste=True)
    s.champ(508, 336, 214, 'Gabarit', 'Soins de plaie', liste=True)
    s.champ(280, 412, 140, 'Nature', 'Évolution', liste=True)
    s.champ(432, 412, 180, 'Service', 'Soins infirmiers', liste=True)
    s.champ(624, 412, 98, 'Durée (min)', '45')
    s.texte(280, 488, 'Ce qui a été fait', 13, True)
    s.rect(280, 496, 442, 112, SURFACE, BORDURE_FORTE, 8, cadre='texte de la note')
    s.texte(292, 522, 'Plaie nettoyée au salin, pansement hydrocolloïde', 14)
    s.texte(292, 544, 'refait. Pourtour sans rougeur. Douleur 2 sur 10.', 14)
    s.texte(280, 632, 'Brouillon enregistré à 10:42.', 13, False, ATTENUE)
    s.bouton(280, 648, 'Inscrire la note', True, 171)
    s.bouton(459, 648, 'Enregistrer le brouillon', False, 232)
    s.lien(280, 740, 'Supprimer le brouillon')
    s.annotation(5, 244, 296)
    s.commentaire('⑥ Mes brouillons')
    s.carte(766, 272, 490, 128, 'Mes brouillons (1)')
    s.texte(790, 344, 'Suivi de médication — enregistré le 2026-12-01 16:42', 13)
    s.bouton(790, 352, 'Reprendre', False, 112)
    s.annotation(6, 1268, 296)
    s.commentaire('⑦ Formulaires cliniques')
    s.carte(766, 416, 490, 360, 'Formulaires cliniques')
    s.texte(790, 476, 'Saisies en cours', 14, True)
    s.texte(790, 500, 'Évaluation du risque de chute (version 3)', 14)
    s.bouton(1120, 476, 'Reprendre', False, 112)
    s.champ(790, 548, 300, 'Formulaire à remplir', 'Grille de Braden', liste=True)
    s.bouton(1100, 556, 'Ouvrir', True, 132)
    s.texte(790, 636, 'Fiches remplies', 14, True)
    s.texte(790, 660, 'Grille de Braden (version 2) · 2026-11-28 · A. Bernard', 13)
    s.texte(790, 680, '(prérempli depuis : dossier de santé)', 13, False, ATTENUE)
    s.lien(790, 740, 'Corriger cette fiche')
    s.lien(984, 740, 'Signature')
    s.annotation(7, 1268, 440)
    return s


def e08_plans():
    s = espace_usager('E08 — Espace usager, onglet Plans (portable, 1280 px)',
                      'Bandeau et onglets, « Plans » actif; liste des plans avec leur version et l\'état du '
                      'circuit en mots, « Ouvrir un plan »; chronologie des versions; plan choisi (PSI) : '
                      'profession responsable, gestes « Réviser le plan », « Comparer deux versions », « Remettre '
                      'le plan à l\'usager »; éléments avec objectif, moyens, responsables, échéance et état; '
                      'circuit de signature par étapes; partenaires au plan en lecture seule.', 'Plans', 'Plans')
    s.commentaire('⑤ Plans de l\'usager')
    s.carte(256, 272, 300, 344, 'Plans (3)')
    plans = [('PSI — maintien à domicile', 'Version 1 en vigueur', ('Étape 2 sur 3 : approbation', 'vigilance'),
              True),
             ('PTI — soins de plaie', 'Version 2 en vigueur', ('Signé et approuvé', 'succes'), False),
             ('PII — réadaptation', 'Aucune version en vigueur', None, False)]
    for i, (titre, version, etat, choisi) in enumerate(plans):
        haut = 320 + 80 * i
        if choisi:
            s.rect(264, haut, 284, 76, ACCENT_DOUX, rx=8, cadre=f'plan {titre}')
            s.rect(264, haut, 4, 76, ACCENT)
        else:
            s.rect(264, haut, 284, 76, 'none', cadre=f'plan {titre}')
        s.texte(280, haut + 22, titre, 14, True, ACCENT)
        s.texte(280, haut + 42, version, 13, False, ATTENUE)
        if etat:
            s.pastille(280, haut + 48, etat[0], etat[1])
    s.bouton(280, 560, 'Ouvrir un plan', False, 252)
    s.annotation(5, 244, 296)
    s.commentaire('⑥ Chronologie des versions')
    s.carte(256, 632, 300, 144, 'Chronologie')
    s.texte(280, 690, 'Version 1 — en vigueur', 14)
    s.texte(280, 710, 'le 2026-11-30 · 2 ajoutés', 13, False, ATTENUE)
    s.lien(280, 760, 'Lire cette version')
    s.annotation(6, 244, 656)
    s.commentaire('⑦ Plan choisi')
    s.carte(572, 272, 684, 504, 'PSI — maintien à domicile · version 1')
    s.texte(596, 326, 'Profession responsable : travail social · intersectoriel', 13, False, ATTENUE)
    x = 596
    for libelle in ['Réviser le plan', 'Comparer deux versions', 'Remettre le plan à l\'usager']:
        x += s.bouton(x, 340, libelle, False, taille=13) + 8
    s.annotation(7, 1268, 296)
    s.commentaire('⑧ Éléments du plan')
    s.texte(596, 412, 'Éléments du plan', 14, True)
    s.texte(596, 436, '1. Risque de chute à domicile', 14, True)
    s.pastille(1140, 420, 'Actif', 'succes', 92)
    s.texte(596, 456, 'Objectif : se déplacer seule de la chambre à la cuisine', 13)
    s.texte(596, 476, 'Moyens : barres d\'appui, exercices · Échéance 2027-01-31', 13, False, ATTENUE)
    s.texte(596, 496, 'Responsables : L. Pelletier (ergo.) · EÉSAD de la Côte (partenaire)', 13, False, ATTENUE)
    s.texte(596, 524, '2. Isolement social', 14, True)
    s.pastille(1140, 508, 'Actif', 'succes', 92)
    s.texte(596, 544, 'Objectif : deux sorties par semaine · Responsable : M. Côté (TS)', 13, False, ATTENUE)
    s.annotation(8, 1268, 412)
    s.commentaire('⑨ Circuit de signature')
    s.ligne(596, 560, 1232, 560)
    s.texte(596, 584, 'Circuit de signature', 14, True)
    etapes = [('1. Signature de l\'auteur — M. Côté, 2026-11-30', ('Faite', 'succes')),
              ('2. Approbation — chef d\'équipe SAD', ('Attendue', 'vigilance')),
              ('3. Approbation — coordination clinique', ('À venir', 'information'))]
    for i, (libelle, etat) in enumerate(etapes):
        y = 610 + 24 * i
        s.texte(596, y, libelle, 13)
        s.pastille(940, y - 17, etat[0], etat[1], 96)
    s.bouton(1060, 580, 'Approuver', True, 172)
    s.bouton(1060, 632, 'Refuser', False, 172)
    s.annotation(9, 1268, 584)
    s.commentaire('⑩ Partenaires au plan (lecture seule)')
    s.ligne(596, 688, 1232, 688)
    s.texte(596, 716, 'Partenaires au plan (lecture seule)', 14, True)
    s.texte(596, 740, 'EÉSAD de la Côte · aide à l\'hygiène · accès jusqu\'au 2027-03-31', 13)
    s.texte(596, 760, 'Voit les éléments qui le concernent; chaque lecture est consignée.', 13, False, ATTENUE)
    s.annotation(10, 1268, 716)
    return s


ECRANS = {
    'E05b-fiche.svg': e05_fiche,
    'E05-espace-usager-390.svg': e05_telephone,
    'E06-chronologie.svg': e06_chronologie,
    'E06b-documents.svg': e06_documents,
    'E07-sante.svg': e07_sante,
    'E07b-formulaires-et-notes.svg': e07_formulaires_et_notes,
    'E08-plans.svg': e08_plans,
}
