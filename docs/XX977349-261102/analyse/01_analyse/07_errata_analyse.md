# 7. Errata — corrections apportées à l'analyse précédente

Relecture du 2026-11-16, ligne à ligne, des trois PDF contre l'analyse livrée. Une copie de la
version antérieure est conservée hors dépôt (scratchpad de session) pour comparaison.

## 7.1 Erreurs factuelles

| # | Document corrigé | Énoncé erroné ou incomplet | Correction (source) |
|---|---|---|---|
| E-01 | `02_architecture/*`, 16 stories, `05_gouvernance` (H-05) | Pile proposée « React / PWA + Spring » ; notes de stories « jamais uniquement dans React » | La solution actuelle est **Angular 21** (web), **Spring Boot 3.5 hexagonal / Java 21**, **PostgreSQL 16 + Liquibase**, **React Native / Expo** (mobile usager). Le choix Angular est documenté dans `telesoin/README.md` §1. Toute l'architecture est réalignée. |
| E-02 | `04_exigences_non_fonctionnelles` ENF-014 | Journalisation : « détail à vérifier » | Le Contrat 10.12.01 est explicite : journaux démontrant **date et auteur** des opérations sur les données, conservés **au moins 12 mois**; accès de l'organisme sur demande (10.12.02). |
| E-03 | `04_exigences_non_fonctionnelles` ENF-015 | Taux de disponibilité « non reproduit dans les pièces, vérifier le texte intégral » | Le texte intégral est lu : la clause 10.08 **renvoie au Devis**. La valeur n'existe pas dans les pièces reçues. |
| E-04 | `03_exigences_fonctionnelles` FONC-S10 | Sortie : « modalités détaillées à vérifier » | Contrat 10.06 : extraction et remise **dans les 30 jours** suivant l'expiration, format **lisible, exploitable, couramment utilisé**. Contrat 10.09 : accès libre aux données **sans contrepartie** monétaire ou autre. |
| E-05 | `06_questions` Q5 | « La TGV doit-elle être détenue au dépôt? » posée comme question ouverte | Réponse dans la Régie 1.06.21 : une solution **non certifiée** est recevable si l'annexe 7.00 décrit mesures et échéancier; **aucun déploiement** avant obtention. La question est reformulée (date butoir, périmètre). |
| E-06 | `questions/questions.md` | Plusieurs questions dont la réponse figure aux documents (délais SLA, région d'hébergement, ajustement des prix au renouvellement, frais d'extraction, validation humaine IA, attestations d'assurance…) | Section « Réponses déjà présentes dans les documents » ajoutée en tête du fichier. |
| E-07 | `05_exigences_contractuelles` §5.1 | « Les établissements participants peuvent être liés individuellement » | Plus précis : le Contrat **lie chacun** des établissements participants au fournisseur (préambule D); tout établissement participant **doit** s'approvisionner auprès du fournisseur retenu et ne peut procéder hors regroupement (8.01). |
| E-08 | `04_exigences_non_fonctionnelles` §4.1 | Niveaux 3 et 4 : « hors heures non précisé » | Exact, mais à compléter : seuls les niveaux 1 et 2 sont des **urgences** donnant droit à intervention hors heures (10.19.02); les niveaux 3-4 ne courent que pendant les heures de soutien. |
| E-09 | `02_architecture/01` | Modules « Form Builder, Rules Registry » sans gestion des **tenants, modules activables ni référentiels administrables** | Exigence du mandat (2026-11-16) : tout dynamique, tenants gérés par super-admin, modules activables par tenant, listes gérées par l'admin du tenant. Ajout de `01_analyse/08_exigences_plateforme_dynamique.md` et `02_architecture/06_modele_dynamique_parametrage.md`. |
| E-10 | `02_architecture/02_mcd` | MCD sans entité Tenant/Module/Référentiel; `Etablissement.lot_id` | Le lot est une notion **contractuelle** (Gaspésie = lot 1, BSL = lot 2), pas une colonne du modèle : un tenant porte un **contrat** (lot, durée, options) géré par le super-admin. MCD refait. |

## 7.2 Omissions comblées

| # | Élément omis | Source | Intégré dans |
|---|---|---|---|
| O-01 | Pénalité de **25 %** pour une Entreprise américaine | Régie 1.15 | 01, 02 |
| O-02 | Validité des soumissions **45 jours** (+30) ; irrévocabilité dès l'ouverture | Régie 1.06.15, 10.03 | 01, 02 |
| O-03 | **Autorisation de contracter AMP** si le contrat (options comprises) ≥ 1 M$ | Régie 1.08.08 | 01, 02 |
| O-04 | Questions irrecevables à ≤ 5 jours ouvrables du dépôt; addenda prix ≥ 7 jours | Régie 1.04.01, 1.05.02 | 01, 06 |
| O-05 | **Consortium interdit**; établissement au Québec ou territoire d'un accord exigé | Régie 1.06.24, 1.03 | 02 |
| O-06 | **Interdiction de se présenter** dans les établissements pendant l'AO | Régie 10.07 | 02 |
| O-07 | Questionnaire de non-participation à transmettre si l'on ne soumissionne pas | Régie 10.08 | 02 |
| O-08 | Renouvellement **+3 %**; transition jusqu'à **6 mois**; prix **fermes** | Contrat 2.02, 2.03 · Régie 2.02 | 01, 05 |
| O-09 | Paiement **annuel** de la licence, 30 jours; mentions obligatoires de facture (n° de bon de commande) | Contrat 3.01-3.02 | 05 |
| O-10 | Assurances : RC générale **2 M$**/sinistre (+ auto non-propriétaire 2 M$), RC professionnelle **2 M$** maintenue **6 mois** après le contrat, **cyberrisques**; preuves à J+15 | Contrat 10.01 | 02, 05 |
| O-11 | Résiliation sans préavis si les opérations du fournisseur sont interrompues **≥ 5 jours consécutifs** | Contrat 13.02 d) | 04, 05 |
| O-12 | Résiliation si une mise à jour **supprime une fonctionnalité importante** ou rend la solution non conforme | Contrat 13.03 d) | 04, 05 |
| O-13 | Changement de contrôle (> 50 % des votes, fusion…) = motif de résiliation | Contrat 0.01.05, 13.04 | 05 |
| O-14 | Limite de responsabilité = montants du Bordereau des **12 mois** précédents | Contrat 10.28.04 | 05 |
| O-15 | Destruction selon **NIST 800-88**, portée exhaustive (caches, conteneurs, clés, billetterie, préproduction), **journaux d'effacement 3 ans**, remise en **10 jours ouvrables** | Contrat annexe 10.23.06 A | 04, ST de destruction |
| O-16 | Interface, documentation, formation, soutien **en français** (Charte) | Contrat 10.03 | 04 |
| O-17 | Utiliser uniquement des produits/services technologiques **autorisés par l'organisme** pour traiter les renseignements de santé à distance | Contrat 10.23.03 d) iii) | 04 |
| O-18 | Grille d'**évaluation du rendement** (6 facteurs, pondérations 5-3-3-5-3-1) dans les 60 jours suivant la fin | Contrat 11.05, annexe 11.05 | 05 |
| O-19 | Remplacement de la solution : même prix ou inférieur, refus possible si non équivalente | Régie 1.14.02 b) · Contrat 10.14 | 05 |
| O-20 | Différends : négociation → médiation → arbitrage (30 jours), un seul arbitre | Contrat 12.02 | 05 |

