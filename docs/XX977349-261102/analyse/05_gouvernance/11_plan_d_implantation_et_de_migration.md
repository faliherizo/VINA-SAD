# Plan d'implantation et stratégie de migration

> Livrable documentaire du Devis, critères **13.12** (plan d'implantation) et **13.13** (migration,
> essais, correction des anomalies, préparation opérationnelle, accompagnement). Révision 2026-11-20.
> Fondé sur l'état du dépôt (branche `develop`) et sur le planificateur
> [04_planification_exigences_non_conformes.md](../03_roadmap_stories/04_planification_exigences_non_conformes.md).
> **Aucun effort ni aucune date intermédiaire n'est inscrit** : seuls l'échéance du Devis
> (implantation complète au plus tard le 31 mars 2027) et les délais du Contrat sont repris; le reste
> est « à fixer » (§ 7). Le critère 19.13 (outil d'import des données de démarrage) relève du lot
> TI 16 : l'outil est réalisé depuis le 2026-11-26 (ADR-0128, § 6.1).

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 13.12 Étapes, responsabilités, livrables, efforts, dépendances, risques, environnements, échéancier | §§ 1 à 5 | `02_architecture/09_deploiement.md` §§ 9.1, 9.5; `03_roadmap_stories/01_roadmap.md`; `04_planification_exigences_non_conformes.md`; `05_gouvernance/01_hypotheses_decisions_risques.md` |
| 13.13 Migration, essais, anomalies, préparation, accompagnement | § 6 | `application/referentiel/EchangerLesReferentiels` (import CSV tout ou rien, aperçu, simulation), `application/modele/GererLesModeles`, `InscrireSelonUnModele` (modèles idempotents), `05_processus_de_changement.md`, `docs/documentation-utilisateur/guide-du-formateur.md` |

---

## 1. Échéancier de référence et écart constaté

| Jalon | Source | Échéance |
|---|---|---|
| Liste des sous-contractants | Contrat 10.13.02 | Avis d'adjudication + 15 jours |
| Certification TGV | Contrat 10.27; Régie 1.06.21 (aucun déploiement avant la certification) | Avant toute mise en production (QR-28 : au dépôt?) |
| Documentation d'utilisateur | Contrat 10.15 | Simultanément au déploiement |
| **Implantation complète** | Devis, onglet « Instructions » | **Au plus tard le 31 mars 2027** (seule la formation des utilisateurs sans solution antérieure peut suivre) |

**Écart à corriger avant le dépôt** : la feuille de route interne
([01_roadmap.md](../03_roadmap_stories/01_roadmap.md)) place le déploiement (R6) de janvier à
mars **2028**. Elle a été établie avant la réception du Devis et est **incompatible** avec l'échéance
du 31 mars 2027. Le présent plan retient l'échéance du Devis; le recalage des dates et des efforts
est à fixer (Q-13.12a), et dépend de la réponse à QR-27 (conformité jugée au dépôt ou à
l'implantation).

## 2. Étapes et livrables

| # | Étape | Livrables | Responsable (A / R) | Dépend de |
|---:|---|---|---|---|
| 1 | Démarrage : gouvernance, sous-contractants, responsable de la sécurité | Liste des sous-contractants (annexe 10.13.02), matrice signée ([10](10_gouvernance_raci_tiers_et_composantes.md) § 2) | SOUM / SOUM | Adjudication |
| 2 | Hébergement : environnements Test/Formation et Production | Architecture physique, environnements isolés (13.14), sauvegardes éprouvées | SOUM / HÉB | Choix de l'hébergeur (QR-30) |
| 3 | Réalisation des écarts logiciels restants | Lots du planificateur encore ouverts (§ 3) | SOUM / DEV | Réponses de l'organisme (§ 3) |
| 4 | Certification TGV | Attestation | SOUM / SOUM, MSSS (certificateur) | Étapes 2 et 3 |
| 5 | Mise en service de chaque établissement (lot 1 Gaspésie, lot 2 Bas-Saint-Laurent) | Tenant inscrit, modèle appliqué, modules activés, premier administrateur (`09` § 9.5) | SOUM (exploitation) / ORG | Étapes 2 et 4 |
| 6 | Paramétrage et reprise des données de démarrage | Référentiels, rôles, formulaires, organisation; données de démarrage (§ 6) | ORG (administrateur du tenant) / SOUM accompagne | Étape 5 |
| 7 | Essais d'acceptation (UAT) et opérationnels (OAT) | Plans, registre d'anomalies, rapports d'acceptation (13.14) | ORG / SOUM | Étape 6 |
| 8 | Formation | Plan et sessions ([14](14_formation_et_transfert_de_connaissances.md)) | SOUM / ORG | Étape 5 (environnement de formation) |
| 9 | Mise en production : pilote sur une équipe, puis vagues | Avis de mise en service, soutien renforcé | ORG / SOUM | Étapes 7 et 8 |
| 10 | Passage en exploitation | Tenant « actif » (`US-101`), rapports périodiques (13.8) | SOUM / SOUM | Étape 9 |

## 3. Dépendances (état au 2026-11-20)

Lots logiciels encore ouverts, d'après le planificateur — sans estimation d'effort :

| Lot | Critères | État | Ce qui le bloque |
|---|---|---|---|
| E3 Continuité, transferts | 2.7, 5.5-5.7, 5.11, 5.12 | À traiter | — |
| F Application mobile de l'intervenant | 6.4, 6.8, 6.9 | En cours (agent) | Lot TI 4 (stockage chiffré), MDM (23.8) |
| B3, B4 Pièces jointes, export d'un dossier | 3.7, 3.8 | À traiter | Lot TI 3 (chiffrement au repos, QR-19) |
| H Routes et carte | 6.1-6.3, 6.5-6.7 | Bloqué | Service cartographique |
| J, B5 I-CLSC, index patient | 2.6, 5.4, 3.1 | Bloqué | Spécifications et accès d'essai (QR-24) |
| TI 3 Chiffrement au repos | 16.8, 16.10, 22.4, 20.2 | Bloqué | Choix du KMS (QR-19) |
| TI 5 à 8 Interfaces HL7, index, I-CLSC, DCI | Section 19 | Bloqué | QR-24 |
| TI 13 Haute disponibilité, observabilité | 17.5, 13.8, 14.4, 19.2 | En intégration | — |
| TI 16 (reste) Import des données de démarrage | 19.13 | Outil réalisé (ADR-0128); données réelles à importer | Formats sources (§ 6, ⛔ Q-13.13) |

## 4. Risques

| Risque | Effet | Parade | Source |
|---|---|---|---|
| Spécifications d'I-CLSC, de l'index patient et du DCI reçues tard | Lots J, B5, TI 5-8 hors délai | Question QR-24 en P0; moteur d'interface générique d'abord | Planificateur |
| Délai de certification TGV | Mise en production impossible | Démarche lancée dès l'adjudication; QR-28 | `01_roadmap.md` § 5 |
| Choix de l'hébergeur et du KMS | Lots TI 3, 4, B3 bloqués | QR-19, QR-30 en P0 | Planificateur |
| Feuille de route interne au-delà du 31 mars 2027 | Non-conformité à l'échéance | Recalage (§ 1, Q-13.12a) | § 1 |
| Données sources de l'organisme hétérogènes | Reprise incomplète | Essais à blanc répétés sur Test/Formation (§ 6) | — |

## 5. Environnements

Le Devis exige **deux** environnements isolés : Test/Formation (données fictives ou dénominalisées)
et Production (13.14). Le document `09` § 9.1 en propose six (développement, intégration,
acceptation, formation, préproduction, production); la question de savoir si des environnements
supplémentaires côté fournisseur sont admis reste posée (10_exigences_du_devis, partie B, § 4).
Dans le dépôt : profils `dev`, `test-postgres`, `prod` (`application.yml`); contexte Liquibase `demo`
jamais chargé en production (profil `prod` : contexte `production` par défaut; un contexte vide chargerait aussi `demo`); canaux EAS `essai` et `production`
(`telesoin-mobile/eas.json`).

## 6. Migration, essais, anomalies, préparation et accompagnement (13.13)

### 6.1 Ce qui existe

| Besoin | Outil dans le dépôt |
|---|---|
| Charger les listes de valeurs de l'établissement | Import CSV des référentiels : tout ou rien, aperçu ligne par ligne (créée, modifiée, inchangée, refusée et pourquoi), simulation, rien ne se supprime (journal du planificateur, 2026-11-17) |
| Reproduire un paramétrage éprouvé | Modèles de paramétrage capturés d'un établissement pilote et appliqués à un autre, idempotents, rapport conservé (`GererLesModeles`, `InscrireSelonUnModele`, ADR-0009) |
| Inscrire un établissement | Registre des établissements, contrat, modules, premier administrateur (`09` § 9.5) |
| Vérifier un paquet de données | Export ZIP avec manifeste SHA-256 et réimport vérifié sur PostgreSQL (ADR-0038) — utile au rapprochement |
| Reprendre les usagers et leur suivi de départ | Import des dossiers de démarrage (`/import-de-demarrage`, ADR-0128) : format Télésoin publié en gabarit, contrôles de qualité ligne par ligne, rapprochement par NAM (fiche divergente à trancher, jamais écrasée), simulation sans écriture, exécution idempotente en une transaction, rapport conservé et téléchargeable |

**Ce qui n'existe pas** : la reprise des adresses de la fiche, des consentements déjà recueillis et de
l'historique clinique (mesures, notes, plans) — ADR-0128 en donne les raisons; l'inventaire des systèmes
sources et leur extraction vers le format de démarrage restent à mener avec l'organisme (⛔ Q-13.13).

### 6.2 Stratégie proposée

| Étape | Contenu | Responsable |
|---|---|---|
| Inventaire des sources | Systèmes et fichiers sources de chaque établissement, volumes, formats | ORG fournit, SOUM analyse (Q-13.13) |
| Correspondance | Champs sources → modèle de données (`02_mcd.md`), valeurs → référentiels et codes externes | SOUM, validé par ORG |
| Essais à blanc | Import sur Test/Formation avec données dénominalisées; rapport de contrôle (refusés, doublons, totaux) | SOUM |
| Rapprochement | Comptes et totaux par entité, échantillon validé par l'établissement | ORG / SOUM |
| Bascule | Gel des sources, import en production, rapprochement final, ouverture | SOUM / ORG |

### 6.3 Essais et correction des anomalies

- Essais automatisés de la chaîne : unitaires, intégration PostgreSQL, ArchUnit, bout en bout avec
  axe-core à huit largeurs (`telesoin-ui/e2e/librairie/mise-en-page.ts`), scénarios BDD par module
  (ADR-0035).
- Essais d'acceptation par l'organisme sur Test/Formation; anomalies consignées, corrigées selon le
  processus de changement ([05](05_processus_de_changement.md)) et annoncées par note de version.

### 6.4 Préparation opérationnelle et accompagnement

- Préparation : environnements, sauvegardes éprouvées, supervision, soutien en place
  ([12](12_soutien_incidents_et_mco.md)), comptes et secrets changés avant la mise en service
  ([13](13_acces_privilegies_comptes_et_avis_de_vulnerabilite.md) § 2).
- Accompagnement : pilote sur une équipe puis vagues (`09` § 9.5, étape 7); présence et durée du
  soutien renforcé *à fixer* (Q-13.13).

## 7. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-13.12a | Recaler les dates et les efforts sur l'échéance du 31 mars 2027 (la feuille de route interne va à mars 2028) | Soumissionnaire |
| Q-13.12b | Ordre de mise en service des deux lots (Gaspésie, Bas-Saint-Laurent) et disponibilité des équipes pilotes | Organisme |
| Q-13.13 | Inventaire des données à reprendre (sources, volumes, formats) et durée du soutien renforcé au démarrage | Organisme, puis soumissionnaire |
