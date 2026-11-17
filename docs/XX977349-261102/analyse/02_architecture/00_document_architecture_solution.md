# Document d'architecture de solution (DAS)

**Solution :** VINA SAD — informatisation des soins à domicile, plateforme multi-établissement
**Appel d'offres :** XX977349-261102 (Santé Québec — Bas-Saint-Laurent, mandataire; lot 1 Gaspésie, lot 2 Bas-Saint-Laurent)
**Version :** 1.0 — 2026-11-16 · **Statut :** proposé (le Devis n'est pas reçu : les fonctions SAD restent des propositions)
**Base existante :** `telesoin/` (Angular 21, Spring Boot 3.5 / Java 21 hexagonal, PostgreSQL 16, Expo)

> Ce document est le point d'entrée de l'architecture. Il résume et relie les vues détaillées :
>
> | Vue | Document |
> |---|---|
> | Architecture logique et choix technologiques | [01_architecture_solution.md](01_architecture_solution.md) |
> | Données (MCD, dictionnaire) | [02_mcd.md](02_mcd.md) |
> | Interactions (séquences) | [03_sequences.md](03_sequences.md) |
> | Processus métier (BPMN 2.0) | [04_bpmn_2_tableaux.md](04_bpmn_2_tableaux.md) |
> | Sécurité intégrée | [05_securite_donnees_interoperabilite.md](05_securite_donnees_interoperabilite.md) |
> | Paramétrage dynamique (tenants, modules, référentiels) | [06_modele_dynamique_parametrage.md](06_modele_dynamique_parametrage.md) |
> | Modèle C4 (C1 à C4) | [07_c4_modele.md](07_c4_modele.md) |
> | Disponibilité, continuité, RPO/RTO, SLA/SLO/SLI | [08_disponibilite_continuite_slo.md](08_disponibilite_continuite_slo.md) |
> | Déploiement et environnements | [09_deploiement.md](09_deploiement.md) |
> | Décisions (ADR) | [../05_gouvernance/adr/](../05_gouvernance/adr/README.md) |

---

## 1. Contexte et objectifs

### 1.1 Contexte d'affaires

Deux établissements de l'Est du Québec acquièrent, par un contrat à commandes adjugé au **prix le plus
bas**, une licence d'utilisation d'une solution d'informatisation des soins à domicile. Le contrat
lie chacun d'eux au fournisseur, pour 4 ans + 1 option (Gaspésie) et 3 ans + 3 options
(Bas-Saint-Laurent). Les obligations de sécurité, d'hébergement au Canada, de journalisation, de
soutien et de réversibilité sont fixées par le Contrat; les fonctions sont au Devis (absent).

### 1.2 Objectifs de la solution

| # | Objectif | Mesure de réussite |
|---|---|---|
| O1 | Soutenir le parcours SAD : demande, évaluation, plan, planification, visite, fin d'épisode | Parcours complet utilisable par une équipe pilote (R5) |
| O2 | Servir plusieurs établissements sur **une** plateforme, chacun cloisonné | Zéro accès inter-tenant aux essais d'architecture et d'intrusion |
| O3 | Adapter la solution **par configuration** (modules, listes, rôles, formulaires, cycles de vie) | Aucune livraison logicielle pour ajouter une valeur de liste, un rôle ou un formulaire |
| O4 | Respecter les obligations contractuelles dès le premier jour | Journal 12 mois, export libre, incidents, SLA mesurés avant le pilote |
| O5 | Obtenir et conserver la certification TGV du MSSS | Certification avant tout déploiement (Régie 1.06.21) |
| O6 | Coût d'exploitation compatible avec une adjudication au plus bas prix | Instance partagée, paramétrage sans développement |

### 1.3 Portée

| Dans la portée | Hors portée |
|---|---|
| Plateforme multi-tenant, espace super-administrateur, catalogue de modules | Dossier médical électronique complet (DME) de l'établissement |
| Paramétrage dynamique par établissement | Facturation des services aux usagers |
| Modules SAD (selon Devis) et modules existants (dossier de santé, télésurveillance, IA, désactivés par défaut) | Gestion de paie et RH (seulement lecture des horaires, si exigée) |
| Application intervenant hors ligne, espace usager existant | Matériel (appareils) fourni aux intervenants — à confirmer |
| Obligations contractuelles : audit, sécurité, soutien, réversibilité, destruction | Migration de données historiques — à confirmer (Q 42-43) |

---

## 2. Parties prenantes et RACI

### 2.1 Parties prenantes

| Partie | Rôle | Intérêt principal |
|---|---|---|
| Santé Québec Bas-Saint-Laurent (mandataire) | Pilote l'appel d'offres; établissement du lot 2 | Conformité, prix, continuité |
| Santé Québec Gaspésie | Établissement du lot 1 | Adaptation à son organisation (territoire étendu, hors ligne) |
| Directions SAPA / SAD des établissements | Propriétaires métier | Parcours cliniques, indicateurs |
| Intervenants (infirmières, TS, ergothérapeutes, auxiliaires) | Utilisateurs terrain | Rapidité, hors ligne, peu de saisie |
| Usagers et proches aidants | Bénéficiaires | Accessibilité, clarté, confidentialité |
| Responsables de la sécurité et de l'accès à l'information (établissements) | Gardiens de la conformité (A-2.1, R-22.1) | Cloisonnement, journaux, incidents |
| MSSS — Bureau de certification (TGV) | Certificateur | Sécurité, interopérabilité, performance |
| Fournisseur (nous) | Éditeur et exploitant | Qualité, SLA, marge |
| Hébergeur infonuagique canadien | Sous-traitant d'hébergement | Contrat, localisation |

### 2.2 Matrice RACI

**R** réalise · **A** approuve et répond · **C** consulté · **I** informé.
SQ = établissement (Santé Québec, chaque lot) · ORG = organisme public mandataire · RSI-F = responsable
sécurité du fournisseur · EXP = exploitation du fournisseur · DEV = équipe produit · SA = super-admin ·
TA = administrateur du tenant (chez l'établissement).

| Activité | SQ métier | ORG | TA | SA | DEV | EXP | RSI-F | MSSS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Préciser les besoins (Devis, ateliers) | A | C | C | I | R | I | C | — |
| Valider l'architecture et les ADR | C | C | I | I | R/A | C | C | — |
| Ouvrir un tenant, activer les modules contractuels | C | I | I | R/A | — | C | I | — |
| Paramétrer listes, rôles, formulaires, cycles de vie | A | — | R | C | C | — | — | — |
| Créer les comptes et attribuer les rôles | A | — | R | — | — | — | I | — |
| Développer, tester, livrer une version | I | I | I | I | R/A | C | C | — |
| Approuver une mise en production | A | C | C | I | R | R | C | — |
| Exploiter, superviser, sauvegarder | I | I | — | C | C | R/A | C | — |
| Traiter une demande de soutien P1-P4 | C | I | C | C | C | R/A | C | — |
| Gérer un événement de sécurité (10.23.05) | C | I (signalement immédiat) | I | I | C | R | A | — |
| Obtenir et maintenir la certification TGV | C | I | — | — | R | R | R | A |
| Autoriser un usage d'IA (10.26) | A | A | I | R (registre) | C | — | C | — |
| Approuver un sous-traitant ou un lieu d'hébergement | C | A | — | R | — | R | C | — |
| Exporter les données (10.09) | A | C | R | C | — | C | — | — |
| Extraction et destruction de fin de contrat | A | A | I | R | — | R | R | — |
| Évaluer le rendement du fournisseur (11.05) | C | A/R | — | — | I | I | I | — |

---

## 3. Besoins fonctionnels (synthèse)

Détail : [03_exigences_fonctionnelles.md](../01_analyse/03_exigences_fonctionnelles.md) et
[08_exigences_plateforme_dynamique.md](../01_analyse/08_exigences_plateforme_dynamique.md).

| Domaine | Capacités | Force | Module | Stories |
|---|---|---|---|---|
| Plateforme | Registre et cycle de vie des tenants, contrats, licences, modèles de paramétrage | MANDAT / SOURCE | `plateforme` | US-101 à US-107 |
| Paramétrage | Référentiels, rôles, paramètres, organisation, formulaires, cycles de vie, notifications | MANDAT | socle | US-201 à US-209 |
| Conformité | Journal ≥ 12 mois, minimisation, export, réversibilité, destruction, incidents, soutien, versions, documentation, IA, hébergement | SOURCE | socle de conformité | US-301 à US-311 |
| Demande et accueil | Réception, triage, priorisation, liste d'attente | PROPOSITION | `sad-demande` | US-401 |
| Usager | Identification, doublons, proches, milieu de vie | PROPOSITION | `usager` | US-402 |
| Évaluation et plan | Évaluation standardisée signée, PI/PII/PSI | PROPOSITION | `sad-evaluation`, `sad-plan` | US-403, US-404 |
| Planification et terrain | Agenda, visites, tournée hors ligne, documentation de visite | PROPOSITION | `sad-planification`, `sad-terrain` | US-405 à US-407 |
| Notes et statistiques | Signature, cosignature, verrouillage, I-CLSC | PROPOSITION | `sad-notes`, `sad-statistiques` | US-408, US-409 |
| Services, fin, communication, indicateurs | Services d'aide, fin d'épisode et transfert, messagerie, tableaux de bord | PROPOSITION | divers | US-410 à US-413 |
| Existants | Dossier de santé, télésurveillance, assistant et aide à l'interprétation | Existant | `dossier-sante`, `telesurveillance`, `ia-assistance` | — |

---

## 4. Exigences non fonctionnelles (synthèse)

Détail : [04_exigences_non_fonctionnelles.md](../01_analyse/04_exigences_non_fonctionnelles.md) et
[08_disponibilite_continuite_slo.md](08_disponibilite_continuite_slo.md).

| Qualité | Exigence | Source | Cible retenue |
|---|---|---|---|
| Disponibilité | Taux au Devis; interruption ≥ 5 jours = résiliation | Contrat 10.08, 13.02 d | SLO 99,9 % mensuel (proposition) |
| Continuité | Mesures du Devis | Contrat 10.04 | RTO 2 h, RPO 15 min (proposition) |
| Soutien | P1/P2 réponse 30 min (3 h hors heures), résolution 3 h; P3 12 h; P4 48 h | Contrat 10.19 | SLA contractuel, mesuré |
| Performance | Attestée par la TGV | Contrat 10.27 | p95 < 800 ms en lecture, < 1,5 s en écriture |
| Sécurité | Cycle de vie complet, incidents, vérification | Contrat 10.23 | Voir [05](05_securite_donnees_interoperabilite.md) |
| Résidence des données | Canada, relève et sauvegardes comprises | Contrat 10.23.04 | Deux régions canadiennes |
| Traçabilité | Date et auteur, ≥ 12 mois | Contrat 10.12 | Journal chaîné, rétention paramétrable ≥ 12 mois |
| Réversibilité | Accès libre; extraction ≤ 30 j; destruction ≤ 60 j | Contrat 10.06, 10.09, 10.23.06 | Export disponible dès R2 |
| Accessibilité | — | Standard interne SGQRI 008 3.0 / WCAG 2.2 AA | Zéro violation axe-core, 4 largeurs |
| Langue | Interface et soutien en français | Contrat 10.03 | Français du Québec par défaut, i18n |
| Qualité logicielle | — | Standard interne | Couverture ≥ 96 % globale et par classe, MSI ≥ 80 % |

---

## 5. Principes directeurs

| # | Principe | Énoncé | Justification | Conséquences |
|---|---|---|---|---|
| PD-1 | **Configuration avant développement** | Toute variation entre établissements s'exprime par des données (modules, référentiels, rôles, formulaires, cycles de vie) | Mandat « tout dynamique »; Devis inconnu; plus bas prix | Moteurs génériques, ADR-0004 à 0011 |
| PD-2 | **Une plateforme, des tenants cloisonnés** | Instance partagée, isolation logique vérifiée en base | Coût, homogénéité, mises à jour uniques | RLS, clé par tenant (ADR-0001, 0003, 0015) |
| PD-3 | **Refus par défaut** | Aucun accès sans module actif, permission et portée | Données de santé | Garde unique serveur |
| PD-4 | **Le super-admin ne voit aucune donnée de santé** | L'exploitant administre la plateforme, jamais les dossiers | A-2.1, R-22.1, confiance | Permission plateforme hors catalogue tenant |
| PD-5 | **Canada d'abord** | Tout traitement de renseignements au Canada, outils de soutien compris | Contrat 10.23.04 | Registre d'hébergement (US-311) |
| PD-6 | **Réversibilité native** | Les données se sortent à tout moment, dans un format documenté | Contrat 10.09 | Export dès R2 (US-303) |
| PD-7 | **Domaine indépendant** | Le domaine ne dépend d'aucun cadriciel; ports et adaptateurs | Testabilité, longévité sur 6 ans | ArchUnit en CI |
| PD-8 | **Sécurité et accessibilité intégrées** | Contrôles et essais dès la story, pas en fin de projet | TGV, SGQRI 008 | Définition de « terminé » |
| PD-9 | **Observable par conception** | Chaque SLO a son SLI mesuré automatiquement | SLA contractuels | Section 08 |
| PD-10 | **IA sous autorisation** | Fonctions d'IA désactivées par défaut, activées par tenant après autorisation écrite | Contrat 10.26 | ADR-0016, US-310 |
| PD-11 | **Mobile terrain hors ligne, sans fuite** | L'intervenant travaille sans réseau; ce qui est stocké sur l'appareil est chiffré et borné dans le temps | Territoires ruraux (Gaspésie) | ADR-0012 |
| PD-12 | **Ne rien inventer** | Ce qui n'est pas au Devis reste « proposition » jusqu'à confirmation | Plus bas prix, conformité | Étiquettes SOURCE / MANDAT / PROPOSITION |

---

## 6. Vue d'ensemble de la solution

```mermaid
flowchart LR
  subgraph Utilisateurs
    SA((Super-admin))
    TA((Admin tenant))
    INT((Intervenants))
    USG((Usagers, proches))
    AUD((Auditeur de l'organisme))
  end
  subgraph Plateforme[VINA SAD — hébergée au Canada]
    WEB[Application web<br/>Angular]
    MOBI[App intervenant<br/>hors ligne]
    MOBU[App usager]
    API[API Spring Boot<br/>modules activables]
    DB[(PostgreSQL<br/>RLS)]
    OBJ[(Stockage chiffré)]
  end
  SA & TA & INT & AUD --> WEB
  INT --> MOBI
  USG --> MOBU
  WEB & MOBI & MOBU --> API --> DB & OBJ
  API <-.à confirmer.-> EXT[I-CLSC · index patient · RH]
```

Détail des conteneurs et composants : [07_c4_modele.md](07_c4_modele.md).

---

## 7. Décisions d'architecture

Registre complet : [ADR](../05_gouvernance/adr/README.md). Décisions structurantes :

| Décision | ADR | Alternative écartée |
|---|---|---|
| Instance multi-tenant unique | 0001 | Instance par lot |
| `tenant_id` + Row Level Security | 0003 | Schéma ou base par tenant |
| Attributs sémantiques au lieu de codes | 0004 | Énumérations dans le code |
| Catalogue de modules auto-déclaré | 0005 | Interrupteurs de fonctionnalités codés |
| Référentiels génériques | 0006 | Une table par liste |
| Rôles dynamiques | 0007 | Énumération `Role` |
| Machine à états interne | 0011 | Moteur BPMN embarqué (Camunda, Flowable) |
| Journal chaîné | 0013 | Journal applicatif simple |
| Effacement cryptographique | 0015 | Suppression ligne à ligne seule |

---

## 8. Risques d'architecture

| Risque | Effet | Parade |
|---|---|---|
| Devis très différent des propositions SAD | Refonte de modules | PD-1 : l'essentiel se règle par configuration |
| Moteurs génériques trop complexes pour les administrateurs | Paramétrage mal fait | Modèles de paramétrage (US-106), formation (US-309), aperçu avant publication |
| Performance des requêtes avec RLS et JSON | SLO de latence manqué | Champs critiques indexés (`formulaire_reponse_indexee`), essais de charge en R5 |
| Hors ligne : conflits et appareils perdus | Perte de données, fuite | Synchronisation idempotente, chiffrement, effacement à distance (MDM) |
| Certification TGV tardive | Déploiement bloqué | Dossier en R2, essais de sécurité continus |
| Dépendance à un seul hébergeur canadien | Indisponibilité régionale | Relève dans une 2e région canadienne (08) |

---

## 9. Traçabilité

| Exigence | Vue d'architecture | Story | Vérification |
|---|---|---|---|
| Contrat 10.12 (journaux) | 05, 06 | US-301 | Essai d'intégration de la chaîne d'empreintes |
| Contrat 10.19 (soutien) | 08 | US-307 | SLI de délai par priorité |
| Contrat 10.23.04 (Canada) | 09 | US-311 | Inventaire d'infrastructure comparé au registre |
| Contrat 10.23.05 (incidents) | 05, 03 S8, 04 P10 | US-306 | Exercice semestriel |
| Contrat 10.23.06 (destruction) | 05, 09 | US-305 | Répétition en préproduction |
| Mandat (tout dynamique) | 06, 07 | EP-1, EP-2 | ArchUnit, essais de schéma, essais d'interface |
| Accessibilité | 07 (C3 interface) | Toutes les stories à écran | axe-core, 4 largeurs |
