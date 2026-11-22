# 4. Planification des exigences fonctionnelles du client

> Mise à jour le 2026-11-19. Deux sources officielles font foi, et ce document les planifie toutes :
>
> - la **grille du Devis** (`Devis, conformité et bordereau de prix.xlsx`, converti en
>   [Markdown](../../Devis,%20conformit%C3%A9%20et%20bordereau%20de%20prix.md)) : **70 critères fonctionnels**
>   (1.1 à 12.2) et 111 critères technologiques, tous obligatoires — une non-conformité entraîne le rejet;
>   état critère par critère dans [10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md);
> - les **clauses du Contrat, de la Régie et du Formulaire de soumission**, suivies dans la
>   [matrice de traçabilité](../01_analyse/09_tracabilite_exigences_fonctionnelles.md) (vagues 1 et 2
>   ci-dessous).
>
> Chaque exigence porte son **lot** (regroupement de réalisation), sa **story** (backlog) et son **statut** :
>
> | Statut | Sens |
> |---|---|
> | ✅ Fait | Livré sur `develop`, vérifié (unitaire, PostgreSQL, bout en bout, couverture, axe-core) |
> | 🔄 En intégration | Réalisé par un agent; fusion et vérification complète en cours avant le push |
> | ▶ En cours | Un agent le réalise |
> | ⏳ À traiter | Planifié; l'ordre est celui des lots ci-dessous |
> | ⛔ Bloqué | Attend une information ou une interface de l'organisme (question nommée) |
>
> L'**État** reprend la grille du Devis : ✅ conforme, 🟡 partiel, ❌ absent. Un critère peut être
> « Fait » pour sa part réalisable et rester 🟡 : la colonne « Reste à faire » dit ce qui manque.
>
> Chaque story est découpée en trois volets : **Serveur** (`telesoin/telesoin-api`), **Interface web**
> (`telesoin/telesoin-ui`), **Mobile** (`telesoin/telesoin-mobile`; l'application de l'intervenant à
> domicile naît avec le lot F).

## Règles de traitement

1. **Un lot à la fois par agent, deux agents au plus**, sur des lots indépendants; l'intégrateur fusionne,
   vérifie l'ensemble (Maven et porte de couverture, Karma, suite e2e complète, cohérence des exigences),
   indexe gitnexus puis pousse sur `develop`.
2. Une exigence est **conforme** quand :
   - son critère est vérifié par un test automatisé à chaque niveau touché (unitaire, intégration sur
     PostgreSQL réel, bout en bout);
   - le `fixme` de `e2e/exigences/*.spec.ts` est remplacé par des vérifications dans
     `donnees/exigences-fonctionnelles.json`;
   - la porte de couverture (≥ 96 % par classe) et axe-core (0 violation, 4 largeurs) passent;
   - [10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md), la matrice 09 et le JSON portent
     le même état (`coherence.spec.ts`).
3. Une exigence passe de ❌ à 🟡 par incréments : le document d'état dit ce qui manque.
4. Le **Devis est reçu** (2026-11-18) : les exigences SAD ne sont plus en attente. Seuls les critères
   qui dépendent d'une information de l'organisme sont bloqués; ils sont nommés avec leur question dans
   [questions_issues_de_la_realisation.md](../questions/questions_issues_de_la_realisation.md).

## Vue d'ensemble au 2026-11-19

| Source | Exigences | ✅ | 🟡 | ❌ | Autres |
|---|---:|---:|---:|---:|---|
| Devis — fonctionnel (1.1 à 12.2) | 70 | 36 | 24 | 10 | — |
| Devis — technologique (13.1 à 23.12) | 111 | 14 | 72 | 11 | 3 📄 livrables, 11 🏗️ hébergement |
| Contrat, Régie, Formulaire (matrice 09) | 46 | 26 | 16 | 2 | 2 ⚪ hors logiciel |

Chiffres du Devis après les lots C1, D1, E1, K1 et A3 et les lots TI 9, 11, 12 et 16 (intégrés le 2026-11-19), puis les lots D2, E2, B2, A4 et G
(intégrés les 19 et 20 novembre 2026), puis les lots E4, TI 17, I, TI 13, E3, F, E5 et E6 (2026-11-20), puis les lots B4 et E7 (2026-11-21). Statuts d'exécution des 70 critères fonctionnels : ✅ Fait : **58** · 🔄 En intégration : **0** ·
▶ En cours : **0** · ⏳ À traiter : **2** · ⛔ Bloqué : **10**.

## Plan par lot et par story (grille fonctionnelle du Devis)

L'ordre suit les dépendances; les lots marqués **[INT]** exigent une intégration externe.

