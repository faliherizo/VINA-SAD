# 4. Planification des exigences fonctionnelles non conformes

> Établie le 2026-11-17 à partir de la [matrice de traçabilité](../01_analyse/09_tracabilite_exigences_fonctionnelles.md)
> re-validée contre les PDF de l'appel d'offres XX977349-261102 (Contrat, Régie, Formulaire de
> soumission). **37 exigences** ne sont pas conformes : 21 partielles (🟡) et 16 manquantes (❌).
> Les 2 exigences hors logiciel (FONC-S09 soutien, FONC-S11 formation) relèvent de livrables de
> service et ne sont pas planifiées ici.
>
> Chaque exigence est découpée en trois volets :
>
> | Volet | Portée | Emplacement |
> |---|---|---|
> | **Serveur** | Domaine, cas d'utilisation, API, persistance, migrations | `telesoin/telesoin-api` |
> | **Interface web** | Écrans Angular des intervenants, gestionnaires, administrateurs | `telesoin/telesoin-ui` |
> | **Mobile** | Application Expo — aujourd'hui celle de l'**usager**; l'application de l'**intervenant à domicile** est à créer (vague 3) | `telesoin/telesoin-mobile` |
>
> Un tiret (—) signifie « aucun travail sur ce volet », jamais « oublié ».

## Règles de traitement

1. **Une exigence à la fois**, dans l'ordre de ce document; l'ordre suit les dépendances du
   [backlog](02_backlog_stories.md), non la facilité.
2. Une exigence est **conforme** quand :
   - son critère d'acceptation est vérifié par un test automatisé à chaque niveau touché (unitaire,
     intégration sur PostgreSQL, bout en bout);
   - le `fixme` de `e2e/exigences/*.spec.ts` est retiré et remplacé par des vérifications dans
     `donnees/exigences-fonctionnelles.json`;
   - la porte de couverture (≥ 96 % par classe) et axe-core (0 violation) passent;
   - la matrice 09 et le JSON portent le même statut (`coherence.spec.ts`);
   - l'index gitnexus est mis à jour avant le commit sur `develop`.
3. Une exigence peut passer de ❌ à 🟡 par incréments : la matrice le dit, avec ce qui manque.
4. Les exigences **PROPOSITION** (FONC-P) ne sont commencées qu'après réception du **Devis**
   (constat R-1) : les construire sans lui, c'est risquer de livrer autre chose que ce qui sera noté
   à la Grille des exigences de conformité. Leur découpage ci-dessous est prêt pour ce moment.

## Vue d'ensemble

| Vague | Thème | Exigences | Condition de départ |
|---|---|---|---|
| 1 | Plateforme dynamique | 14 | Aucune — en cours |
| 2 | Conformité contractuelle (SOURCE) | 12 | Vague 1, items 1-4 |
| 3 | Cœur SAD (PROPOSITION) | 11 | Réception du Devis + vague 1 |

---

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

## Vague 3 — Cœur SAD (PROPOSITION, après réception du Devis)

L'application mobile de l'**intervenant à domicile** naît dans cette vague (US-406). Décision à
prendre par ADR avant l'item 23 : même base Expo avec un espace selon le rôle, ou application distincte
(MDM, hors ligne chiffré, durée de cache).

| # | Exigence | Statut | Manque | Serveur | Interface web | Mobile | Story | Suivi |
|---:|---|---|---|---|---|---|---|---|
| 18 | **FONC-P02** Identification, proches, milieu de vie | 🟡 | Rapprochement des doublons, index patient | Détection et fusion tracée de doublons (NAM, nom, naissance) | File des doublons, fusion | — | US-402 | Attente Devis |
| 19 | **FONC-P01** Demande de services, triage | ❌ | Tout | Demande (canal, motif, priorité), complétude, workflow (item 9) | Guichet : réception, triage, file par priorité | — | US-401 | Attente Devis |
| 20 | **FONC-P03** Évaluations standardisées | ❌ | OEMC / ISO-SMAF | Évaluation = formulaire versionné (item 8) signé | Saisie, signature, historique | Saisie à domicile (via l'item 23) | US-403 | Attente Devis |
| 21 | **FONC-P04** PI / PII / PSI | ❌ | Tout | Plan (objectifs, moyens, responsables, révisions) | Élaboration et révision du plan | Consultation du plan par l'usager | US-404 | Attente Devis |
| 22 | **FONC-P05** Planification des visites | ❌ | Tout | Agenda, récurrence, réaffectation, détection des conflits | Agenda du coordonnateur | — | US-405 | Attente Devis |
| 23 | **FONC-P06** Terrain hors ligne | ❌ | Tout | API de synchronisation par lots idempotents (SLO-5) | — | **Application intervenant** : tournée du jour, documentation de visite hors ligne chiffrée, synchronisation sans perte | US-406, US-407 | Attente Devis |
| 24 | **FONC-P07** Notes : signature, cosignature, verrouillage | 🟡 | Signature, cosignature, verrouillage | Signature et cosignature selon la profession (paramètre, item 5); verrouillage daté | Signature et cosignature à l'écran | Signature de la note de visite | US-408 | Attente Devis |
| 25 | **FONC-P10** Fin d'épisode, transfert | 🟡 | Transfert inter-équipe | Transfert d'épisode (workflow), motif référentiel | Action de transfert | — | US-411 | Attente Devis |
| 26 | **FONC-P08** Statistiques I-CLSC | ❌ | Tout | Saisie des statistiques; extraction au format I-CLSC | Saisie et lot de transmission | Saisie en fin de visite | US-409 | Attente Devis |
| 27 | **FONC-P09** Services d'aide, fournitures | 🟡 | Services d'aide, EÉSAD, fournitures | Services et fournitures rattachés au plan | Gestion des services | — | US-410 | Attente Devis |
| 28 | **FONC-P12** Indicateurs SAD | 🟡 | Attente, délais, visites réalisées | Indicateurs calculés (demandes, visites) | Tableau de bord SAD | — | US-413 | Attente Devis |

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
