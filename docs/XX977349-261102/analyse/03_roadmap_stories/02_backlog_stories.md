# Backlog — épopées, stories et ADR

> Révision 2026-11-16. Remplace les stories ST-01 à ST-16 (correspondance au §5).
> Chaque story a sa fiche d'analyse dans [stories/](stories/) : besoin, règles, données, API, écrans,
> BPMN, critères d'acceptation Gherkin, tests, impact gitnexus, ADR.
> Priorité : **P0** bloquant AO ou mandat · **P1** nécessaire au premier déploiement · **P2** ultérieur.
> Force : **SOURCE** (Contrat/Régie) · **MANDAT** (tout dynamique) · **PROPOSITION** (à confirmer par le Devis).

## 1. EP-1 — Plateforme et espace super-administrateur

| ID | Story | Force | Prio | Release | Dépend de | ADR | Maquette |
|---|---|---|---|---|---|---|---|
| US-101 | Gérer le registre et le cycle de vie des tenants (agrégat unifié, contrat, région d'hébergement) | MANDAT + SOURCE 16.00 | P0 | R1 | — | 0001, 0002, 0003 | SA-01, SA-02 |
| US-102 | Ouvrir et déléguer le premier compte administrateur d'un tenant | MANDAT | P0 | R1 | US-101 | — | SA-02 |
| US-103 | Publier le catalogue des modules déclaré par le code | MANDAT | P0 | R1 | — | 0005 | SA-03 |
| US-104 | Activer / désactiver un module par tenant (dépendances, date d'effet, configuration) | MANDAT | P0 | R1 | US-101, US-103 | 0005 | SA-02 |
| US-105 | Calculer la navigation et les gardes côté serveur selon modules et permissions | MANDAT | P0 | R1 | US-104, US-204 | 0008 | Toutes |
| US-106 | Gérer les modèles de paramétrage et les appliquer à un tenant | MANDAT | P1 | R2 | US-201, US-204 | 0009 | SA-04 |
| US-107 | Suivre licences, bons de commande et plafonds par tenant | SOURCE 9.04 | P1 | R2 | US-101 | — | SA-05 |

## 2. EP-2 — Paramétrage dynamique du tenant

| ID | Story | Force | Prio | Release | Dépend de | ADR | Maquette |
|---|---|---|---|---|---|---|---|
| US-201 | Déclarer les types de référentiels et le schéma de leurs attributs sémantiques | MANDAT | P0 | R1 | US-103 | 0004, 0006 | — |
| US-202 | Administrer les valeurs de référentiels (CRUD, ordre, désactivation, fr/en, hiérarchie, import CSV) | MANDAT | P0 | R1 | US-201 | 0006, 0017 | TA-01, TA-02 |
| US-203 | Consommer les référentiels partout (API, composant de sélection générique) et migrer les 35 énumérations métier | MANDAT | P0 | R1-R2 | US-202 | 0004, 0006 | — |
| US-204 | Gérer des rôles dynamiques composés de permissions de modules, avec portée | MANDAT | P0 | R1 | US-103 | 0007 | TA-03 |
| US-205 | Gérer les paramètres typés du tenant | MANDAT | P1 | R2 | US-103 | — | TA-04 |
| US-206 | Gérer la structure organisationnelle hiérarchique et datée | MANDAT | P1 | R2 | US-202 | — | TA-05 |
| US-207 | Concevoir et publier des formulaires dynamiques versionnés | MANDAT | P1 | R2 | US-202 | 0010 | TA-06 |
| US-208 | Configurer des cycles de vie (workflows) versionnés | MANDAT | P1 | R2 | US-202 | 0011 | TA-07 |
| US-209 | Configurer gabarits et règles de notification | MANDAT | P2 | R3 | US-208 | — | TA-08 |

## 3. EP-3 — Conformité contractuelle

| ID | Story | Force | Prio | Release | Dépend de | ADR | Maquette |
|---|---|---|---|---|---|---|---|
| US-301 | Journaliser opérations et accès (≥ 12 mois, inaltérable, consultable par l'organisme) | SOURCE 10.12 | P0 | R2 | US-101 | 0013 | CO-01 |
| US-302 | Minimiser, masquer et pseudonymiser selon la finalité | SOURCE 10.23.03 a) | P1 | R3 | US-204 | — | — |
| US-303 | Exporter librement les données du tenant (structuré, dictionnaire, manifeste) | SOURCE 10.09, 10.23.03 d vi | P0 | R2 | US-203 | 0014 | CO-02 |
| US-304 | Produire le paquet de réversibilité de fin de contrat (≤ 30 j) | SOURCE 10.05, 10.06 | P0 | R3 | US-303 | 0014 | SA-06 |
| US-305 | Détruire les données (NIST 800-88) et produire l'attestation (≤ 60 j) | SOURCE 10.23.06 | P0 | R3 | US-304 | 0015 | SA-06 |
| US-306 | Tenir le registre des événements de sécurité et le signalement immédiat | SOURCE 10.23.05 | P0 | R2 | US-301 | — | CO-03 |
| US-307 | Gérer les demandes de soutien P1-P4 et mesurer les délais | SOURCE 10.18-10.19 | P0 | R2 | US-101 | — | CO-04 |
| US-308 | Gérer versions et mises à jour sans retrait de fonctionnalité | SOURCE 10.17, 13.03 d | P1 | R3 | US-103 | — | — |
| US-309 | Intégrer documentation d'utilisateur et aide contextuelle en français | SOURCE 10.15, 10.20, 10.03 | P1 | R4 | — | — | — |
| US-310 | Gouverner l'IA : module désactivé par défaut et registre d'autorisation | SOURCE 10.26 | P0 | R1 | US-104 | 0016 | SA-07 |
| US-311 | Tenir le registre d'hébergement et de sous-traitance (Canada) | SOURCE 10.13, 10.23.04 | P0 | R2 | US-101 | — | SA-08 |
| US-312 | Remonter la porte qualité à 96 % par classe et mesurer le MSI | Standard interne | P0 | R1 | — | — | — |

## 4. EP-4 — Soins à domicile (PROPOSITION, confirmée par le Devis le 2026-11-18)

| ID | Story | Module | Prio | Release | Dépend de | ADR | Maquette |
|---|---|---|---|---|---|---|---|
| US-401 | Recevoir, trier et prioriser une demande de services | `sad-demande` | P1 | R3 | US-207, US-208 | — | SAD-01 |
| US-402 | Identifier l'usager, rapprocher les doublons, gérer proches et milieu de vie | `usager` | P1 | R3 | US-203 | — | SAD-02 |
| US-403 | Réaliser une évaluation standardisée signée | `sad-evaluation` | P1 | R3 | US-207 | 0010 | SAD-03 |
| US-404 | Élaborer et réviser le PI / PII / PSI | `sad-plan` | P1 | R4 | US-403 | — | SAD-04 |
| US-405 | Planifier et affecter les visites (agenda, récurrence, conflits; Devis 5.2, 5.3, 5.8) | `sad-planification` | P1 | R4 | US-206, US-425 | 0040 | SAD-05 |
| US-406 | Consulter sa tournée sur mobile, y compris hors ligne | `sad-terrain` | P1 | R4 | US-405 | 0012 | SAD-06 |
| US-407 | Documenter une visite hors ligne et synchroniser sans perte | `sad-terrain` | P1 | R4 | US-406, US-207 | 0012 | SAD-06 |
| US-408 | Signer, cosigner, corriger et verrouiller une note | `sad-notes` | P1 | R4 | US-207, US-205 | — | SAD-07 |
| US-409 | Saisir les statistiques et alimenter I-CLSC | `sad-statistiques` | P2 | R5 | US-203 | — | — |
| US-410 | Gérer services d'aide, équipements et fournitures | `sad-services` | P2 | R5 | US-404 | — | — |
| US-411 | Clore un épisode, transférer un dossier | `sad-fin` | P1 | R4 | US-208 | — | — |
| US-412 | Échanger des messages sécurisés entre intervenants | `communication` | P2 | R5 | US-209 | — | — |
| US-413 | Suivre les indicateurs SAD (attente, délais, charge) | `tableaux-bord` | P1 | R5 | US-401, US-405 | — | SAD-08 |
| US-414 | Structurer l'établissement SAD : territoires, unités, programmes, services, paramètres par lieu (Devis 1.3, 12.1) | `organisation` | P1 | R3 | US-203, US-205 | 0024 | — |
| US-415 | Limiter l'accès au dossier selon le territoire — ✅ par réglage d'établissement, US-600 (ADR-0197) | `organisation` | P1 | R3 | US-414, US-204 | — | — |
| US-416 | Enrichir les formulaires : calculs, validations croisées, préremplissage, brouillon, applicabilité, essai, retrait (Devis 1.2, 4.3-4.5, 4.9, 4.10) | `formulaires` | P1 | R3 | US-207 | 0010 | — |
| US-417 | Consulter la chronologie unifiée des notes et l'historique du dossier (Devis 3.4, 3.6) | `dossier-sante` | P1 | R4 | US-402, US-421 | — | — |
| US-418 | Joindre documents et médias au dossier (Devis 3.7) | `usager` | P2 | R4 | lot TI 3 | — | — |
| US-419 | Exporter un dossier complet (Devis 3.8) | `usager` | P2 | R5 | US-417, US-418 | — | — |
| US-420 | Assurer la continuité : absences, remplacements, transferts en bloc, suspension et reprise (Devis 2.7, 5.5, 5.11, 5.12) | `sad-planification` | P1 | R4 | US-405, US-425 | 0023 | — |
| US-421 | Documenter selon le champ d'exercice; addenda, notes tardives, motif par type (Devis 4.1, 4.6, 4.7) | `sad-notes` | P1 | R4 | US-416 | 0018, 0023 | — |
| US-422 | Confirmer et concilier les services rendus (Devis 7.1-7.6, 9.1) | `sad-services` | P1 | R4 | US-405 | — | — |
| US-423 | Générer, ajuster et afficher les routes (Devis 6.1-6.3, 6.5-6.7) [INT] | `sad-routes` | P2 | R5 | US-405, US-406 | — | — |
| US-424 | Gérer les partenaires et leur portail (Devis 8.1-8.6, 2.4) | `partenaires` | P2 | R5 | US-401, US-422 | — | — |
| US-425 | Gérer horaires, disponibilités, absences et ports d'attache (Devis 5.1) | `sad-planification` | P1 | R4 | US-414 | 0033 | — |

### 4.1 Stories issues de l'addenda no 1 (2026-11-30)

Réponses de l'organisme : [reponses_addenda_1.md](../questions/reponses_addenda_1.md); écarts et ordre de traitement :
[11_analyse_addenda_1.md](../01_analyse/11_analyse_addenda_1.md) § 3.2. Traitées **une à la fois**, dans l'ordre du tableau.

| ID | Story | Réponse | Devis | Prio |
|---|---|---|---|---|
| US-565 | Prise en charge SAD indépendante de la télésurveillance : protocole facultatif, module `prise-en-charge`, télésurveillance et objets connectés désactivables sans toucher au SAD (ADR-0166) | Q14 | 2.7, 4.2, 4.8, 5.6, 5.12, 19.13 | P0 — ✅ réalisée (ADR-0166) |
| US-564 | Programmes-services du cadre normatif I-CLSC (DP et DI-TSA séparés, soins palliatifs, santé mentale, services généraux) et prestataires ASSS et AAD | Q12, Q37 | 1.2, 8.3, 12.1 | P0 — ✅ réalisée (ADR-0169) : sept programmes-services, ASSS et AAD, complément de la semence chez les établissements existants |
| US-554 | Transmettre les statistiques à I-CLSC en HL7 v2.x vers Mirth, repli par fichier; seules les interventions SAD directes ou indirectes comptent | Q6, Q7, Q22, Q23 | 2.6 | P0 — ✅ réalisée (ADR-0170) : un message HL7 par statistique, MLLP vers Mirth, repli par fichier de lot HL7; interventions directes ou indirectes SAD des intervenants assignés et corrections approuvées seulement; format d'hypothèse réglable (⛔ profil réel d'I-CLSC, QR-24) |
| US-555 | Signer une note hors ligne sur l'appareil, puis la synchroniser avec sa preuve | Q24 | 6.8, 6.9, 4.8 | P0 — ✅ réalisée (ADR-0171) : empreinte figée sur l'appareil, vérifiée à la synchronisation, attestation conservée avec la note |
| US-556 | Circuit de signatures par groupes ordonnés (matrice de l'établissement), règles par type de plan | Q18, Q25 | 4.8, 4.2 | P1 — ✅ réalisée (ADR-0173) |
| US-558 | Milieu de vie au dossier, lieu d'intervention par défaut à la planification | Q15 | 3.2, 5.2, 8.3 | P1 — ✅ réalisée (ADR-0172) : milieu de vie déclaré depuis un jour, historisé, relié au répertoire; lieu par défaut à la planification |
| US-559 | Heures autorisées CES/AAD au dossier, sans import des heures effectuées | Q27, Q37 | 7.4, 8.3 | P1 — ✅ réalisée (ADR-0174) : heures autorisées par période et par service, décision et validité, remplacées sans réécriture; heures effectuées ni importées ni versées à I-CLSC (règle d'architecture et essais) |
| US-560 | Cibles de Santé Québec : usagers en attente d'un premier service et durée de l'attente | Q33 | 2.5, 2.3, 11.2 | P1 — ✅ réalisée (ADR-0175) : deux rapports du catalogue (usagers en attente à une date, durée en cours et écoulée), ventilés par programme-service, liste et priorité, détail par usager; cibles fixées par l'établissement, versionnées, écart en texte; définitions à valider par l'organisme |
| US-561 | Médication en SAD : administration consignée (actes délégués), adhésion, effets observés et suite | Q40 | 4.1, 3.2 | P1 — ✅ réalisée (ADR-0176) : administrations prévues, données, non données, sous la règle de l'acte délégué par voie (champ d'exercice, refus typé); suivi infirmier (adhésion, effets, réaction versée au volet allergique sans écraser, intervention, tâche); en ajout seul, addenda; circuit pharmaceutique exclu et vérifié |
| US-557 | Lire les informations du RSIPA (ISO-SMAF, OEMC) d'un fichier CSV, avec leur provenance | Q13 | 4.4, 3.2 | P1 — ✅ réalisée (ADR-0177) : format paramétrable (gabarit d'hypothèse ⛔ à confirmer), essai à blanc ligne par ligne, appariement par NAM ou identifiant RSIPA (jamais par le nom), ambiguïtés tranchées par une personne, versement en ajout seul avec provenance, ré-import sans effet, carte à la fiche et préremplissage des formulaires; rien n'est recalculé |
| US-562 | PSI : accès en lecture seule des partenaires nommés au plan | Q18 | 4.2, 8.2 | P2 — ✅ réalisée (ADR-0178) : partenaires du répertoire nommés au plan d'un type intersectoriel (rôle, personne-ressource), en ajout seul; accès en lecture seule borné par une date de fin, version en vigueur, éléments qui les concernent ou plan complet si leur type le montre; lu au portail existant (fonction `PLANS_PARTAGES`), sans écriture possible, chaque lecture consignée et visible à l'établissement |
| US-563 | Remettre un plan à l'usager en PDF ou imprimé | Q19 | 4.2 | P2 — ✅ réalisée (ADR-0179) : PDF/A-2b de la version en vigueur ou désignée, en français ou en anglais, journalisé |
| US-566 | Gabarits de départ « Risques à domicile » et « Équipements remis » | Q26, Q29 | 3.5, 4.9 | P2 — ✅ réalisée (ADR-0180) : deux séries de départ, formulaires de l'intervenante, sans inventaire |
| US-567 | Espace super-administrateur des tenants : désactiver, par établissement, une **fonctionnalité** à l'intérieur d'un module (rapport, écran, canal…), en plus du module entier, pour retirer ce dont le SAD n'a pas besoin (demande de l'utilisateur, 2026-11-30) | Q14, Q35 | 1.2, Contrat 13.03 d) | P0 — ✅ réalisée (ADR-0167) : messagerie avec l'usager, types de rapport |