## 7.3 Incohérences des documents d'appel d'offres (à signaler au client)

| # | Incohérence | Question |
|---|---|---|
| I-01 | Contrat **10.26.01** « Utilisation de l'IA — Autorisation préalable requise » contient en réalité le texte de la **certification TGV** (copie de 10.27). La règle d'autorisation préalable de l'IA n'est donc énoncée nulle part explicitement; seules 10.26.02 à 10.26.05 la supposent. | Q-P0-09 |
| I-02 | La liste des annexes du Contrat cite 10.14.02, 10.24.03, 10.24.06 A/B/C; le corps du texte cite 10.13.02, 10.23.03, 10.23.06 A/B/C. | Q-P0-10 |
| I-03 | Régie 0.01.01 apparaît deux fois (« Accord intergouvernemental » et « Contrat à commandes ») : numérotation décalée de la terminologie. | Sans incidence, à signaler |
| I-04 | Formulaire, annexe 7.00 Hébergement : renvoie à « la partie 10.00 du Contrat »; la Régie 1.06.02 renvoie à 10.23.04. | Sans incidence (10.23.04 est dans la partie 10.00) |
| I-05 | L'engagement de confidentialité (annexe 10.23.03) ne mentionne que Santé Québec Bas-Saint-Laurent, alors que le lot 1 lie Santé Québec Gaspésie. | Q-P0-11 |