| Ordre | Lot | Story | Critères | Statut | Dépend de | Réalisation |
|---:|---|---|---|---|---|---|
| 1 | **A1** Socle organisationnel : territoires, unités, programmes, services, paramètres par lieu | US-414 | 1.3, 12.1 (5.10, 8.1 : fondations) | ✅ Fait | — | ADR-0024, Liquibase 071 |
| 2 | **B1** Fiche usager SAD, recherche, historique de la fiche, consignes de sécurité | US-402 | 3.2, 3.3 (3.4, 3.5 : partiel) | ✅ Fait | A1 | ADR-0026, Liquibase 073 |
| 3 | **C1** Demandes de services, file de travail, orientation interne, listes d'attente | US-401 | 2.1, 2.2, 2.5 (2.3, 2.4 : partiel) | ✅ Fait | A1, B1 | ADR-0029, Liquibase 076 |
| 4 | **D1** Plans d'intervention PTI, plans de soins, PI, PII, PSI, versions et comparaison | US-404 | 4.11 (4.2 : partiel) | ✅ Fait | B1 | ADR-0030, Liquibase 077 |
| 5 | **A3** Moteur de formulaires enrichi : calculs, validations croisées, préremplissage, brouillon, applicabilité, essai et retrait | US-416 | 4.3, 4.4, 4.10 (1.2, 4.5, 4.9 : partiel) | ✅ Fait | A1 | ADR-0032, Liquibase 079; étend DYN-07 (ADR-0010) |
| 6 | **A4** Signature, approbation, cosignature | US-408 | 4.8 : partiel (achève 4.2 pour la signature) | ✅ Fait | A3, identité (TI 1-2) | ADR-0041, Liquibase 087; à valider : niveau de signature (LCCJTI), rôle et non profession, une preuve d'identité par acte; type « note » à ajouter au registre des types signables |
| 7 | **D2** Notes par champ d'exercice, addenda, notes tardives, motif par type | US-421 | 4.1, 4.6, 4.7 | ✅ Fait | A3 | ADR-0039, Liquibase 085; étend ADR-0018, ADR-0023 |
| 7b | **D4** Brouillon de note d'intervention, prévention de la perte, brouillon mobile au coffre, gabarits de notes ciblés | US-421 | 4.5, 4.9 : parts « notes » et « mobile » | ✅ Fait | A3, D2, F | ADR-0057, Liquibase 100; à valider : permission des gabarits (celle des formulaires), brouillon clos vidé de son texte, réalisation à l'ouverture du brouillon |
| 8 | **B2** Chronologie unifiée des notes et historique du dossier | US-417 | 3.4 (3.6 : partiel) | ✅ Fait | B1, D2 | ADR-0042, Liquibase 088 (index seul) |
| 9 | **E1** Horaires, disponibilités, absences, ports d'attache | US-425 | 5.1 | ✅ Fait | A1 | ADR-0033, Liquibase 080; port `DisponibilitesDesIntervenants` offert à E2 |
| 10 | **E2** Planification des interventions uniques et récurrentes, conflits, modes (visite, appel, téléconsultation) | US-405 | 5.2, 5.3, 5.8 | ✅ Fait | E1, C1, D1 | ADR-0040, Liquibase 086; module `planification`, écran `/agenda`, BDD US-405 (domaine, application, 40 scénarios d'adresses) |
| 11 | **E3** Continuité : transferts, réassignations, suspension et reprise, transfert en bloc | US-411, US-420 | 2.7, 5.5, 5.11 (5.12 : partiel; 5.6, 5.7 : hors du lot) | ✅ Fait | E2 | ADR-0044, Liquibase 090; écran `/continuite`; restent les plans d'intervention et épisodes au transfert en bloc |
| — | **E6** Tâche ponctuelle : documenter la réalisation | US-411 | 5.7 | ✅ Fait | E3 | ADR-0052, Liquibase 096; aucune adresse nouvelle; reste le rattachement à l'intervention planifiée du jour (planification) |
| 12 | **E4** Charges de travail et charges de cas | US-413 | 5.10 (5.9 : partiel) | ✅ Fait | E2, G | ADR-0045, Liquibase 091; port `ActivitesDeTravail` sur la planification et les services rendus; à valider : heures directes, rôles semés, territoire de résidence |
| 12b | **E5** Suivi des interventions (état dérivé, décompte par état) et consignes de sécurité à l'agenda | US-411, US-402 | 5.6 (3.5 : agenda et suivi) | ✅ Fait | E2, E3, G, B1 | ADR-0051, sans table; module `services-rendus`, écran `/suivi-des-interventions`; ports `InterventionsASuivre`, `ConsignesEnVigueur`; à valider : « tâches » lues comme interventions planifiées, le constat prime, déplacée ≠ reportée |
| 12c | **E7** Règle « intervention à deux » contrôlée à l'assignation | US-402 | 3.5 (règle de planification) | ✅ Fait | E2, E3, B1, E5 | ADR-0055, Liquibase 098 (contrainte, colonne `consignes`, attribut semé); attribut `exigeDeuxIntervenants`, conflit `DEUX_INTERVENANTS_REQUIS` bloquant par défaut, port `ConsignesExigeantDeuxIntervenants`; natures de conflit porteuses de leur vérification (OCP); à valider : blocage par défaut, contrôle sans droit de lecture des consignes |
| 13 | **G** Services rendus, justification, comparaison autorisé/planifié/rendu/facturé, conciliation | US-422, US-410 | 7.1, 7.2, 7.3, 7.5 (7.4, 7.6 : partiel; 9.1 : facturé à définir) | ✅ Fait | E2 | ADR-0043, Liquibase 089 |
| 14 | **F** Application mobile de l'intervenant, hors ligne sécurisé, synchronisation | US-406, US-407 | 6.4, 6.8, 6.9 : partiel (saisie de 7.1) | ✅ Fait | E2, G | ADR-0050 (complète ADR-0012), Liquibase 094; espace intervenant dans `telesoin-mobile`; reste : trousseau et chiffrement natifs à installer, route (lot H), MDM (question 23.8), durée hors ligne (question 6.8) |
| 15 | **I** Partenaires, portail, prestataires, échanges et notifications | US-424 | 8.1 à 8.6 (achève 2.4) | ✅ Fait | C1, G | ADR-0047, Liquibase 092 |
| 16 | **K** Rapports SAD, vues enregistrées, dictionnaire, exploitation des données | US-413 | 11.2, 11.4 (11.3 : partiel; 5.9) | ✅ K1 fait (K continu) | C1, E, G | ADR-0034, Liquibase 081; question 11.3 |
| 17 | **B3** Pièces jointes au dossier | US-418 | 3.7 | ⏳ À traiter | TI 3 (chiffrement) | QR-19 |
| 18 | **B4** Export complet d'un dossier | US-419 | 3.8 : partiel | ✅ Fait | B2 (B3 : pièces jointes, dites absentes) | ADR-0054, aucune Liquibase; reste : format d'archivage (question 3.8 : PDF/A, FHIR, CDA), règles d'archivage, pièces jointes (B3) |
| 19 | **H** Routes et carte **[INT]** | US-423 | 6.1, 6.2, 6.3, 6.5, 6.6, 6.7 | ⛔ Bloqué | E2, F | Service cartographique; critères minimaux 6.1 |
| 20 | **J** I-CLSC et événements de situation **[INT]** | US-409 | 2.6, 5.4 (identifiants de 3.1) | ⛔ Bloqué | C1, E, TI 5 | QR-24 |
| 21 | **B5** Index patient maître, doublons et fusion **[INT]** | US-402 | 3.1 | ⛔ Bloqué | TI 5, TI 6 | QR-24 |
| — | **A2** Limitation de l'accès au dossier par territoire | US-415 | (1.3, sécurité) | ⛔ Bloqué | A1 | QR-06 |

Nouvelles stories créées pour les lots du Devis : US-414 (socle organisationnel), US-415 (accès par
territoire), US-416 (moteur de formulaires enrichi), US-417 (chronologie et historique du dossier),
US-418 (pièces jointes), US-419 (export d'un dossier), US-420 (continuité et transferts), US-421 (notes
par champ d'exercice), US-422 (services rendus), US-423 (routes), US-424 (partenaires), US-425 (horaires
et disponibilités). Elles s'ajoutent à US-401 à US-413 du [backlog](02_backlog_stories.md).

## Plan par critère fonctionnel du Devis (70)

#### 1. Généralité et expérience utilisateur

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 1.1 | Et toute la documentation destinée aux utilisateurs sont offertes en français. | ✅ | — | — | ✅ Fait | Socle existant |
| 1.2 | Les libellés, listes de valeurs, règles, formulaires et paramètres locaux peuvent être… | 🟡 | A3 | US-416 | ✅ Fait | Lot A3 : règles déclaratives de formulaire configurables (calculs, conditions, validations, sources, applicabilité, essai, retrait). Reste : libellés d'écran, règles hors formulaires, transport par les modèles (DYN-06); question « administrateurs du FOURNISSEUR » |
| 1.3 | Permet la configuration de paramètres distincts selon les territoires ou unités… | ✅ | A1 | US-414 | ✅ Fait | Territoires, unités, paramètres par lieu (ADR-0024) |

#### 2. Demandes, assignation et listes d'attente

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 2.1 | Présente une file de travail filtrable des demandes nouvelles, urgentes, incomplètes,… | ✅ | C1 | US-401 | ✅ Fait | File filtrable et compteurs (ADR-0029) |
| 2.2 | Permet de prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande… | ✅ | C1 | US-401 | ✅ Fait | Cycle de vie configurable, motifs, historique |
| 2.3 | Permet de calculer les délais entre la réception, l'assignation, la première intervention et… | 🟡 → ✅ | C1 → G, K | US-401, US-413 | ✅ Fait | Jalons et rapport des délais; 1re intervention constatée d'après les services rendus (lot G); filtre par territoire à l'écran (lot K1) |
| 2.4 | Permet d'orienter une demande vers une équipe ou un partenaire autorisé et de suivre son… | ✅ | C1 → I | US-401, US-424 | ✅ Fait | Équipe (C1) et partenaire autorisé (I) : acceptation, refus, commentaires, statut |
| 2.5 | Gère les listes d'attente par service avec la date d'inscription, la priorité, les changements… | ✅ | C1 | US-401 | ✅ Fait | Listes d'attente par service |
| 2.6 | Transmet à I-CLSC, les dates d'ouverture, les statuts, assignations, interventions… | ❌ | J | US-409 | ⛔ Bloqué | Spécifications I-CLSC (QR-24); à défaut, engagement d'intégration documenté |
| 2.7 | Soutient la continuité des suivis lors d'un changement d'intervenant, d'une absence, d'un… | ✅ | E3 | US-420 | ✅ Fait | Remplacement, suspension, transfert après aperçu (ADR-0044) |

#### 3. Dossier usager SAD

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 3.1 | Crée ou rapproche le dossier usager à partir de l'index patient maître et des identifiants… | 🟡 | B5 / J | US-402 | ⛔ Bloqué | Index patient maître et identifiants I-CLSC (QR-24); appariement probabiliste réalisable avant |
| 3.2 | La fiche usager regroupe les identifiants, coordonnées, personnes-ressources, préférences,… | ✅ | B1 | US-402 | ✅ Fait | Fiche usager SAD (ADR-0026) |
| 3.3 | Permet la recherche par nom, prénom, date de naissance, NAM, numéro de dossier, adresse et… | ✅ | B1 | US-402 | ✅ Fait | Recherche multicritère |
| 3.4 | Conserve l'historique des modifications au dossier, incluant l'auteur, la date et l'heure. | ✅ | B2 | US-417 | ✅ Fait | Historique unifié du dossier livré (ADR-0042) |
| 3.5 | Met en évidence les consignes ou interventions requises pour une prestation sécuritaire. | 🟡 | B1 → E5, F, E7, H | US-402 | ⛔ Bloqué | Bandeau sur la fiche et les dossiers (B1), agenda et suivi des interventions (E5, ADR-0051), tournée mobile (F), règle « intervention à deux » à l'assignation, au remplacement et au transfert (E7, ADR-0055); reste : la route (H ⛔) |
| 3.6 | Offre une vue chronologique des notes d'évolution cliniques et administratives au dossier de… | 🟡 | B2 | US-417 | ✅ Fait | Chronologie unifiée et filtres livrés (ADR-0042); filtres service et acte réalisé, rubrique « service rendu » (2026-11-22); reste : rattacher les notes d'intervention à un service (après D4) |
| 3.7 | Permet de joindre au dossier des documents, photos et autres médias autorisés, selon les… | ❌ | B3 | US-418 | ⏳ À traiter | Pièces jointes; dépend du chiffrement au repos (lot TI 3, QR-19) |
| 3.8 | Permet l'export complet du dossier selon les droits, les formats et les règles d'archivage de… | 🟡 | B4 | US-419 | ✅ Fait | Export d'un dossier (ADR-0054) : rubriques lues par les sources de la chronologie sous leurs droits, exclusions dites avec leur raison, ZIP — PDF lisible (non PDF/A), JSON par rubrique (ni FHIR ni CDA), manifeste SHA-256 —, permission `usager.dossier.exporter`, portée d'équipe, journalisé; reste 🟡 : format d'archivage à confirmer (question 3.8), règles d'archivage, pièces jointes (B3) |

#### 4. Documentation et collaboration cliniques

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 4.1 | Permet à chaque catégorie d'intervenants autorisés de documenter les observations,… | 🟡 | D2 | US-421 | ✅ Fait | Champs d'exercice reconnus aux comptes, règle par type de note et par formulaire vérifiée au serveur, types et formulaires permis seuls proposés (ADR-0039). Reste 🟡 (en cas de doute) : plans d'intervention et mesures sous leur seule permission, à soumettre aux mêmes règles |
| 4.2 | Permet de produire et de suivre les plans requis au SAD, notamment le PTI, les plans de soins,… | ❌ → 🟡 | D1 → A4 | US-404 | ✅ Fait | Plans versionnés livrés (ADR-0030) : ❌ → 🟡; signature des versions livrée (A4, ADR-0041); reste les gabarits normés (point ambigu 4.2) et la lecture mobile |
| 4.3 | Offre des formulaires configurables comprenant des champs obligatoires, listes, textes,… | ✅ | A3 | US-416 | ✅ Fait | Lot A3 : langage d'expressions partagé serveur/navigateur, date, choix multiple, sections et groupes répétables (ADR-0032) |
| 4.4 | Préremplit les formulaires avec les données déjà disponibles au dossier afin d'éviter leur… | ✅ | A3 | US-416 | ✅ Fait | Lot A3 : sources déclarées du dossier, provenance affichée et conservée |
| 4.5 | Permet une saisie progressive avec brouillon, reprise ultérieure et prévention de la perte de… | 🟡 | A3, D4 | US-416, US-421 | ✅ Fait | Lot A3 : brouillon des formulaires. Lot D4 (ADR-0057) : brouillon de note au serveur, repris, inscrit par geste explicite, avertissement de sortie; brouillon mobile au coffre. Reste : trousseau et chiffrement natifs (ADR-0050) — sans eux, la note de terrain en cours reste en mémoire seulement |
| 4.6 | Permet les notes tardives, addendas et corrections sans masquer ni remplacer le contenu… | 🟡 → ✅ | D2 | US-421 | ✅ Fait | Addenda distinct, note tardive signalée (seuil paramétré, défaut de produit 24 h à confirmer), correction des fiches par ajout (ADR-0039) |
| 4.7 | Toute correction d'une information clinique est associée à son auteur, sa date, son heure et,… | 🟡 → ✅ | D2 | US-421 | ✅ Fait | Règle « motif requis » par type de note et par formulaire, exigé par défaut; correction de fiche avec auteur, date-heure et motif (ADR-0039) |
| 4.8 | Permet la signature électronique, l'approbation et la cosignature selon le rôle, le type de… | ❌ → 🟡 | A4 | US-408 | ✅ Fait | Règles versionnées et datées par type de document, rôle exigé, empreinte SHA-256, une preuve d'identité par acte, refus motivé, file à cosigner/approuver (ADR-0041, Liquibase 087). 🟡 : niveau LCCJTI à décider; notes pas encore un type signable; décisions à valider |
| 4.9 | Offre des formulaires, gabarits de notes, évaluations, plans et outils configurables selon la… | 🟡 | A3, D4 | US-416, US-421 | ✅ Fait | Lot A3 : règle d'applicabilité sur les formulaires (6 dimensions). Lot D4 (ADR-0057) : gabarits de notes ciblés par la même règle. Reste : plans (D1) |
| 4.10 | Permet aux administrateurs autorisés de créer, modifier, tester, publier, versionner et… | ✅ | A3 | US-416 | ✅ Fait | Lot A3 : essai en bac à sable, retrait daté en ajout seul. Reste : plans et gabarits |
| 4.11 | Permet de consulter l'évolution des plans dans le temps, incluant les ajouts, modifications,… | ❌ → ✅ | D1 | US-404 | ✅ Fait | Versions en ajout seul et comparaison : ❌ → ✅ |

#### 5. Planification, horaires et charges de cas

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 5.1 | Gère les horaires, disponibilités, absences, pauses, quarts de travail, secteurs et ports… | ✅ | E1 | US-425 | ✅ Fait | Démontrable (ADR-0033); hors critère : import paie/horaires, approbation des absences |
| 5.2 | Permet la planification des interventions uniques ou récurrentes avec le service, la durée, la… | ❌ → ✅ | E2 | US-405 | ✅ Fait | Série unique ou récurrente bornée (RFC 5545 restreinte), occurrences matérialisées, exception par occurrence (ADR-0040) |
| 5.3 | Détecte les conflits d'horaire, indisponibilités et chevauchements, et signale une assignation… | ❌ → ✅ | E2 | US-405 | ✅ Fait | Chevauchement, indisponibilité (E1), compétence, permission; avertir ou bloquer selon les paramètres du module; avertissement accepté et motivé consigné |
| 5.4 | Permet de recevoir ou d'identifier, lorsque l'interface est disponible, à partir des systèmes… | ❌ | J | US-409 | ⛔ Bloqué | « lorsque l'interface est disponible » : interface à identifier |
| 5.5 | Permet de transférer ou réassigner une intervention ou une tâche ou rendez-vous à un autre… | ✅ | E3 | US-411, US-420 | ✅ Fait | Remplacement d'intervenant sur les occurrences, tâches et demandes transférées, tracés (ADR-0044) |
| 5.6 | Permet de suivre les tâches planifiées, réalisées, partiellement réalisées, refusées,… | 🟡 → ✅ | E5 | US-411 | ✅ Fait | Suivi des interventions : état dérivé (planifiée, non assignée, réalisée, partiellement réalisée, non réalisée, refusée, reportée, annulée, suspendue, remplacée), décompte par état, filtres par état et intervenant, lus par des ports (ADR-0051) |
| 5.7 | Permet d'ajouter une tâche ponctuelle, de préciser son échéance et d'en documenter la… | 🟡 → ✅ | E6 | US-411 | ✅ Fait | Note de réalisation (constat, durée réelle, date et heure au fuseau de l'établissement, auteur) exigée à l'achèvement, en ajout seul sur l'historique de la tâche (ADR-0052, Liquibase 096); reste, hors critère : rattachement à l'intervention planifiée du jour; à valider : note exigée de tout achèvement |
| 5.8 | Permet de planifier et suivre les visites à domicile, appels, téléconsultations, rencontres… | 🟡 | E2 | US-405 | ✅ Fait | Agenda unifié jour/semaine, intervenant et équipe, six modes en référentiel, participants multiples; suivi du réalisé : lot G |
| 5.9 | Permet de visualiser la charge de travail d'une équipe et de chacun de ses intervenants selon… | 🟡 | E4 / K | US-413 | ✅ Fait | Planifié contre réalisé par équipe et par intervenant, période, territoire, type d'activité (ADR-0045); reste : heures directes et indirectes, qu'aucune donnée ne distingue (attribut du référentiel des modes à décider) |
| 5.10 |  permet la gestion des charges de cas selon le programme, le territoire et les paramètres… | 🟡 → ✅ | E4 | US-413 | ✅ Fait | Attributions datées en ajout seul (pivot exclusif, professionnel), historique, charge par intervenant comparée à la cible du port d'attache, répartition par territoire et par programme (ADR-0045); pondération : non demandée |
| 5.11 | Permet de suspendre, annuler, reporter ou reprendre les services concernés selon les règles… | ✅ | E3 | US-420 | ✅ Fait | Suspension par service, occurrences tenues, reprise, historique (ADR-0044) |
| 5.12 | Permet de transférer en bloc une charge de cas sans perdre les tâches, rendez-vous, plans et… | 🟡 | E3 | US-420 | ✅ Fait | Transfert en bloc des occurrences, tâches, demandes; reste plans d'intervention et épisodes |

#### 6. Routes, mobilité et hors ligne

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 6.1 | Génère et optimise les routes par professions, catégories d'intervenants et prestataires… | ❌ | H | US-423 | ⛔ Bloqué | Moteur de routes et carte (service cartographique à choisir; critères minimaux à confirmer) |
| 6.2 | Le répartiteur peut modifier une route, verrouiller certaines interventions et relancer… | ❌ | H | US-423 | ⛔ Bloqué | Dépend de 6.1 |
| 6.3 | Affiche les routes sur une carte avec la séquence, les distances et les temps de déplacement… | ❌ | H | US-423 | ⛔ Bloqué | Dépend de 6.1 |
| 6.4 | Transmet à l'intervenant son horaire, sa route et les renseignements nécessaires à chaque… | ❌ → 🟡 | F | US-406 | ✅ Fait | Paquet de tournée : visites du jour, nom, lieu de prestation, consignes et plans en vigueur (ADR-0050); reste : route (lot H, bloqué), démonstration sur appareil |
| 6.5 | Permet la réaffectation rapide d'une route ou d'interventions en cas d'absence, d'urgence ou… | ❌ | H | US-423 | ⛔ Bloqué | Dépend de 6.1 |
| 6.6 | Conserve la route planifiée, la route exécutée et les motifs des écarts. | ❌ | H | US-423 | ⛔ Bloqué | Dépend de 6.1 |
| 6.7 | Détecte les interventions impossibles à planifier, demeurées non assignées ou avec… | ❌ | H | US-423 | ⛔ Bloqué | Dépend de 6.1 |
| 6.8 | Fonctionne en mode hors ligne sécurisé pour consulter l'horaire et les renseignements… | ❌ → 🟡 | F | US-406 | ✅ Fait | Consultation et saisie (confirmation, note) hors ligne, coffre AES-GCM à clé au trousseau, échéance réglée, refus par défaut sans trousseau (ADR-0050); reste : `expo-secure-store` et chiffrement natif à installer, formulaires, MDM et durée (questions 6.8, 23.8) |
| 6.9 | Les données saisies ou modifiées hors ligne sont synchronisées automatiquement au retour de la… | ❌ → 🟡 | F | US-407 | ✅ Fait | Lot idempotent par identifiant client, version optimiste, conflit conservé avec tâche de réconciliation (ADR-0050, Liquibase 094); reste : détection du réseau, persistance chiffrée sur appareil réel, écran de réconciliation |

#### 7. Services rendus

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 7.1 | Permet de confirmer le début, la fin, la durée, le lieu, le service et les tâches réalisées. | ✅ | G | US-422 | ✅ Fait | Constat début, fin, durée, lieu, service, tâches (ADR-0043) |
| 7.2 | Distingue les services réalisés, partiellement réalisés, non réalisés, refusés, annulés,… | ✅ | G | US-422 | ✅ Fait | Sept natures lues du référentiel des statuts (ADR-0043) |
| 7.3 | Une justification est requise lorsque le service n'est pas entièrement réalisé, selon des… | ✅ | G | US-422 | ✅ Fait | Justification exigée par nature, paramétrable (ADR-0043) |
| 7.4 | Compare le service autorisé, planifié, rendu et, lorsqu'applicable, facturé, et signale les… | 🟡 | G | US-422 | ✅ Fait | Autorisé / planifié / rendu rapprochés, file des écarts; reste le facturé (9.1) |
| 7.5 | Toute correction d'un service rendu est journalisée et soumise au flux d'approbation. | ✅ | G | US-422 | ✅ Fait | Correction en version approuvée par une autre personne, journalisée (ADR-0043) |
| 7.6 | Permet plusieurs mécanismes de confirmation du service selon les profils d'accès autorisés,… | 🟡 | G / F | US-422 | ✅ Fait | Deux mécanismes livrés (intervenant, saisie administrative); reste la liste attendue (Q-7.6) |

#### 8. Partenaires et services achetés

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 8.1 | Maintient un répertoire des partenaires avec leurs coordonnées, territoires, services,… | ✅ | I | US-424 | ✅ Fait | Répertoire en versions, ententes, capacité, responsables, statut (ADR-0047) |
| 8.2 | Offre un accès partenaire sécurisé (portail) limité aux partenaires autorisés du réseau, dans… | 🟡 | I | US-424 | ✅ Fait | Portail et rôle partenaire livrés; reste documents et pièces jointes (3.7), provisionnement (Q-8.2/8.3) |
| 8.3 | Permet de gèrer différents types de prestataires du continuum SAD, dont les EÉSAD, RPA, RI,… | 🟡 | I | US-424, US-410 | ✅ Fait | Types et règles par type, mandat comme titre d'accès; reste règles complètes par type, essai d'architecture d'isolement |
| 8.4 | Permet des échanges bidirectionnels avec les partenaires autorisés relativement aux demandes… | 🟡 | I | US-424 | ✅ Fait | Orientation, réponse, commentaires, messages; reste pièces jointes (stockage chiffré), disponibilités |
| 8.5 | Permet aux partenaires de confirmer les services dispensés et de signaler les écarts ou… | 🟡 | I | US-424 | ✅ Fait | Mécanisme `PAR_LE_PARTENAIRE` et signalements; reste services non planifiés dans la plateforme (Q-7.6) |
| 8.6 | Notifie les partenaires des nouvelles demandes, modifications, échéances et actions requises. | 🟡 | I | US-424 | ✅ Fait | Avis du portail; reste l'envoi externe (courriel neutre) |

#### 9. Ententes et conciliation financière

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 9.1 | Assure que les services facturés concordent avec les services autorisés et réalisés lorsque… | ❌ | G | US-422 | ⏳ À traiter | Facturé non tenu : modèle des ententes et import des factures à définir |

#### 10. Communications

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 10.1 | Les communications contenant des renseignements personnels sont protégées et limitées aux… | ✅ | — | — | ✅ Fait | Socle existant |

#### 11. Rapports et données

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 11.1 | Permet l'extraction de rapports en fonction des données cliniques disponible. | ✅ | — | — | ✅ Fait | Socle existant |
| 11.2 | Les utilisateurs autorisés peuvent filtrer, trier, enregistrer des vues et accéder au détail… | ✅ | K1 | US-413 | ✅ Fait | Filtres, tri, vues partagées et détail livrés (ADR-0034); reste le détail des autres rapports |
| 11.3 | Fournit un dictionnaire de données documenté et permet l'exploitation autonome des données par… | 🟡 | K1 / K | US-413 | ✅ Fait | Dictionnaire consultable et téléchargeable livré; exploitation autonome : question ouverte à l'organisme |
| 11.4 | Permet la gestion d'un dictionnaire configurable des interventions et services pouvant être… | ✅ | K1 | US-413 | ✅ Fait | Définitions, unités, durées, validité et correspondances datées livrées (ADR-0034) |

#### 12. Interopérabilité et évolution

| No | Critère (abrégé — texte intégral au Devis) | État | Lot | Story | Statut | Reste à faire / remarque |
|---|---|---|---|---|---|---|
| 12.1 | Est conçue pour intégrer progressivement les différentes professions en soutien à domicile,… | ✅ | A1 | US-414 | ✅ Fait | Professions et structure SAD |
| 12.2 | Le modèle de données, les formulaires, les rôles et les flux peuvent évoluer pour soutenir de… | ✅ | — | — | ✅ Fait | Socle existant |

## Lots technologiques du Devis (111 critères)

Détail et ordre dans [10_exigences_du_devis.md, partie B, § 2](../01_analyse/10_exigences_du_devis.md).

| Lot TI | Thème | Critères | Statut |
|---:|---|---|---|
| 1 | SSO institutionnel, comptes locaux limités | 18.1, 18.2, 18.3, 18.6, 18.7, 18.12 | ✅ Fait (ADR-0025, Liquibase 072) — essai contre l'IdP réel : QR-29 |
| 2 | MFA imposée, verrouillage, inactivité, réauthentification | 18.4, 18.5, 18.9, 18.14 | ✅ Fait (avec le lot 1) |
| 3 | Chiffrement au repos et cycle de vie des clés | 16.8, 16.10, 22.4, 20.2 | ⛔ Bloqué — choix du KMS (QR-19) |
| 4 | Mobile : stockage chiffré, effacement, MDM | 16.11, 23.8, 23.9, 23.6 | 🟡 En partie par le lot F (ADR-0050) — coffre chiffré de l'intervenant (refus par défaut sans trousseau), minimisation, échéance et effacement à la déconnexion et après accusé; 16.11 ❌ → 🟡, 23.9 reste 🟡; reste : modules natifs à installer, file de l'usager, MDM et effacement à distance (23.8 reste ❌, question ouverte), paysage (23.6) |
| 5 | Moteur d'interface HL7 v2 / SFTP | 19.3-19.6, 19.14, 19.12, 19.2, 13.8 | ⛔ Bloqué — spécifications (QR-24) |
| 6 | Index patient, fusion et annulation | 19.7, 19.9, 16.17 | ⛔ Bloqué — après le lot 5 |
| 7 | I-CLSC | 19.8 | ⛔ Bloqué — après les lots 5, 6 |
| 8 | DCI/DPE, lancement contextuel | 19.10 | ⛔ Bloqué — après le lot 5 |
| 9 | Conservation, gel, épuration | 16.19, 16.14 | ✅ Fait (ADR-0036, Liquibase 082) — reste archivage, épuration par type de document, ancrage externe; 16.19 ❌ → 🟡, 16.14 reste 🟡 |
| 10 | Consentements par finalité | 16.18 | ✅ Fait (ADR-0028, Liquibase 075) — reste portail, recherche, saisie par l'usager |
| 11 | Journalisation complète | 16.13, 18.13, 16.15 | ✅ Fait — develop `859cdd8` (16.15 ✅ ; politique de journalisation à rédiger par l’organisme) |
| 12 | Accès de soutien encadré | 16.7 | ✅ Fait (ADR-0037, Liquibase 083) — reste processus documentaire et accès bastion; 16.7 reste 🟡 tant que la preuve n'est pas produite |
| 13 | Haute disponibilité et observabilité | 17.5, 13.8, 14.4, 19.2 | 🟡 En partie (ADR-0049, Liquibase 093) — sessions HTTP partagées en base, verrou ShedLock sur chaque tâche planifiée, quotas par client et freins d'authentification partagés, version par en-tête `Api-Version`, métriques Prometheus par point d'entrée sous jeton, `readiness` avec la base, règles SLI et alertes, sonde synthétique, sources du rapport mensuel; démonstration à deux instances sur PostgreSQL. 14.4 📄 → 🟡; 13.8 et 19.2 restent 🟡, 17.5 reste 🏗️. Reste : diffusion temps réel entre instances, authentification système à système (QR-29, lot 5), registre d'incidents (ITSM), infrastructure de l'hébergeur |
| 14 | Chaîne de livraison, SBOM | 13.11, 16.3-16.5, 14.7 | 🟡 En partie (ADR-0046) — nomenclature CycloneDX en une commande, Dependency-Check, `npm audit`, Dependabot, workflow de sécurité, politique, registre, processus de changement; les cinq critères 📄 → 🟡; reste : CI à activer (images Trivy, analyse hebdomadaire), triages du registre à valider, Q-16.5, Q-14.7 |
| 15 | Déclaration de l'IA, verrou de souveraineté | 20.3, 21.1-21.4 | ✅ Fait (ADR-0027, Liquibase 074) |
| 16 | Notes de version, réversibilité, migration | 15.3, 22.2, 19.13 | 🟡 En partie — 15.3 et 22.2 réalisés mais 🟡 jusqu'aux preuves (exemple de fiche, exemple d'export) (ADR-0038, Liquibase 084); reste 19.13 (import des données de démarrage), FHIR R4 à confirmer (Q-22.2) |
| — | **Livrables documentaires 📄** (hors lots logiciels) | 13.1-13.3, 13.5, 13.6, 13.10, 13.12, 13.13, 14.1-14.3, 14.5, 14.6, 14.8, 15.1, 15.2, 15.4-15.6, 16.6, 18.10, 18.11, 19.11, 20.1, 20.5, 20.6, 21.1-21.4, 21.7, 22.3, 23.2-23.4, 23.11, 23.12 | 🟡 Rédigés le 2026-11-20 (`05_gouvernance/10` à `17`) — 37 critères 📄 → 🟡; reste : signatures, engagements chiffrés, outils et hébergeur, points Q-13.1 à Q-23.4 ([questions § I](../questions/questions_issues_de_la_realisation.md)); 16.1, 16.2 restent 📄 (attestations) |
| 17 | Réseau client (TURN sur 443) | 23.5, 23.10 | 🟡 Fait, preuve réelle à produire (ADR-0048) — relais coturn TLS seul, identifiants éphémères remis avec le jeton, fiche réseau et déclaration 23.5; reste : 443 public du relais chez l'hébergeur, démonstration derrière un pare-feu 443; 23.5 et 23.10 📄 → 🟡 |

---

## Exigences contractuelles (Contrat, Régie, Formulaire) — suivi par vague

Les vagues 1 et 2 suivent les clauses du Contrat et de la Régie (matrice 09); la vague 3 reprend les
exigences SAD du Formulaire, désormais planifiées par les lots du Devis ci-dessus. Le statut à jour de
chaque exigence est celui de la [matrice 09](../01_analyse/09_tracabilite_exigences_fonctionnelles.md);
la colonne « Suivi » trace les livraisons.

## Vague 1 — Plateforme dynamique (MANDAT et transversales)

| # | Exigence | Statut | Manque | Serveur | Interface web | Mobile | Story | Suivi |
|---:|---|---|---|---|---|---|---|---|
| 1 | **FONC-T06** Module désactivé : écrans masqués · **DYN-09** Navigation calculée par le serveur (incr. 1) | 🟡 · ❌ | Les écrans d'un module inactif restent dans le menu; le plan de navigation est codé côté client | `GET /api/navigation` : entrées de menu des modules **actifs** de l'établissement, filtrées par rôle; chaque entrée déclarée par son module | Menu construit à partir de la réponse; garde de route refusant un écran d'un module inactif | Onglets de l'usager (assistant, fiches, questionnaires, messagerie, tâches) masqués si leur module est inactif | US-105 | ✅ incrément 1 livré (2026-11-17) — reste : permissions (item 4), sous-parties d'écran |
| 2 | **DYN-02** Catalogue et activation (incr. 2) | 🟡 | Configuration de module validée par schéma; permissions et référentiels fournis au catalogue | Descripteur de module : schéma JSON de configuration, permissions, référentiels; validation à l'activation; `PUT …/modules/{cle}/configuration` | Formulaire de configuration généré du schéma dans le panneau « Modules »; catalogue affichant permissions et référentiels | — | US-104 | ✅ livré (2026-11-17) |
| 3 | **DYN-03** Référentiels gérés par le tenant · **FONC-T03** Aucune liste métier en dur · **FONC-T04** Désactiver sans supprimer | ❌ · ❌ · 🟡 | Tout le moteur de référentiels; 35 énumérations métier à migrer | Types de référentiels déclarés par les modules, attributs sémantiques (`est_terminal`…); valeurs par tenant (ordre, fr/en, hiérarchie, désactivation, import CSV); API de lecture mise en cache; test d'architecture interdisant une énumération métier hors liste blanche | Écran d'administration des référentiels; composant de sélection générique branché sur l'API | Listes de l'usager (motifs, types) lues de l'API, mises en cache hors ligne | US-201, US-202, US-203 | 🟡 incréments 1-2 livrés (2026-11-17) — import/export CSV fait; reste : 20 énumérations |
| 4 | **DYN-04** Rôles dynamiques · **FONC-T01** Autorisation permission + tenant + module + portée · **DYN-09** (incr. 2) | ❌ · 🟡 · — | Rôles codés (`Role`); permissions non déclarées | Permissions déclarées par les modules; rôles composés par tenant, avec portée (équipe, territoire); décision d'autorisation unique; navigation filtrée par permission | Écran des rôles (composition, portée); attribution aux comptes | Interface usager inchangée; l'autorisation reste serveur | US-204, US-105 | ✅ DYN-04, 🟡 FONC-T01, 🟡 DYN-09 (2026-11-17, agent) — reste : 23 qualifications par rôle, portée sur les listes, territoire, 10 écrans |
| 5 | **DYN-05** Paramètres typés par tenant | ❌ | Tout | Paramètres déclarés par les modules (type, bornes, défaut); valeurs par tenant, datées; lecture typée par les cas d'utilisation | Écran des paramètres, groupés par module, avec validation | Paramètres pertinents (délais de rappel) lus du serveur | US-205 | 🟡 livré (2026-11-17) — reste : fuseau, numérotation |
| 6 | **DYN-01** Espace super-administrateur (incr. 2) | 🟡 | Clôture, contrat (lot 1 Gaspésie / lot 2 Bas-Saint-Laurent, dates, options), région d'hébergement; plafonds de licences (Contrat 9.04) | Cycle `en préparation → actif → suspendu → en clôture → clôturé`; contrat et région; plafond de comptes avec seuil d'alerte | Fiche du tenant : contrat, région, cycle de vie, consommation des licences | — | US-101, US-107 | ✅ livré (2026-11-17) |
| 7 | **DYN-06** Modèles de tenant | ❌ | Tout | Modèle = jeu de référentiels, rôles, paramètres, formulaires; application idempotente à un tenant | Écran des modèles (super-admin); choix du modèle à l'inscription | — | US-106 | ✅ livré (2026-11-17) — reste : distinction démonstration/production à décider |
| 8 | **DYN-07** Formulaires dynamiques · **FONC-T05** Configuration versionnée et immuable | 🟡 · 🟡 | Moteur général (au-delà des questionnaires de l'usager); généralisation du versionnage | Définition de formulaire versionnée (champs, référentiels, conditions); une saisie référence sa version; publication immuable | Concepteur de formulaires; rendu générique d'un formulaire publié | Rendu générique dans l'application (questionnaires de l'usager migrés) | US-207 | ✅ DYN-07 livré, FONC-T05 🟡 (2026-11-17) — reste : versionner rôles et réglages de module |
| 9 | **DYN-08** Workflows configurables | ❌ | Tout | Cycle de vie versionné (états référentiels, transitions, permissions, gardes); moteur appliqué aux demandes, épisodes, notes | Éditeur de cycle de vie; actions de transition dans les écrans | Actions de transition offertes à l'usager quand il en a (tâches) | US-208 | 🟡 livré (2026-11-17) — moteur et tâches; reste : épisodes, notes, demandes SAD, minuteries, historique des transitions |

## Vague 2 — Conformité contractuelle (SOURCE et transversales)

| # | Exigence | Statut | Clause | Manque | Serveur | Interface web | Mobile | Story | Suivi |
|---:|---|---|---|---|---|---|---|---|---|
| 10 | **FONC-S02** Journalisation · **FONC-T02** Auteur, provenance, aucune suppression | 🟡 · 🟡 | 10.12, 10.23.03 d) v) | Inaltérabilité; export du journal; journal des actions du super-admin; preuve d'absence de suppression physique | Chaînage d'empreintes (ADR-0013) et vérification; export CSV du journal; journal plateforme; test d'architecture interdisant `DELETE` sur les tables cliniques | Bouton d'export; vérification d'intégrité affichée; journal plateforme visible du tenant concerné | — | US-301 | ✅ S02 / 🟡 T02 livré (2026-11-17, agent) — reste : ancrage externe, rétention, transitions en ajout seul |
| 11 | **FONC-S03** Accès libre · **FONC-S04** Transmission sur demande · **FONC-T07** Manifeste et empreintes | 🟡 · 🟡 · 🟡 | 10.09, 10.23.03 d) vi), 10.06 | Export complet du tenant; demande tracée avec délai; manifeste et empreintes | Export asynchrone de toutes les tables du tenant + dictionnaire + manifeste SHA-256; registre des demandes (date, délai, remise) | Écran « Exporter mes données » et suivi des demandes | — | US-303 | ✅ livré (2026-11-17, agent) — reste : chiffrement de l'archive, essai de réimport, JSON Lines |
| 12 | **FONC-S05** Extraction de fin de contrat (≤ 30 j) | ❌ | 10.05, 10.06 | Tout | Paquet de réversibilité à l'état « en clôture » du tenant; échéance de 30 jours suivie | Pilotage par le super-admin; accusé de remise | — | US-304 | ✅ livré (2026-11-17, agent) — reste : chiffrement et canal de remise, rappel avant échéance |
| 13 | **FONC-S06** Destruction sur instruction · **FONC-S07** Destruction de fin de contrat et attestation | ❌ · ❌ | 10.23.06 a)-b), annexe A et C | Tout | Destruction ciblée ou totale (NIST 800-88 côté stockage, rotation et destruction des clés); journal d'effacement conservé 3 ans; attestation (annexe C) produite ≤ 60 j | Instruction de destruction, rapport, attestation téléchargeable | Effacement du cache local de l'usager à la clôture du compte | US-305 | 🟡 livré (2026-11-17, agent) — reste : effacement cryptographique et clés, sauvegardes, signature |
| 14 | **FONC-S08** Événements de sécurité | 🟡 | 10.23.05 | Registre d'incidents, signalement des 6 rubriques, rapport post-événement | Registre des événements; détection depuis le journal (refus répétés, appareils inconnus); signalement structuré; rapport | Registre, signalement, suivi | — | US-306 | ✅ livré (2026-11-17, agent) — reste : envoi actif du signalement, appareils jamais appariés, ADR de la détection |
| 15 | **FONC-S13** Gouvernance de l'IA | 🟡 | 10.26.02-04 (10.26.01 : errata I-01) | Autorisation écrite par tenant; registre des usages | Registre d'autorisation (finalité, données, tiers, lieu — 10.26.02 a-e); activation de `ia-assistance` **refusée** sans autorisation en vigueur | Saisie de l'autorisation; registre consultable | Assistant masqué sans autorisation (suit l'item 1) | US-310 | 🟡 livré (2026-11-17, agent) — reste : aide à l'interprétation sous autorisation, assistant mobile |
| 16 | **FONC-S12** Mises à jour sans retrait de fonction | 🟡 | 10.17, 10.21, 13.03 d) | Registre des versions et notes de livraison | Version et notes servies par l'API; contrôle en CI qu'aucun module ni point d'entrée n'est retiré sans décision | Écran « Nouveautés » | Version affichée dans « Mon compte » | US-308 | ✅ livré (2026-11-17, agent) — reste : version de l'application mobile, inventaire STOMP |
| 17 | **FONC-S10** Documentation d'utilisateur | 🟡 | 10.15, 0.01.08 | Documentation du formateur | Guide servi par module actif | Guide du formateur et aide contextuelle par écran | Aide de l'usager dans l'application | US-309 | ✅ livré (2026-11-17, agent) — reste : remise formelle au déploiement |