### 4.2 Refonte de l'interface web autour des besoins du SAD (ADR-0181, 2026-12-01)

Maquette : [04_maquettes/refonte-sad/](../04_maquettes/refonte-sad/00_refonte_sad.md). Intégration **écran par écran**, dans
l'ordre du tableau; chaque story reprend les essais d'exigence (EF-x.y-n) contre le nouvel écran, ajoute ses cas e2e
(`.md` + JSON), axe-core dans chaque état, aucune superposition à 390, 768, 1280 et 1680 px, Karma ≥ 96 % par fichier,
aide et guide du formateur à jour, anciennes adresses redirigées.

| ID | Story | Écrans | Devis | Prio |
|---|---|---|---|---|
| US-568 | Coquille : barre supérieure (recherche d'usager Ctrl+K, tâches, messages, langue, compte), rail par rôle (7 entrées au plus), espace Administration distinct, fil d'Ariane | Cadre § 3 | 1.1, 1.2, 1.3 | P0 — ✅ intégrée (ADR-0181), essais e2e à reprendre à la passe finale : rubriques posées sur le plan et l'offre du serveur, pages d'atterrissage `/rubriques/<cle>`, recherche par critères distincts (ADR-0181, note 1) |
| US-569 | Espace usager : bandeau d'identité et de consignes, onglets à adresse propre, onglet Aperçu | E05 | 3.2, 3.4, 3.5 | P0 — ✅ intégrée (ADR-0181), essais e2e à reprendre à la passe finale |
| US-570 | Espace usager : onglets Fiche, Chronologie et Documents (NAM masqué par défaut, geste « Afficher » journalisé — Q-E05-2) | E05, E06 | 3.1-3.8, 4.6, 4.7 | P0 — ✅ intégrée (ADR-0181, note 3), essais e2e à reprendre à la passe finale |
| US-571 | Espace usager : onglets Santé (médication comprise) et Notes et formulaires | E07 | 4.1, 4.3-4.5, 4.9 | P1 — ✅ intégrée (ADR-0181, note 4), essais e2e à reprendre à la passe finale |
| US-572 | Espace usager : onglet Plans (circuit de signatures, PSI partagé, remise PDF) | E08 | 4.2, 4.8, 4.11 | P1 — ✅ intégrée (ADR-0181, note 5), essais e2e à reprendre à la passe finale |
| US-573 | Accueil par rôle : Ma journée et Tableau de coordination (lecture de mes brouillons — Q-E01-1) | E01 | 5.6, 5.7, 5.9, 6.7 | P1 — ✅ intégrée (ADR-0181, note 6), essais e2e à reprendre à la passe finale |
| US-574 | Demandes : file, listes d'attente, orientations; détail et gestes dans le flux (filtre territoire — Q-E02-1) | E02, E03, E04 | 2.1-2.6, 3.1, 3.3 | P1 — ✅ intégrée (ADR-0181, note 7), essais e2e à reprendre à la passe finale : filtre `territoire` de `GET /api/demandes`, vues à leur adresse, gestes dans le flux; écran E04 (`/registre-usagers`) relié par la réception, sa réorganisation reste à faire |
| US-575 | Agenda et planification (occurrence en adresse — Q-E01-2) | E09 | 5.2-5.5, 5.8, 5.11 | P1 — ✅ intégrée (ADR-0181, note 8), essais e2e à reprendre à la passe finale : grille en colonnes nommées, panneau et planification dans le flux, anomalies à régler, `/agenda?occurrence=` (lecture `GET /api/planification/occurrences/{occurrence}`) |
| US-576 | Horaires, charges, continuité; routes et carte (alternative textuelle d'abord) | E10, E11 | 5.1, 5.9, 5.10, 5.12, 2.7, 6.1-6.7 | P1 — ✅ intégrée (ADR-0181, note 9), essais e2e à reprendre à la passe finale : sept écrans réunis en trois onglets à leur adresse, panneau « Absences et continuité »; routes : liste ordonnée avant la carte, sections repliables, retour au départ, trait en mots, bascule plan / route exécutée; préremplissage de la continuité depuis le panneau et dialogue « ⋯ » par visite restent à faire |
| US-577 | Services rendus et conciliation, file des écarts | E12 | 7.1-7.6, 9.1 | P2 — ✅ intégrée (ADR-0181, note 10), essais e2e à reprendre à la passe finale : quatre vues à leur adresse (`/services-rendus`, `/corrections`, `/suivi-des-interventions`, `/factures-des-prestataires`), file des écarts en tableau légendé, panneau de l'occurrence dans le flux, `/services-rendus?occurrence=`, motif exigé pour refuser; Q-E12-1 non tranchée |
| US-578 | Partenaires (établissement) et portail partenaire | E13 | 8.1-8.6 | P2 — ✅ intégrée (ADR-0181, note 11), essais e2e à reprendre à la passe finale |
| US-579 | Indicateurs et rapports (cibles en tête); Administration et paramétrage regroupés | E14, E15 | 11.1-11.4, 1.2, 4.10, 12.1, 12.2 | P2 — ✅ intégrée (ADR-0181, note 12), essais e2e à reprendre à la passe finale : page « Indicateurs et rapports » (sept vues à leur adresse, rubrique ouverte sur `/rapports/cibles`, une carte par indicateur, écart et statut en mots); espace « Administration » en six familles avec recherche annoncée; types et gabarits de plan à `/parametrage/types-de-plan` |
| US-580 | Messages et notifications réunis | E16 | 10.1, 8.6 | P2 — ✅ intégrée (ADR-0181, note 13), vérifiée par la passe finale verte (2026-12-02) |
| US-581 | **Échanges sécurisés entre intervenants et avec les partenaires** (addenda 1, Q35; ADR-0182) : groupe par équipe et groupes transverses, fil à deux unique, messages à cycle de vie (modifiés, supprimés, accusés), réactions fermées, pièces analysées par l'antivirus, appels à deux et de groupe (relais média), journal sans le texte — transposé du module VINA Urgences-Santé | E16 | 10.1, 8.4, 8.6 | P0 — ✅ réalisée, vérifiée par la passe finale verte du 2026-12-02 (ADR-0182, Liquibase 224) : groupes d'équipe (membres lus de l'organisation), groupes transverses (pilotage, modérateurs, partenaire invité comme membre), fil à deux unique, réponses privées, versions gardées, suppression qui garde la place, accusés reçu/lu, réactions fermées, pièces analysées et chiffrées, appels de fil (relais média), journal sans le texte; écran `/echanges` (E16) |

### 4.3 Stories issues des réponses d'un autre appel d'offres en santé (Urgences-santé 26-015-DO, 2026-12-02)

Les réponses d'Urgences-santé à l'appel d'offres 26-015-DO (horaires des paramédics; addenda 1 à 8, traités dans
`~/project/urgences-sante/docs/26-015-DO_AO/12-reponses-addenda/`) disent ce qu'un organisme de santé québécois attend
d'un outil de planification du personnel. Quatre d'entre elles valent pour le SAD et renforcent des critères du Devis;
les autres (choix annuel des patrons et des congés, paie, soldes de banques) relèvent de la gestion des effectifs, hors
de cet appel d'offres. Chaque story suit la règle commune : cas d'essai `.md` d'abord (BDD et e2e, données JSON), refus
par défaut, axe-core et aucune superposition, Karma ≥ 96 % par fichier, aide et guide à jour.

| ID | Story | Source | Critères | Priorité — état |
|---|---|---|---|---|
| US-582 | **Compétences à échéance** : une compétence reconnue porte une date de validité facultative (permis d'exercice, RCR, PDSB, formation); échue, elle ne lève plus le conflit d'assignation (règle paramétrable : signaler ou exiger une dérogation); relevé des échéances à venir pour qui gère la planification | Urgences-santé, addenda 8, M-04 | 5.3, 4.1 | P1 — ✅ réalisée (2026-12-02, ADR-0185, Liquibase 226) : `valideJusquau` (incluse) jugée au jour de l'occurrence, nature `COMPETENCE_ECHUE` (avertir par défaut, bloquer = dérogation US-585), renouvellement en reconnaissant de nouveau; relevé des échéances (horizon paramétrable, 60 j) en JSON et CSV, carte « Échéances des compétences » à l'agenda d'équipe, date de validité dans l'encart des compétences; BDD CE-582-01 à 07, e2e CE-582-E1 à E5; **suite (2026-12-02)** : la composition des routes juge aussi l'échéance au jour routé (une compétence échue ne propose plus l'intervenant), BDD CE-582-R1 à R3 |
| US-583 | **Règles de travail paramétrables** : repos minimal entre deux journées, heures maximales par jour et par semaine, par établissement et selon la convention ou le groupe; un écart est signalé comme conflit d'horaire, jamais imposé en silence | Urgences-santé, addenda 7 Q8, Q15; addenda 4 (convention, art. 14.06, 16.02) | 5.1, 5.3 | P1 — ✅ réalisée (2026-12-02, ADR-0185, Liquibase 227) : seuils en paramètres du module « planification » (repos minimal, heures par jour, par semaine; zéro = pas de règle), surchargeables par territoire ou unité; contrôlés à l'assignation et au déplacement avec les autres occurrences de la semaine et celles du même geste; nature `REGLE_DE_TRAVAIL` (avertir par défaut, bloquer = dérogation US-585) qui dit la règle et de combien, écarts consignés; BDD CE-583-01 à 07, e2e CE-583-E1 à E3 |
| US-584 | **Seuil de durée par type d'absence** : au-delà du seuil fixé pour le type d'absence, la continuité propose le transfert temporaire de la charge de cas; en deçà, la réaffectation occurrence par occurrence; la période en cours reste traitée à l'occurrence | Urgences-santé, addenda 7 Q7; addenda 8, M-12 | 2.7, 5.11, 5.12 | P1 — ✅ réalisée (ADR-0186, Liquibase 230), à vérifier à la passe finale : attribut `seuilDeTransfertJours` du type d'absence (1 à 365, 5 par défaut); `GET …/intervenants/{intervenant}/propositions-de-continuite` (journalisé, rien d'écrit); transfert temporaire (`jusquAu`) et son retour une fois (`POST …/transferts/{transfert}/retour`); écran `/continuite` (propositions, « Préparer le transfert temporaire », « Lister les interventions », « Rendre la charge »), lien « Remplacer … » du panneau des absences sur `?intervenant=`; règle reprise d'AD-02 de VINA Urgences-Santé, transposée |
| US-585 | **Dérogation tracée à un conflit d'assignation** : tout conflit signalé (horaire, compétence, règle de travail) peut être levé par un profil autorisé, avec un motif obligatoire, au journal (qui, quand, quoi); vérifier d'abord ce qui existe, n'ajouter que le manque | Urgences-santé, addenda 7 Q4, Q6 | 5.3, 5.5 | P1 — ✅ réalisée (2026-12-02, ADR-0184, Liquibase 225) : existant — avertissement accepté avec motif obligatoire, consigné sur le participant; ajouté — dérogation à un conflit bloquant (permission `planification.conflits.deroger`, demande explicite, motif obligatoire), gravité gardée en base, journal qui nomme les conflits acceptés, levés ou refusés (déplacement compris), geste « Déroger et assigner / déplacer » à l'agenda; BDD CE-585-01 à 06, e2e CE-585-E1 à E3; **suite (2026-12-02, Liquibase 241)** : le déplacement consigne en base son motif et ses conflits acceptés ou levés avec leur gravité (ajout seul, motif toujours hors du journal), BDD CE-585-07 à 09; **suite (2026-12-04)** : la dérogation vaut aussi au remplacement, au transfert de charge (et à son retour) et à l'application d'un plan de routes — « Déroger et remplacer / rendre / appliquer », case « Déroger aux conflits bloquants » à l'aperçu du transfert; BDD CE-585-10 à 18, e2e CE-585-E4 à E9; **suite (2026-12-04)** : la dérogation vaut aussi au remplacement, au transfert de charge (et à son retour) et à l'application d'un plan de routes — « Déroger et remplacer / rendre / appliquer », case « Déroger aux conflits bloquants » à l'aperçu du transfert; BDD CE-585-10 à 18, e2e CE-585-E4 à E9 |

### 4.4 Espace de l'exploitation : ce qui manque à la gestion des locataires (2026-12-02)

L'application est multi-établissements depuis US-101 : chaque établissement est un locataire (cloisonnement par la
base, ADR-0090), au cycle de vie complet dans l'espace de l'exploitation (`/exploitation` : inscription, mise en service,
suspension, réactivation, engagement et clôture, contrat et licences, modules, clés, identités, comptes d'administration,
modèles de paramétrage, fin de contrat et destruction attestée). Comparé à l'espace super-administrateur
d'Urgences-santé (26-015-DO), il manque la tenue des travaux planifiés, que le Devis exige (14.8, 17.1). Le code
d'Urgences-santé (`superadmin`, `/maintenance`, `/alertes`) peut être repris et adapté.

| ID | Story | Source | Critères | Priorité — état |
|---|---|---|---|---|
| US-586 | **Travaux planifiés et avis aux établissements** : l'exploitation inscrit une fenêtre de maintenance par environnement (Test/Formation, Production) avec sa portée, sa durée et son motif; l'avis part aux contacts des établissements touchés et paraît en bandeau dans l'application; la plateforme refuse un avis trop tardif (20 jours ouvrables en Test/Formation, 30 en Production, 7 jours civils pour une fenêtre exclue du calcul de disponibilité) et une fenêtre qui porte le mois au-delà de 4 h; le rapport de disponibilité exclut les seules fenêtres annoncées à temps | Urgences-santé (`/maintenance`, `/alertes`); Devis 14.8, 17.1 | 14.8, 17.1, 13.8 | P1 — ✅ réalisée (2026-12-02, ADR-0187, Liquibase 231) : préavis appliqué par le code (20/30 jours ouvrables, premier début admis indiqué), avis bilingue aux contacts des établissements touchés, annulation annoncée, bandeau dans l'application; BDD CE-01 à CE-08, e2e `travaux-planifies` |
| US-587 | **Vue d'ensemble des locataires pour l'exploitation** : par établissement, état, licences utilisées contre le plafond du contrat, modules actifs, comptes d'administration actifs, consommation des quotas (envois, stockage) et dernier incident; filtres et export | Urgences-santé (`/tenants/{id}/usage`, `/consommation`) | 13.8, 13.2 | P2 — ✅ réalisée (2026-12-02, ADR-0190, sans migration) : `GET /api/exploitation/vue-d-ensemble` et `…/export` (CSV, mêmes filtres), journalisés; par établissement : état, licences utilisées contre le plafond et le seuil du contrat, modules hors socle actifs, comptes d'administration actifs, dernière demande de soutien d'incident ou de sécurité; filtres état, recherche, licences en alerte, sans administrateur actif; cinq ports de lecture à DTO, lus sous la portée de chaque établissement (RLS), non-opérateur refusé (PostgreSQL); **aucun quota par établissement n'existe** (envois, stockage) : la vue le dit; écran « Vue d'ensemble des établissements »; BDD CE-01 à 06, e2e CE-V1 à V5 |
| US-588 | **Jours fériés du contrat administrés** : l'exploitation tient la liste des jours fériés que sautent la prise en charge du soutien et le préavis des travaux, sans redéploiement; seul l'avenir s'administre; l'écran dit jusqu'où la liste porte | Matrice 14.8 (reste à la configuration) | 14.1, 14.8 | P1 — ✅ réalisée (2026-12-05, ADR-0192, Liquibase 244) : table `jour_ferie` (libellés français et anglais, auteur, moment), départ : jours fériés du Québec 2026-2027; `GET`/`POST`/`DELETE /api/exploitation/jours-feries` réservés à l'exploitation et journalisés; jour passé, doublon, libellé vide refusés; port `JoursFeries` relu par les calendriers du soutien et des travaux (validité 1 min entre instances); écran « Jours fériés du contrat » avec alerte de couverture à six mois; contrat de port (mémoire, PostgreSQL), BDD CE-01 à CE-08, e2e CE-E1 à E5 |
| US-589 | **Tâches de l'intervenante sur le téléphone** (M08) : ses tâches ouvertes groupées en retard, aujourd'hui, plus tard; transitions offertes telles que le serveur les rend, motif et note de réalisation demandés quand ils sont exigés; ajout d'une tâche ponctuelle | Refonte SAD mobile (ADR-0193) | 5.6, 5.7 | P1 — ✅ réalisée (2026-12-07, ADR-0193, sans migration) : onglet mobile `taches-intervenante` (permission `prise-en-charge.taches.consulter`, rôles de « /taches », DYN-09), file lue à son nom par état ouvert et groupée en retard / aujourd'hui / plus tard, transitions rendues par le serveur avec motif et note de réalisation exigés, refus du serveur affiché, tâche ponctuelle pour une personne de sa tournée; logique sous `src/intervenant/taches.ts` (100 %), unitaires CE-01 à CE-06, rendu web TA-01 à TA-09 (axe-core, recouvrement, portrait et paysage); aide fr/en, guide régénéré |
| US-590 | **Journée de l'intervenante** (M01) : écran d'ouverture — prochaine visite et sa consigne, compteurs (visites, tâches, signatures, messages), changements de la tournée depuis le matin; lisible hors réseau depuis le paquet | Refonte SAD mobile (ADR-0193) | 6.4, 6.5, 6.9, 5.6, 4.8, 10.1 | P1 — ✅ réalisée (2026-12-07, ADR-0193, sans migration) : onglet mobile `journee` (permission `terrain.tournee.consulter`), premier onglet et écran d'ouverture de l'intervenante; prochaine visite (en cours ou suivante, jamais annulée) avec adresse et consignes, compte des visites du jour et à venir, compteurs tâches, documents à signer et messages non lus lus chacun pour soi; changements depuis le premier paquet du jour (ajout, retrait, déplacement avec l'heure d'avant, annulation) par un repère chiffré au coffre (`repereDuJour`), échu avec le paquet; hors réseau, la journée vient de l'appareil et le dit; logique `src/intervenant/journee.ts` (100 %), unitaires CE-01 à CE-06, rendu web JO-01 à JO-07; écart assumé : « à venir » plutôt que « faites » |
| US-591 | **Signatures à traiter sur le téléphone** (M07) : lire, signer, cosigner ou refuser avec motif, selon le rôle et le type; hors réseau, signature gardée et envoyée au retour | Refonte SAD mobile (ADR-0193) | 4.8, 4.2 | P1 — ✅ réalisée (2026-12-07, ADR-0193, sans migration ni nouveau point d'entrée) : écran « Documents à signer » ouvert par le compteur « À signer » de « Ma journée » (les compteurs Visites, Tâches et À signer deviennent des boutons); file `/api/signatures/a-traiter` (étape attendue et rang, type, personne, auteur, rôle attendu); lecture : empreinte, intégrité, actes consignés; gestes offerts selon les `actions` du serveur, refus avec motif (≤ 1000) pour la cosignature et l'approbation; « J'ai lu le document en entier » exigé; mot de passe (et code du second facteur) redemandé à chaque acte, réauthentification puis acte (ADR-0041); échecs écrits (identité, document changé 409, indisponible, hors réseau); signature personnelle exigée (ADR-0126) renvoyée au poste; logique `src/intervenant/signatures.ts` (100 %), unitaires CE-01 à CE-05, rendu web SI-01 à SI-09; **écart assumé** : pas de signature différée hors réseau — chaque acte consomme une preuve d'identité vérifiée au serveur; la note de visite garde sa signature hors ligne (ADR-0171) |
| US-592 | **Messages de l'équipe sur le téléphone** (M09) : fils de l'équipe et des dossiers, non lus en tête, réponse; notification sans contenu | Refonte SAD mobile (ADR-0193) | 10.1, 6.5 | P1 — ✅ réalisée (2026-12-07, ADR-0193, sans migration ni nouveau point d'entrée) : onglet mobile `messages-equipe` (permission `communication.echanges.participer`, mêmes rôles que `/echanges`), atteint aussi par le compteur « Messages » de « Ma journée »; rappel de confidentialité; fils non archivés, non lus en tête et « Non lu » écrit, puis groupe d'équipe, groupes transverses, fils à deux, du plus récent au plus ancien; fil lu puis marqué lu; réponse (≤ 4000) si le fil le permet, sinon « se lit seulement »; sans réseau, la réponse attend chiffrée au coffre (`reponsesEnAttente`), le témoin le dit, et elle part dans l'ordre à la prochaine ouverture; logique `src/intervenant/echanges.ts` (100 %), unitaires CE-01 à CE-05, rendu web ME-01 à ME-07; **écarts** : pas de fil par dossier au serveur (ADR-0182); aucune notification d'échange envoyée, donc rien sur l'écran verrouillé; pièces, réactions et appels restent sur le poste |
| US-593 | **Visite en écran poussé et témoin des envois** (M04 à M06, M10) : consignes et allergies en tête, arrivée relevée, interventions à cocher, documenter, confirmer; témoin permanent ouvrant l'état des envois et des réconciliations | Refonte SAD mobile (ADR-0193) | 3.5, 7.1 à 7.3, 6.8, 6.9, 16.11 | P1 — ✅ réalisée (2026-12-07, ADR-0193, sans migration ni nouveau point d'entrée). Seconde partie (M04) : la visite s'ouvre en écran poussé par-dessus la tournée (« ‹ Ma tournée »), consignes en tête, « Je suis sur place » (heure gardée chiffrée au coffre, `visitesEnCours`, proposée comme début du service), « À faire pendant la visite » (interventions des plans à cocher, gardées jusqu'à l'échéance du paquet, reprises dans la note d'un geste), puis adresse, plan, saisies et formulaires; la visite montre ses propres saisies et le bandeau hors ligne; unitaires `visite-en-cours.test.ts` CE-01 à CE-04 (100 %), rendu web VI-01 à VI-05; **écarts** : allergies et dernière note hors du paquet minimisé (E-M7, story serveur et revue de vie privée à décider), « Je suis sur place » (neutre) pour « Je suis arrivée », M05 et M06 restent dans la visite. Première partie (M10, sans migration ni nouveau point d'entrée) : témoin des envois au-dessus de chaque écran de l'intervenante (« tout est envoyé », « n saisies en attente », « hors ligne », « n à trancher », écrit et annoncé), qui ouvre « Envois et hors ligne » : réseau en mots, saisies en attente pour qui et quand avec « Réessayer maintenant », conflits lus côte à côte et tranchés par la réconciliation du serveur (« Garder la mienne » sous la version lue, ou écart avec motif; 409 → relire; sans permission → le bureau tranche), refusées, ce que garde l'appareil et sa date d'effacement; `FileDeSaisies.consignerLaDecision`; logique `src/intervenant/envois.ts` (100 %), unitaires CE-01 à CE-08, rendu web EN-01 à EN-07 |
| US-594 | **Prochaines visites de l'usager** (M11, M15) : `GET /api/espace-usager/{id}/prochaines-visites` (sans adresse ni nom de famille de l'intervenante, proche selon consentement), accueil de l'usager, documents réunis | Refonte SAD mobile (ADR-0193), écart E-M1 | 5.8, 16.18 | P1 — ✅ réalisée (2026-12-07, ADR-0193, sans migration). Serveur : `ConsulterMesProchainesVisites` (planification), lecture sous la portée du dossier en consultation (la personne, son proche consenti, ou un professionnel du dossier), journalisée `CONSULTER_L_ESPACE_USAGER`; dix visites à venir au plus, par début : jour, heure « vers » la demi-heure, durée, service, mode, métier de l'intervenante assignée (omis sinon), déplacée, annulée; suspendues tues; **ni adresse, ni équipe, ni nom ni identifiant d'intervenante** (le profil ne tient qu'un nom affiché d'un seul tenant); `ProchainesVisitesController`; unitaires (six cas, `PlanificationApplicationTest`), PostgreSQL réel `ProchainesVisitesSurPostgresTest` (minimisation des champs, refus d'une autre personne, journal); OpenAPI et plan JMeter à jour. Téléphone : onglet « Accueil » d'abord (prochaine visite, annulées écrites, « Toutes mes visites », à faire aujourd'hui, messages non lus, rappel 911 / 811); « Questions » et « Mes fiches » réunis sous « Fiches » (« Mes fiches et questionnaires », section choisie en tête) pour rester à six onglets (ADR-0149); logique `src/local/accueil.ts` (100 %), unitaires CE-01 à CE-06, rendu web AC-01 à AC-07. **Écarts** : pas de « Appeler mon équipe » (E-M8), visites non gardées hors ligne (pas de coffre chez la personne), plans remis et filtres « À lire / Tous » de M15 → US-595 |
| US-595 | **Plans remis et filtres des documents** (M15 ①, filtres) : le plan de soins remis lu et confirmé dans « Mes fiches et questionnaires », filtres « À lire (n) » / « Tous » | Refonte SAD mobile (ADR-0193) | 4.2, 4.3, 3.7 | P2— ✅ réalisée (2026-12-07, ADR-0193, sans migration ni nouveau point d'entrée) : filtres « À lire (n) » / « Toutes (n) » des fiches d'information, groupe de boutons radio, ouvert sur « À lire » tant qu'il en reste (`src/local/fiches.ts` 100 %, unitaires FI-01 à FI-04, rendu web AC-08). **Plan remis (M15 ①) non construit** : ADR-0179 a écarté la remise par l'espace usager (addenda 1, Q19 : « un espace usager n'est pas exigé »); le plan se remet en PDF/A-2b depuis l'écran des plans |

### 4.5 Stories issues de l'addenda no 2 et de la revue de conformité (2026-12-07)

Réponses de l'addenda no 2 ([reponses_addenda_2.md](../questions/reponses_addenda_2.md)) et restes logiciels de la
matrice : chaque critère fonctionnel reçoit un comportement de base livré **sans attendre de réponse de
l'organisme**. Ce que l'organisme tranchera devient un réglage, jamais un développement.

| Story | Description | Source | Critères | Statut |
|---|---|---|---|---|
| US-596 | **Statistiques I-CLSC par participant d'une visite à plusieurs** : un fait par intervenant assigné qui a pris part à la visite, avec sa durée (saisie par participant, à défaut celle du service) et les actes cochés; la clé déjà transmise du premier intervenant reste la même | ADD2 Q25 | 2.6, 19.8 | P0 — ✅ réalisée (2026-12-07, Liquibase 245) : un fait I-CLSC par participant (`SourcesICLSCJdbc`), BDD US-554 et PostgreSQL réel |
| US-597 | **Tâches de l'intervenante hors ligne** : les transitions de « Mes tâches » se gardent dans la file chiffrée et partent au retour du réseau; le refus du serveur est rendu à la synchronisation | ADD2 Q10 | 5.6, 6.8 | P0 — ✅ réalisée (2026-12-07) : file chiffrée des transitions (`taches-hors-ligne.ts` 100 %, HL-01 à HL-06), e2e TA-10 à TA-12, Maestro 11 et 12 (TH-01 à TH-03) |
| US-598 | **Remplaçant classé par temps de trajet et territoire** : aux contrôles existants (compétences, disponibilités, règles de travail) s'ajoutent le temps de trajet depuis la visite précédente du remplaçant (moteur de routes) et son territoire d'intervention | ADD2 Q11 | 6.5 | P0 — ✅ réalisée (2026-12-07) : `ProximiteDesRemplacants` (territoire du port d'attache, trajet OSRM depuis la visite précédente, inconnu si le moteur ne répond pas); tri, affichage à l'écran « Continuité », BDD CE-48 |
| US-599 | **Historique des échanges avec un partenaire, par demande** : une chronologie unique — qui (personne et organisation), quand, quoi — des orientations, réponses, statuts, commentaires, messages, pièces et fins de mandat; vue de l'établissement depuis la demande, vue bornée au portail | ADD2 Q21 | 8.2, 8.4 | P0 — ✅ réalisée (2026-12-07, ADR-0196) : `HistoriqueDesEchanges` composé à la lecture (14 natures, côté et organisation de l'auteur), carte « Échanges avec les partenaires » de la demande et « Historique des échanges » au portail (borné au partenaire et aux fonctions de son type, contenu caché sans consentement); BDD US-424 CE-22 et CE-23, e2e CE-599-01 à 05 |
| US-600 | **Accès au dossier limité au territoire, réglable** : paramètre d'établissement (éteint par défaut) qui borne en plus de l'équipe la lecture d'un dossier aux territoires de l'intervenant | QR-06 (question 5 de la lettre) | 1.3, 18.8 | P1 — ✅ réalisée (2026-12-07, ADR-0197) : `LimitationAuTerritoire` (domaine), `BorneTerritorialeParReglage` appelée par `PorteeDuDossier` après la portée d'équipe; paramètre `usager / accesAuDossierLimiteAuTerritoire` éteint par défaut; BDD CE-01 à CE-08 sur PostgreSQL. Reste : filtrer aussi les listes en base si l'organisme allume le réglage |
| US-601 | **Recherche d'usager insensible aux accents** : « Belanger » trouve « Bélanger », pour le nom, le prénom et l'adresse | Reste du critère 3.3 | 3.3 | P2 — ✅ réalisée (2026-12-07) : `PliageDesAccents` (`translate`, portable PostgreSQL/Oracle/SQL Server 2017+) sur nom, prénom, adresse et municipalité; PostgreSQL réel |

### 4.6 Stories restantes (2026-12-09)

US-602 à US-611 : voir [05_stories_restantes.md](05_stories_restantes.md), qui en tient l'ordre et le statut.

## 5. Correspondance avec les anciennes stories

| Ancienne | Nouvelle | Note |
|---|---|---|
| ST-01 Authentification et autorisation | US-204, US-105 | Authentification déjà présente (session, MFA); l'écart est l'autorisation dynamique |
| ST-02 Référentiel organisationnel | US-206, US-101 | |
| ST-03 Formulaires dynamiques | US-207 | |
| ST-04 Workflow configurable | US-208 | |
| ST-05 Contexte de prise en charge | US-402, US-401 | |
| ST-06 Planification | US-405 | |
| ST-07 Documentation d'intervention | US-407, US-408 | |
| ST-08 Audit | US-301 | Durée de 12 mois désormais sourcée |
| ST-09 Incident de sécurité | US-306 | |
| ST-10 Export / réversibilité | US-303, US-304 | |
| ST-11 Destruction | US-305 | |
| ST-12 Soutien et SLA | US-307 | |
| ST-13 Formation et documentation | US-309 | |
| ST-14 Interopérabilité | US-409 + à préciser après Devis | |
| ST-15 Observabilité | US-307 (disponibilité), exploitation | Taux de disponibilité : Devis |
| ST-16 Gouvernance IA | US-310 | Les fonctions IA existent déjà dans `telesoin` |

## 6. Registre des ADR

| ADR | Titre | Stories |
|---|---|---|
| [0001](../05_gouvernance/adr/ADR-0001-plateforme-multi-tenant-unique.md) | Une plateforme multi-tenant unique plutôt qu'une instance par lot | US-101 |
| [0002](../05_gouvernance/adr/ADR-0002-unification-agregat-tenant.md) | Unifier `Etablissement` et `Locataire` en un seul agrégat `Tenant` | US-101 |
| [0003](../05_gouvernance/adr/ADR-0003-cloisonnement-rls-postgresql.md) | Cloisonnement par colonne tenant + Row Level Security PostgreSQL | US-101 |
| [0004](../05_gouvernance/adr/ADR-0004-attributs-semantiques-plutot-que-codes.md) | Le code dépend d'attributs sémantiques, jamais de valeurs de liste | US-201, US-203 |
| [0005](../05_gouvernance/adr/ADR-0005-catalogue-modules-auto-declare.md) | Catalogue de modules auto-déclaré et activation par tenant | US-103, US-104 |
| [0006](../05_gouvernance/adr/ADR-0006-modele-generique-referentiels.md) | Modèle générique de référentiels (type + valeur) | US-201-203 |
| [0007](../05_gouvernance/adr/ADR-0007-roles-dynamiques-permissions.md) | Rôles dynamiques sur permissions déclarées par les modules | US-204 |
| [0008](../05_gouvernance/adr/ADR-0008-navigation-calculee-serveur.md) | Navigation calculée par le serveur | US-105 |
| [0009](../05_gouvernance/adr/ADR-0009-modeles-de-parametrage.md) | Modèles de paramétrage plutôt que données de référence en migration | US-106 |
| [0010](../05_gouvernance/adr/ADR-0010-moteur-formulaires.md) | Moteur de formulaires versionnés | US-207, US-403 |
| [0011](../05_gouvernance/adr/ADR-0011-moteur-workflow.md) | Machine à états déclarative interne plutôt qu'un moteur BPMN embarqué | US-208 |
| [0012](../05_gouvernance/adr/ADR-0012-hors-ligne-intervenant.md) | Application intervenant hors ligne (Expo) | US-406, US-407 |
| [0013](../05_gouvernance/adr/ADR-0013-journal-audit-inalterable.md) | Journal d'audit inaltérable par chaînage d'empreintes | US-301 |
| [0014](../05_gouvernance/adr/ADR-0014-format-reversibilite.md) | Format du paquet de réversibilité | US-303, US-304 |
| [0015](../05_gouvernance/adr/ADR-0015-destruction-crypto-effacement.md) | Destruction par effacement cryptographique + NIST 800-88 | US-305 |
| [0016](../05_gouvernance/adr/ADR-0016-ia-desactivee-par-defaut.md) | IA en module désactivé par défaut avec registre d'autorisation | US-310 |
| [0017](../05_gouvernance/adr/ADR-0017-libelles-multilingues-referentiels.md) | Libellés multilingues des référentiels en base | US-202 |

## 7. Définition de « terminé » (toutes stories)

- Critères d'acceptation automatisés (unitaires, intégration Testcontainers PostgreSQL, E2E Playwright).
- **Scénarios BDD** (ADR-0035, [convention](../../../../telesoin/telesoin-api/SCENARIOS-BDD.md)) : les cas d'essai listés d'abord dans `src/bdd/cas-d-essai/*.md` du module concerné, puis une fonctionnalité Gherkin en français par liste et ses étapes; chaque nouveau point d'entrée a son scénario de bout en bout (succès et chaque refus : 400, 403, 404) dans `telesoin-bootstrap/src/bdd`.
- Couverture ≥ 96 % globale **et par classe**, domaine 100 %; MSI maintenu ou amélioré.
- Zéro valeur métier en dur : tests ArchUnit / schéma / UI de [08 §8.5](../01_analyse/08_exigences_plateforme_dynamique.md) verts.
- Garde serveur : permission + tenant + **module actif**; refus par défaut; erreurs typées.
- Écrans : axe-core sans violation dans chaque état, 4 largeurs, sans chevauchement, cibles ≥ 24 px (44 px côté usager), contraste calculé.
- OpenAPI et documentation à jour; ADR rédigé si décision structurante.
- `gitnexus impact` exécuté sur les symboles modifiés avant le changement, `gitnexus detect-changes` avant intégration, index réanalysé après changement structurel.
- Aucune adresse d'API orpheline : chaque point d'entrée est appelé par une interface (vérifié par script).