## Vague 3 — Cœur SAD (PROPOSITION) — planifiée par les lots du Devis

L'application mobile de l'**intervenant à domicile** naît dans cette vague (US-406). Décision à
prendre par ADR avant l'item 23 : même base Expo avec un espace selon le rôle, ou application distincte
(MDM, hors ligne chiffré, durée de cache).

| # | Exigence | Statut | Manque | Serveur | Interface web | Mobile | Story | Suivi |
|---:|---|---|---|---|---|---|---|---|
| 18 | **FONC-P02** Identification, proches, milieu de vie | 🟡 | Rapprochement des doublons, index patient | Détection et fusion tracée de doublons (NAM, nom, naissance) | File des doublons, fusion | — | US-402 | Lots B1 ✅ (fiche), B5 ⛔ (doublons, QR-24) |
| 19 | **FONC-P01** Demande de services, triage | ❌ | Tout | Demande (canal, motif, priorité), complétude, workflow (item 9) | Guichet : réception, triage, file par priorité | — | US-401 | Lot C1 ✅ (demandes, file, listes d'attente) |
| 20 | **FONC-P03** Évaluations standardisées | ❌ | OEMC / ISO-SMAF | Évaluation = formulaire versionné (item 8) signé | Saisie, signature, historique | Saisie à domicile (via l'item 23) | US-403 | Lot A3 🔄 (formulaires) puis A4 (signature) |
| 21 | **FONC-P04** PI / PII / PSI | ❌ | Tout | Plan (objectifs, moyens, responsables, révisions) | Élaboration et révision du plan | Consultation du plan par l'usager | US-404 | Lot D1 ✅ (plans versionnés) |
| 22 | **FONC-P05** Planification des visites | ❌ → 🟡 | Tout | Agenda, récurrence, réaffectation, détection des conflits | Agenda du coordonnateur | — | US-405 | E1 ✅ (disponibilités, ADR-0033); E2 ✅ (agenda, récurrence, conflits, ADR-0040); réaffectation : E3 ⏳ |
| 23 | **FONC-P06** Terrain hors ligne | ❌ → 🟡 | Chiffrement natif sur appareil, formulaires hors ligne, MDM | API de synchronisation par lots idempotents (SLO-5) | — | **Application intervenant** : tournée du jour, documentation de visite hors ligne chiffrée, synchronisation sans perte | US-406, US-407 | Lot F ✅ (ADR-0050) |
| 24 | **FONC-P07** Notes : signature, cosignature, verrouillage | 🟡 | Signature, cosignature, verrouillage | Signature et cosignature selon le rôle exigé par la règle du type de document (ADR-0041 : la profession est consignée, non décisive); verrouillage par empreinte | Signature et cosignature à l'écran | Signature de la note de visite | US-408 | Lot A4 ✅ (plans, fiches); D2 ✅ (addenda, corrections); source « note » à ajouter au registre des types signables |
| 25 | **FONC-P10** Fin d'épisode, transfert | 🟡 | Transfert inter-équipe | Transfert d'épisode (workflow), motif référentiel | Action de transfert | — | US-411 | Lot E3 ✅ (transfert de charge); transfert d'épisode entre équipes à faire |
| 26 | **FONC-P08** Statistiques I-CLSC | ❌ | Tout | Saisie des statistiques; extraction au format I-CLSC | Saisie et lot de transmission | Saisie en fin de visite | US-409 | Lot J ⛔ (QR-24) |
| 27 | **FONC-P09** Services d'aide, fournitures | 🟡 | Services d'aide, EÉSAD, fournitures | Services et fournitures rattachés au plan | Gestion des services | — | US-410 | Lots G, I ⏳ |
| 28 | **FONC-P12** Indicateurs SAD | 🟡 | Attente, délais, visites réalisées | Indicateurs calculés (demandes, visites) | Tableau de bord SAD | — | US-413 | Lots C1 ✅, K1 ✅ (filtres, vues, détail), K ⏳ |

---

## Écarts transverses de qualité relevés

| Écart | Volet | Traitement |
|---|---|---|
| L'application mobile n'a **aucun test unitaire** (`npm test` affiche un message et sort) : la porte de 96 % ne la mesure pas | Mobile | US-312 : Jest + couverture agrégée; chaque item touchant le mobile ajoute ses tests |
| 11 classes du serveur sous 96 % (branches inaccessibles) | Serveur | Décision attendue : exclusion nominative motivée ou retrait de la garde |
| MSI (mutation) non mesuré | Tous | US-312 : PIT (serveur), Stryker (web, mobile) |

## Journal de traitement

| Date | Item | Résultat |
|---|---|---|
| 2026-11-17 | Re-validation | DYN-02 rétrogradée ✅ → 🟡; 7 ✅ · 21 🟡 · 16 ❌ · 2 ⚪ |
| 2026-11-17 | Pièces | Contrat, Régie et Formulaire convertis en Markdown à côté de leur PDF, pour la recherche (le PDF fait foi) |
| 2026-11-17 | 1 — FONC-T06, DYN-09 | `GET /api/navigation` (web et mobile); menu, garde de route et onglets mobiles filtrés par modules actifs. DYN-09 ❌ → 🟡; FONC-T06 reste 🟡 (sous-parties d'écran). Tests : domaine 6, application 3, PostgreSQL 2, Karma 9, e2e web 2, e2e mobile 1 |
| 2026-11-17 | 2 — DYN-02 | Permissions, référentiels et schéma de réglages déclarés par chaque module; réglages par établissement validés par le domaine (table `tenant_module_reglage`), formulaire généré du schéma, catalogue enrichi. DYN-02 🟡 → ✅. Seul `ia-assistance.moteur` est déclaré : un réglage n'est déclaré que lorsqu'un cas d'utilisation le lit (DYN-05). Tests : domaine 10, application 4, PostgreSQL 2, Karma 5, e2e 2 |
| 2026-11-17 | 3 — DYN-03, FONC-T03, FONC-T04 | Moteur de référentiels (domaine, API, écran, composant de sélection), type d'intervention migré (Liquibase 037 : semence des établissements, reprise des notes, clé étrangère), test-cliquet des énumérations (plafond 20). DYN-03 ❌ → 🟡, FONC-T03 ❌ → 🟡, FONC-T04 🟡 → ✅. Code mort retiré : `chargeParType` |
| 2026-11-17 | 4a — DYN-04, FONC-T01 | Rôles d'établissement (domaine, Liquibase 038, API, écran `/roles`), 9 rôles de départ équivalents aux rôles codés, permissions résolues par requête, 3 fonctions migrées (rôles, référentiels, journal) ; `PermissionsDesModelesTest` vérifie l'équivalence et plafonne `exigerUnDes` à 113. DYN-04 ❌ → 🟡 |
| 2026-11-17 | 5 — DYN-05 | Paramètres déclarés par les modules, fixés et datés par l'établissement, historique en ajout seul (Liquibase 039), écran `/parametres`; deux consommateurs réels : politique des mots de passe (≥ 12) et période par défaut du journal. DYN-05 ❌ → 🟡 |
| 2026-11-17 | 6 — DYN-01 | Cycle de vie du tenant (préparation, service, suspension, clôture), contrat (lot, dates, options, région canadienne autorisée), plafond de licences avec alerte appliqué à l'ouverture et à la réactivation des comptes (Liquibase 040). DYN-01 🟡 → ✅ |
| 2026-11-17 | Parallélisation | Deux agents en arbres isolés : élément 10 (journal inaltérable) et élément 15 (gouvernance de l'IA); fusion et vérification complète par l'intégrateur |
| 2026-11-17 | 7 — DYN-06 | Modèles capturés d'un établissement pilote et appliqués à d'autres, idempotents, rapport conservé (module socle `modele`, Liquibase 043). Aucun contenu inventé : un modèle vient d'un paramétrage éprouvé. DYN-06 ❌ → 🟡 |
| 2026-11-17 | 10 — FONC-S02, FONC-T02 | (agent, fusionné) Chaînage d'empreintes et vérification d'intégrité (ADR-0013, Liquibase 041, déclencheur d'ajout seul), export CSV, journal plateforme (`@EtablissementVise`), test d'absence de suppression physique; écran journal. FONC-S02 🟡 → ✅, FONC-T02 🟡 (preuve ajoutée, écart des transitions réécrites rendu visible) |
| 2026-11-17 | 15 — FONC-S13 | (agent, fusionné) Registre des autorisations d'IA (ajout seul, Liquibase 042), garde d'activation et d'usage d'`ia-assistance`, registre des usages, écrans exploitation et établissement. Continuité : établissements déjà actifs signalés, aucune autorisation fictive. FONC-S13 reste 🟡 (interprétation hors garde) |
| 2026-11-17 | 8 — DYN-07, FONC-T05 | Moteur de questionnaires généralisé plutôt que dupliqué : destination usager ou intervenant, champ tiré d'un référentiel (options copiées puis figées), saisie de l'intervenant au dossier relue avec sa version, rendu générique web et mobile. Défaut corrigé : les versions publiées n'étaient pas cloisonnées par établissement (Liquibase 044). DYN-07 🟡 → ✅; FONC-T05 reste 🟡 |
| 2026-11-17 | 11 — FONC-S03, S04, T07 | (agent, fusionné) Export complet en flux (ZIP, CSV par table, dictionnaire tiré des commentaires PostgreSQL, manifeste SHA-256), registre des demandes avec délai et remise inscrite par l'export, écran `/donnees` (Liquibase 045). À la fusion : commentaires du dictionnaire pour 044 et 046 (Liquibase 047), tables filles de sécurité classées, versions publiées filtrées par leur établissement. S03, S04, T07 🟡 → ✅ |
| 2026-11-17 | 14 — FONC-S08 | (agent, fusionné) Registre des événements de sécurité en ajout seul (déclencheur PostgreSQL), signalement aux six rubriques, délai mesuré, détection sous seuils paramétrés et qualifiée, rapport post-événement (Liquibase 046). S08 🟡 → ✅ |
| 2026-11-17 | 9 — DYN-08 | Machine à états déclarative versionnée par établissement (ADR-0011), validée à la publication, en ajout seul (Liquibase 048); appliquée aux tâches, qui retiennent leur version et dont chaque action décide par la permission configurée; écran `/cycles-de-vie`; adresses `demarrage`, `achevement`, `annulation` remplacées par `transitions/{code}`. DYN-08 ❌ → 🟡 |
| 2026-11-17 | 12 — FONC-S05 | (agent, fusionné) Échéance de 30 jours (Contrat 10.06) fixée à l'engagement de la clôture, paquet de fin de contrat produit par l'exploitation, remise consignée, accusé de l'organisme sur empreinte SHA-256 (page publique : l'établissement en clôture n'a plus de session), clôture refusée sans remise (Liquibase 049). S05 ❌ → ✅ |
| 2026-11-17 | 16 — FONC-S12 | (agent, fusionné) Version servie depuis la construction, notes de livraison vérifiées contre l'historique git, inventaire de référence des fonctions offertes dont tout retrait exige une décision consignée, écran « Nouveautés », version dans Mon compte mobile. À la fusion : retrait des adresses demarrage/achevement/annulation consigné avec sa décision (DYN-08). S12 🟡 → ✅ |
| 2026-11-17 | 13 — FONC-S06, S07 | (agent, fusionné) Instruction de destruction (usager, ou établissement clôturé à la fin du contrat + 60 jours), effacement SQL transactionnel vérifié par recomptage et empreintes, journal d'effacement conservé 3 ans, attestation annexe C fidèle (aucune réécriture NIST 800-88 déclarée), levée encadrée des verrous en ajout seul pour la seule fin de contrat (Liquibase 051). À la fusion : les cycles de vie (048) s'effacent sous la même levée (Liquibase 052). S06, S07 ❌ → 🟡 |
| 2026-11-17 | 17 — FONC-S10 | (agent, fusionné) Mode d'emploi par module servi selon les modules actifs et les écrans ouverts, aide contextuelle par écran web, aide mobile, guide du formateur généré, cliquet : tout écran de la navigation a sa section. À la fusion : sections des écrans Cycles de vie, Nouveautés et Destruction (×2) écrites, section des tâches mise à jour (actions du cycle de vie). S10 🟡 → ✅ |
| 2026-11-17 | 3 — DYN-03 | Export et import CSV des référentiels : tout ou rien, aperçu ligne par ligne (créée, modifiée, inchangée, refusée et pourquoi), simulation, rien ne se supprime; séparateur déduit (tableur français); formules neutralisées puis restaurées. Reste : migration des énumérations |
| 2026-11-17 | 7 — DYN-06 | (agent, fusionné) Formulaires (dernière version publiée → brouillon dans la cible, sans droit d'usage) et cycles de vie (publiés si la cible suit le défaut) ajoutés aux modèles par volets de module, suite de contrat commune; modèle choisi à l'inscription. Refus démonstration/production non fondable sans donnée. DYN-06 🟡 → ✅ |
| 2026-11-17 | 4 — DYN-04, FONC-T01, DYN-09 | (agent, fusionné) 100 vérifications par rôle codé migrées en permissions (cliquet à 0), 24 permissions déclarées, adresses ouvertes aux rôles personnalisés; portée d'équipe d'un rôle personnalisé (Liquibase 053) sur le traitement des alertes; 14 écrans décidés par permission, menu et gardes suivant la navigation servie. DYN-04 🟡 → ✅ |
| 2026-11-17 | 3 — FONC-T03 | `VoieDAdministration` migrée en référentiel `voie-d-administration` (module dossier-sante) : la médication référence la valeur par son identifiant, libellés FR/EN, données existantes rattachées sans perte (Liquibase 055), liste à l'écran tirée du référentiel. Plafond des énumérations à migrer 20 → 19 |
| 2026-11-17 | 3 — FONC-T03 | `TypeDeConsultation` et `VoieDeTemperature` migrées en référentiels `type-de-consultation` et `voie-de-temperature` (module dossier-sante) : la consultation référence ses valeurs par identifiant, la règle « une température porte sa voie » suit la nouvelle colonne, données existantes rattachées sans perte (Liquibase 058), listes de l'écran tirées des référentiels (la voie garde son option vide). Plafond 19 → 17 |
| 2026-11-17 | 8 et 5 — FONC-T05, DYN-05 | (agent, fusionné) Rôles et réglages de modules versionnés : version signée et immuable à chaque changement, attributions inscrites (Liquibase 057, déclencheurs en ajout seul, levée encadrée à la destruction de fin de contrat); historique à /roles et au dialogue de réglages. Fuseau de l'établissement en paramètre typé, lu par les dates d'effet et le journal; numérotation non fondée. FONC-T05 🟡 → ✅; DYN-05 reste 🟡 |
| 2026-11-17 | 4 — FONC-T01, DYN-09 | (agent, fusionné) Portée d'équipe sur la file d'alertes, la cohorte, les tâches et le dossier de télésuivi, par clause de requête; 11 écrans de plus décidés par permission (26 au total), interventions/charge et taches/compteurs alignés sans rien rouvrir; restent par rôle /utilisation, /rapports, /console-objets. FONC-T01 et DYN-09 restent 🟡 |
| 2026-11-18 | 3 — FONC-T03 | `Profession` migrée en référentiel `profession` (module identite) : attributs `estGenerique` (la précision remplace le libellé; valeur montrée par un profil vierge) et `estSoignante` (affichage seul), profils existants rattachés sans perte (Liquibase 061), `GET /api/profils/professions` retiré au profit de `/api/referentiels/profession` (web et mobile). `OrigineTache` et `SourceUsager` reclassées : provenances posées par le code, non migrées. Plafond 17 → 14 |
| 2026-11-18 | Devis | Grille convertie (181 critères) et état critère par critère ([10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md)); questions révisées |
| 2026-11-18 | Lot A1 — Devis 1.3, 12.1 | (agent, fusionné) Territoires et unités désactivables, programmes, services et types d'unité en référentiels, rattachements, paramètres par territoire et par unité, charge des territoires (ADR-0024, Liquibase 071). 1.3 et 12.1 ✅ |
| 2026-11-19 | Lot TI 1-2 — Devis 18.x | (agent, fusionné) Fournisseur OIDC par établissement (JWKS, PKCE, nonce), connexion institutionnelle exigée, accès locaux inventoriés, MFA imposée aux comptes privilégiés, inactivité, revalidation, réauthentification des actions sensibles, limitation de débit (ADR-0025, Liquibase 072). À la fusion : boîte de confirmation rendue seulement à l'ouverture (17 scénarios e2e). 9 critères 18.x ✅ |
| 2026-11-19 | Tâches | Faire avancer une tâche exige la portée d'équipe, comme la réassigner (écart d'ADR-0023 fermé) |
| 2026-11-19 | Lot B1 — Devis 3.2 à 3.5 | (agent, fusionné) Fiche usager SAD, recherche sur sept critères, versions de la fiche en ajout seul, consignes de sécurité en bandeau (ADR-0026, Liquibase 073). 3.2 et 3.3 ✅; 3.5 ❌ → 🟡 |
| 2026-11-19 | Lot TI 15 — Devis 20.3, 21.x | (agent, fusionné) Moteur d'IA retenu par établissement, verrou de souveraineté au démarrage et à l'usage, fiches et inventaire exportés (ADR-0027, Liquibase 074) |
| 2026-11-19 | Lot TI 10 — Devis 16.18 | (agent, fusionné) Finalités de consentement en référentiel, preuve et révocation en ajout seul, vérification par les rappels, l'appairage, la réception des trames et l'accès des milieux de vie (ADR-0028, Liquibase 075). 16.18 reste 🟡 |
| 2026-11-19 | Lot C1 — Devis 2.1 à 2.5 | (agent, fusionné) Demandes de services sur le moteur de cycles de vie, file et compteurs, jalons et rapport des délais, orientation interne, listes d'attente (ADR-0029, Liquibase 076). 2.1, 2.2, 2.5 ✅; 2.3, 2.4 🟡 |
| 2026-11-19 | Lot D1 — Devis 4.2, 4.11 | (agent, fusionné) Plans d'intervention typés, versions complètes en ajout seul, comparaison écrite entre deux versions (ADR-0030, Liquibase 077). 4.11 ✅; 4.2 🟡 |
| 2026-11-19 | Planificateur | Les 70 critères fonctionnels du Devis planifiés par lot, story et statut; vague 3 rattachée aux lots |
| 2026-11-19 | Lot TI 11 | Intégré et vérifié sur develop (Maven, Karma 553, e2e 841, exigences 237); types de plan et responsables possibles classés lectures sans usager |
| 2026-11-19 | Lot TI 9 — Devis 16.19, 16.14 | (agent) Calendrier de conservation par catégorie en référentiel, versions datées sans durée semée, gel motivé, épuration proposée par l'ordonnanceur et approuvée par une autre personne via le moteur de destruction, rapport d'exécution, journal épuré par son début sous ancre vérifiable (ADR-0036, Liquibase 082). 16.19 ❌ → 🟡; 16.14 reste 🟡 |
| 2026-11-19 | Lot K1 — Devis 11.2, 11.3, 11.4 | (agent, en intégration) Filtres et tri des rapports sur leurs colonnes déclarées, vues enregistrées et partagées (paramètres seulement), détail nominatif du rapport des délais sous la portée des demandes et journalisé, dictionnaire de données consultable et téléchargeable, dictionnaire des interventions et des services avec correspondances datées (ADR-0034, Liquibase 081). 11.2 et 11.4 🟡 → ✅; 11.3 reste 🟡 (exploitation autonome : question à l'organisme) |
| 2026-11-19 | Lot TI 12 — Devis 16.7 | (agent) Accès de soutien demandé par l'exploitation (motif, billet, portée fermée, durée bornée par le plafond de l'établissement), approuvé, refusé ou révoqué par l'établissement, expiré de lui-même et vérifié à chaque requête, bandeau pour l'administration, actes rattachés à l'accès et versés au journal chaîné de l'établissement (ADR-0037, Liquibase 083). 16.7 🟡 → ✅ |
| 2026-11-19 | Lot TI 16 (15.3, 22.2) — Devis 15.3, 22.2 | (agent) Notes de version en base rédigées par l'exploitation : rubriques nouveautés, modifications, impacts connus, actions attendues, par public (utilisateurs, administrateurs); brouillon puis publiée avant la date d'effet, figée, lue « À venir » dans Nouveautés (écran /exploitation/notes-de-version, 4 adresses, GET /api/nouveautes enrichie). Export complet aussi en JSON Lines typé, au manifeste et au dictionnaire (format /2), réimport vérifié sur PostgreSQL réel (ADR-0038, Liquibase 084). 15.3 🟡 → ✅; 22.2 🟡 → ✅; 19.13 hors lot |
| 2026-11-19 | Lot A4 — Devis 4.8 (4.2, 16.13) | (agent) Signature, cosignature et approbation des documents cliniques : règles versionnées et datées par type de document (signature requise, rôle cosignataire, rôle approbateur; jamais rétroactives), version de plan et fiche de formulaire signables par leur auteur seul après une preuve d'identité par acte, contenu figé par empreinte SHA-256, cosignature puis approbation par une autre personne du rôle exigé, refus motivé, file à cosigner/approuver à portée d'équipe, panneau « Signature » sous le plan et la fiche, écran des règles (ADR-0041, Liquibase 087, 8 adresses, 5 permissions, 8 actes journalisés). 4.8 ❌ → 🟡 (niveau LCCJTI, notes D2, décisions à valider); 4.2 reste 🟡; 16.13 reste 🟡 (signature faite) |
| 2026-11-19 | Décision | 15.3, 16.7 et 22.2 laissés 🟡 tant que leur preuve documentaire n'est pas produite (exemple de fiche, processus d'accès de soutien et bastion, exemple d'export) |
| 2026-11-19 | Lot D2 (US-421) — Devis 4.1, 4.6, 4.7 | (intégré) Champs d'exercice (référentiel « profession ») reconnus aux comptes par l'administration, registre en ajout seul; règle par type de note et par formulaire (champs autorisés, motif de correction exigé par défaut) vérifiée au serveur à la consignation, la rectification, l'addenda, la saisie et la correction de fiche; types et formulaires permis seuls proposés; addenda distinct; note tardive signalée au seuil `dossier-sante.noteTardiveApresMinutes` (défaut de produit 24 h); correction des fiches par une fiche nouvelle liée. Écran /regles-de-consignation, 8 adresses nouvelles, 6 modifiées, permission `identite.exercice.administrer` (ADR-0039, Liquibase 085, BDD US-421 domaine, application et points d'entrée). 4.6, 4.7 🟡 → ✅ (démonstration e2e et actes au journal); 4.1 reste 🟡 (plans et mesures sous leur seule permission) |
| 2026-11-19 | Lot E2 — Devis 5.2, 5.3, 5.8 | (agent) Interventions planifiées uniques ou récurrentes (règle bornée RFC 5545 restreinte, horizon d'un an, occurrences matérialisées au fuseau de l'établissement), service, mode, priorité, lieu, durée, fenêtre, compétences requises (référentiels `mode-d-intervention`, `priorite-d-intervention`, `competence`), rattachement facultatif à une demande ou à un plan; contrôles à l'assignation (chevauchement, indisponibilité via le port E1, compétence, permission) avertissant ou bloquant selon les paramètres du module, avertissements acceptés consignés avec leur motif (ajout seul, déclencheur); déplacement et annulation par occurrence; agenda unifié jour/semaine par intervenant et par équipe, participants multiples. Module `planification`, ADR-0040, Liquibase 086, écran `/agenda`, BDD US-405 (domaine 12, application 8, points d'entrée 40). 5.2, 5.3, 5.8 ❌ → ✅; FONC-P05 ❌ → 🟡 (réaffectation : E3) |
| 2026-11-20 | Lot B2 (US-417) — Devis 3.4, 3.6 | Chronologie unifiée et historique du dossier assemblés à la lecture par sources déclarées, chaque rubrique sous ses droits (ADR-0042, Liquibase 088 : index). 3.4 🟡 → ✅; 3.6 reste 🟡 (filtres service et acte réalisé) |
| 2026-11-20 | Lot G (US-422) — Devis 7.1 à 7.6, 9.1, 2.3 | Service rendu par occurrence en versions en ajout seul, justification par nature, correction approuvée par une autre personne, deux mécanismes de confirmation, rapprochement autorisé / planifié / rendu, première intervention constatée (ADR-0043, Liquibase 089). 7.1, 7.2, 7.3, 7.5 ❌ → ✅; 7.4, 7.6 ❌ → 🟡; 9.1 reste ❌ |
| 2026-11-20 | Lot TI 14 — Devis 13.11, 16.3, 16.4, 16.5, 14.7 | (agent) Nomenclature CycloneDX 1.6 : profil Maven `sbom` (cyclonedx-maven-plugin 2.9.1), scripts npm `sbom` (cyclonedx-npm 7.0.1, verrou seul), repli hors ligne testé (19 essais, 100 % des lignes) et `outils/produire-sbom.sh [--reseau]`; profil `vulnerabilites` (Dependency-Check 12.1.3, CVSS ≥ 7 : 0 sur l'API), `audit:vulnerabilites` (npm : 1 paquet élevé interface, 15 mobile), `.github/dependabot.yml`, workflow `securite-chaine-de-livraison.yml` (Trivy); politique des vulnérabilités et correctifs (≤ 21 jours, mesure compensatoire), registre avec exemple de rapport, processus de changement (ADR-0046). 13.11, 14.7, 16.3, 16.4, 16.5 📄 → 🟡. Vérifié : `mvn -o -q clean verify` vert (836 essais du démarrage), Karma 867/867 (lignes 97,5 %), générateur 19/19 |
| 2026-11-20 | Lot E4 (US-413) — Devis 5.9, 5.10 | (agent) Charge de travail planifiée contre réalisée par équipe et par intervenant (période ≤ 92 jours, territoire de résidence, type d'activité), lue par un port sur la planification et les services rendus; attributions datées d'un usager à un intervenant en ajout seul (rôle `role-aupres-de-l-usager`, pivot exclusif), historique, charge par intervenant comparée à la cible du port d'attache, répartition par territoire et par programme (ADR-0045, Liquibase 091). 5.10 🟡 → ✅; 5.9 reste 🟡 (heures directes non distinguées : aucune donnée) |
| 2026-11-20 | Lot TI 17 — Devis 23.5, 23.10 | (agent) Relais TURN sur 443/TLS : coturn distinct, TLS seul, borné au seul serveur média (`docker-compose.relais.yml`, hors pile par défaut); identifiants éphémères (HMAC-SHA1, 4 h, propres au participant) calculés par l'API sous `TELESOIN_RELAIS_SECRET` et remis avec le jeton d'appel au seul participant admis (`RelaisTurn`, `EmetteurJetonAvecRelais`, `AccesRelaisMedia`), démarrage refusé sans adresse `turns:…:443`; le client web les passe en `rtcConfig.iceServers`, rien sinon. Fiche réseau et déclaration 23.5 (`02_architecture/11_fiche_reseau_et_securite_des_postes.md`), ADR-0048. 23.5, 23.10 📄 → 🟡 : aucun essai réel derrière un pare-feu 443 possible ici; 443 public du relais, domaine et certificat dépendent de l'hébergeur |
| 2026-11-20 | Lot I (US-424) — Devis 2.4, 8.1 à 8.6 | (agent) Répertoire des partenaires en versions (types EÉSAD, RPA, RI, RTF, autre fournisseur; règles par type `accesAuPortail`, `confirmeLesServices`), ententes de base, comptes rattachés au rôle `ROLE_TS_PARTENAIRE`, orientation vers un partenaire autorisé dont l'acceptation confie un mandat (titre d'accès borné par le consentement « partenaires »), messages et signalements en ajout seul, confirmation par le partenaire (mécanisme de plus, ADR-0043), avis du portail (ADR-0047, Liquibase 092). 2.4 🟡 → ✅; 8.1 ❌ → ✅; 8.4, 8.5, 8.6 ❌ → 🟡; 8.2, 8.3 restent 🟡 (pièces jointes, envoi externe, provisionnement) |
| 2026-11-20 | Lot TI 13 — Devis 17.5, 13.8, 14.4, 19.2 | (agent) Sessions HTTP partagées en base (Spring Session JDBC 3.5.7, Liquibase 093, témoin `JSESSIONID` conservé; exclues des profils `dev` et `test-postgres`), verrou ShedLock 6.10.0 sur les 6 tâches planifiées + la purge des compteurs (table `verrou_ordonnanceur`, horloge de la base), quotas par client (`RateLimit-*`, 429 + `Retry-After` + `ProblemDetail`) et freins d'authentification comptés en base (`compteur_de_debit`, clé condensée), version par en-tête `Api-Version` (adresses inchangées), métriques Prometheus par point d'entrée sous jeton (`/actuator/prometheus`), `readiness` avec la base, validité des sessions temps réel relue au magasin; règles SLI/alertes et sonde synthétique (`outils/supervision/`), doc `02_architecture/11` (sources du rapport mensuel, aucune valeur inventée); ADR-0049. Dépendances téléchargées une fois (réseau disponible), construction hors ligne ensuite. 14.4 📄 → 🟡; 13.8, 19.2 restent 🟡; 17.5 reste 🏗️. Vérifié : `HauteDisponibiliteSurPostgresTest` (deux applications sur une même base : session ouverte sur A servie et fermée sur B, verrou, tâche, quota partagés, métriques, sondes), contrat du compteur sur mémoire et PostgreSQL; `mvn -o -q clean verify` vert (1 989 essais, lignes 99,84 %, branches 97,20 %), Karma 867/867 (lignes 97,51 %); sonde synthétique jouée contre une instance locale (succès, puis échec 401 sur mot de passe faux). Reste : diffusion temps réel entre instances, authentification système à système, registre d'incidents, infrastructure de l'hébergeur |
| 2026-11-20 | Livrables 📄 — Devis partie B | (agent) Huit documents fondés sur le seul dépôt, chacun ouvert par « critère → section → preuve » et clos par ses points à fixer : `05_gouvernance/10` gouvernance, RACI d'exploitation sur 14 domaines, tiers et guichet unique, composante locale, composantes et soutien, interfaces; `11` plan d'implantation et migration; `12` soutien, escalade, incidents de sécurité, MCO, préavis 20/30 jours; `13` accès privilégiés, inventaire des comptes et secrets, avis de vulnérabilité; `14` formation et transfert (guide du formateur généré); `15` déclaration de l'IA (fiches tirées des libellés livrés); `16` propriété, changements de localisation, registre des dépendances, plan de sortie; `17` architecture client et matrice canal × appareil × hors ligne. 37 critères 📄 → 🟡; restent 📄 : 14.4 (lot TI 13), 16.1, 16.2, 19.13 (lot TI 16). Écarts relevés sans modifier de code : sel de pseudonymisation de développement non refusé en `prod`, clé média `devkey` en repli dans `docker-compose.yml`, aucun amorçage du compte d'exploitation en production, feuille de route interne au-delà du 31 mars 2027. Points à fixer : questions § I (Q-13.1 à Q-23.4) |
| 2026-11-20 | Lot E3 (US-411, US-420) — Devis 2.7, 5.5, 5.11, 5.12 | Remplacement d'un intervenant sur ses occurrences à venir (indisponibilités signalées, remplaçants avec conflits, motif au référentiel, retrait en ajout seul), suspension des services d'un usager — tous ou par service — avec occurrences tenues et reprise, transfert de charge après aperçu (occurrences, tâches, demandes par leur module, port `ChargeDUnAutreModule`), en une transaction avec rapport; écran `/continuite`, aide, libellés des motifs (ADR-0044, Liquibase 090). 2.7, 5.5, 5.11 🟡 → ✅; 5.12 ❌ → 🟡 (plans d'intervention et épisodes à ajouter). 5.6 et 5.7 restent 🟡, hors du lot. |
| 2026-11-20 | Lot F (US-406, US-407) — Devis 6.4, 6.8, 6.9 (16.11, 23.9) | (agent) Module « terrain » : `GET /api/terrain/tournee` (paquet minimisé : visites du jour et des jours réglés, nom, lieu de prestation, consignes et plans en vigueur, listes de saisie, échéance `expireA`) et `POST /api/terrain/synchronisations` (lot de 1 à 100, idempotent par identifiant client, version optimiste; conflit conservé au serveur avec tâche `SYNCHRONISATION` pour l'équipe; rejeu par les cas d'utilisation des services rendus et des notes, dans une transaction), Liquibase 094 `operation_de_terrain` en ajout seul, ADR-0050. Mobile : onglet « Ma tournée » (rôle intervenant), coffre AES-GCM à clé au trousseau avec refus par défaut, file persistée, états visibles, effacement à l'échéance, à la déconnexion et après accusé. 6.4, 6.8, 6.9 ❌ → 🟡; 16.11 ❌ → 🟡; 23.8 reste ❌ (MDM, question ouverte), 23.9 et 23.6 restent 🟡; FONC-P06 ❌ → 🟡 |
| 2026-11-20 | Lot E6 (US-411) — Devis 5.7 | (agent) Tâche ponctuelle (existante : instance unique sans récurrence, échéance obligatoire, `POST /api/taches`) : la transition qui l'achève (nature « Faite ») exige une note de réalisation — constat (2 000 caractères), durée réelle (1 à 1 440 min, facultative), date et heure au fuseau de l'établissement (jamais dans le futur), auteur — portée par la ligne d'historique en ajout seul (Liquibase 096, contrainte `ck_tache_transition_realisation`, déclencheur de 067), sans adresse nouvelle; section « Documenter la réalisation » dans le flux de `/taches`, erreurs en clair, « Réalisation » à l'historique; aide et guide régénérés; ADR-0052. 5.7 🟡 → ✅. Vérifié : `mvn -o -q clean verify` vert (2 189 essais, lignes 99,83 %, branches 97,28 %), Karma 898/898 (lignes 97,58 %), Playwright `ecrans-du-lot-g.spec.ts` 51/51 (axe-core et mise en page : note ouverte, refus affiché). Reste : rattachement à l'intervention planifiée du jour; à valider : note exigée de tout achèvement |
| 2026-11-20 | Lot E5 (US-411, US-402) — Devis 5.6, 3.5 | (agent) Suivi des interventions d'une équipe (module `services-rendus`, permission `services-rendus.interventions.suivre`, acte `SUIVRE_LES_INTERVENTIONS`) : état dérivé par une règle du domaine — le dernier constat en vigueur du service rendu prime, sinon annulation, suspension, absence de participant —, décompte par état, filtres par état et par intervenant, période ≤ 92 jours; planification lue par le port `InterventionsASuivre`; consignes de sécurité en vigueur jointes à chaque occurrence de l'agenda et à chaque ligne du suivi par le port `ConsignesEnVigueur` (sur `GererLesConsignesDeSecurite.enVigueurPour`); écran `/suivi-des-interventions`, aide, guide et inventaire régénérés (ADR-0051, sans table). 5.6 🟡 → ✅; 3.5 reste 🟡 (route du lot H, règle « intervention à deux ») |
| 2026-11-21 | Lot B4 (US-419) — Devis 3.8 | (agent) Export complet du dossier d'un usager : `GET /api/registre-usagers/{id}/dossier/export`, bouton « Exporter le dossier » de la fiche. Permission propre `usager.dossier.exporter` (module `usager`, modèle « Pilotage clinique »), 404 hors établissement, portée d'équipe, acte `EXPORTER_LE_DOSSIER_D_UN_USAGER` (en fin d'`ActeJournalise`, clinique). Rubriques lues par les sources de la chronologie (ADR-0042), garde `estLisible` ajoutée aux deux ports et éprouvée par un test de contrat contre chaque réalisation; tout ou rien par rubrique; exclusions dites (module inactif, droit manquant, pièces jointes non tenues). Archive ZIP : PDF lisible (OpenPDF, police incorporée, non PDF/A), JSON par rubrique (ni FHIR ni CDA), manifeste SHA-256; empreinte de l'archive en en-tête. ADR-0054; aucune Liquibase. 3.8 reste 🟡 (format d'archivage : question 3.8). |
| 2026-11-21 | Lot E7 (US-402) — Devis 3.5 | (agent) Règle « intervention à deux » : attribut booléen `exigeDeuxIntervenants` du référentiel `categorie-de-consigne-de-securite`, semé à vrai sur la seule « Intervention à deux » (Liquibase 098 le sème aussi aux établissements déjà semés, élargit la contrainte de nature et ajoute `avertissement_accepte.consignes`); port `ConsignesExigeantDeuxIntervenants` du module `usager` (consignes non retirées, jugées au jour de l'occurrence; texte tu à qui ne peut pas lire les consignes); nature `DEUX_INTERVENANTS_REQUIS` ajoutée en fin, paramètre `conflitDeuxIntervenants` **bloquant par défaut**, levée à l'assignation, au remplacement, au transfert de charge et au déplacement quand l'occurrence n'aurait qu'un participant; chaque nature porte désormais sa vérification et son libellé (le `switch` de l'agenda et l'enchaînement des `if` retirés, comportement inchangé). Aucune adresse ni écran nouveaux : le conflit s'affiche dans le flux de l'agenda; aide de la planification, de la fiche et des référentiels, guide régénéré; ADR-0055. 3.5 reste 🟡 (route du lot H ⛔); statut d'exécution ⏳ → ⛔ |
| 2026-11-21 | Lot D4 (US-421) — Devis 4.5, 4.9 | (agent) Brouillon de note d'intervention (`BrouillonDeNote`, table `note_brouillon`) : enregistré au serveur (1,5 s après la frappe, à la sortie d'un champ, sur demande), « Mes brouillons » par son seul auteur (404 pour les autres), inscription explicite par `DocumenterUneIntervention.preparer` (mêmes règles que la consignation, note et clôture dans une transaction), suppression par l'auteur; clos, il est figé (déclencheur `brouillon_de_note_clos_fige`) et vidé de son texte. Dialogue accessible avant de quitter le dossier avec une saisie non enregistrée (garde `canDeactivate`), `beforeunload` à la fermeture de l'onglet. Mobile : note de terrain en cours au coffre (entrée `brouillons`), chiffrée avec trousseau, mémoire seule sinon (cas actuel, dit à l'écran). Gabarits de notes (`GabaritDeNote`, table `gabarit_de_note`, versions en ajout seul) ciblés par l'`Applicabilite` des formulaires, administrés à l'écran des questionnaires. 9 adresses sous `/api/interventions`; actes `REDIGER_UN_BROUILLON_DE_NOTE`, `CONSULTER_LES_BROUILLONS_DE_NOTE`, `DEFINIR_UN_GABARIT_DE_NOTE` en fin d'énumération. ADR-0057, Liquibase 100. 4.5 et 4.9 restent 🟡 (trousseau natif; plans du lot D1). |
| 2026-11-21 | Critère 2.3 — preuve du filtre par territoire | L'écart restant de 2.3 était déjà comblé : première intervention constatée d'après le premier service rendu (lot G), filtre de colonne des rapports (lot K1). Ajout de la preuve à l'écran (`rapports-et-vues.spec.ts` › 2.3 : délais d'un territoire, axe-core et quatre largeurs). 2.3 🟡 → ✅ |
