# 9. Traçabilité des exigences fonctionnelles — état de la solution

> Établie le 2026-11-17 sur la branche `develop`, à partir du **code**, non des intentions : chaque
> statut cite la preuve (point d'entrée, cas d'utilisation, écran) et le test bout en bout qui la
> vérifie. Source des exigences : [03_exigences_fonctionnelles.md](03_exigences_fonctionnelles.md).
>
> Les tests bout en bout sont dans `telesoin-ui/e2e/exigences/`, un fichier par famille, avec leurs
> données dans `telesoin-ui/e2e/exigences/donnees/*.json`. Une exigence **manquante** a son test
> marqué `fixme` : il documente le critère d'acceptation et échouera le jour où l'on retirera la
> marque sans avoir livré la fonction.

## Légende

| Statut | Signification |
|---|---|
| ✅ Implémentée | Fonction livrée, vérifiée par un test bout en bout |
| 🟡 Partielle | Une part livrée et testée; le reste est nommé, avec sa story |
| ❌ Manquante | Aucune fonction livrée; story planifiée |
| ⚪ Hors logiciel | Engagement de service ou de processus (formation, soutien) : prouvé par un livrable, non par du code |

## Synthèse

| Famille | Total | ✅ | 🟡 | ❌ | ⚪ |
|---|---:|---:|---:|---:|---:|
| SOURCE (FONC-S) | 16 | 4 | 7 | 3 | 2 |
| MANDAT (DYN) | 9 | 1 | 2 | 6 | 0 |
| PROPOSITION SAD (FONC-P) | 14 | 3 | 5 | 6 | 0 |
| Transversales (FONC-T) | 7 | 0 | 6 | 1 | 0 |
| **Total** | **46** | **8** | **20** | **16** | **2** |

**Lecture honnête** : la solution actuelle couvre bien la **télésurveillance** (mesures, protocoles,
alertes, questionnaires, messagerie, dossier de santé) et le **socle multi-établissement**. Elle ne
couvre pas encore le cœur **SAD** (demande, évaluation, plan, planification, terrain, I-CLSC) ni la
**plateforme dynamique** (référentiels, rôles, paramètres, formulaires, workflows), qui forment
l'essentiel des stories restantes de la [roadmap](../03_roadmap_stories/01_roadmap.md). Les
exigences PROPOSITION restent à confirmer par le Devis, non reçu.

## 3.1 SOURCE

| ID | Exigence | Statut | Preuve dans le code | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| FONC-S01 | Licence multi-établissement | ✅ | Registre unique `GererLesEtablissements`; cloisonnement de chaque lecture (`exigerMemeEtablissement`); postes `GET /api/utilisation/licences` | — | `source.spec.ts` › S01 | US-101 |
| FONC-S02 | Journalisation (date, auteur, ≥ 12 mois, accès de l'organisme) | 🟡 | `@Journalise` + `AspectJournalisation` (auteur, établissement, acte, horodatage, réussite); aucune purge; **journal détaillé consultable** `GET /api/utilisation/journal` (ajouté le 2026-11-17) | Inaltérabilité (chaînage d'empreintes, ADR-0013) | `source.spec.ts` › S02 | US-301 |
| FONC-S03 | Accès libre aux données, format exploitable | 🟡 | `GET /api/extraction/{jeu}.json/.csv/.xlsx/.pdf` + dictionnaire | Export **complet** du tenant (données identifiantes, toutes tables) | `source.spec.ts` › S03 | US-303 |
| FONC-S04 | Transmission sur demande, format structuré | 🟡 | Même extraction | Demande tracée avec délai | `source.spec.ts` › S04 | US-303 |
| FONC-S05 | Extraction de fin de contrat (≤ 30 j) | ❌ | — | Lot complet, manifeste, remise | `source.spec.ts` › S05 (fixme) | US-304 |
| FONC-S06 | Destruction sur instruction, reddition | ❌ | — | — | `source.spec.ts` › S06 (fixme) | US-305 |
| FONC-S07 | Destruction de fin de contrat, attestation ≤ 60 j | ❌ | — | — | `source.spec.ts` › S07 (fixme) | US-305 |
| FONC-S08 | Événements de sécurité | 🟡 | Refus d'accès journalisés (`reussi = false`); appareils inconnus refusés (`ConnecterUnAppareil`) | Registre d'incidents, signalement, rapport | `source.spec.ts` › S08 | US-306 |
| FONC-S09 | Soutien technique priorisé | ⚪ | — | Processus de soutien, outil de billetterie | — | US-307 |
| FONC-S10 | Documentation d'utilisateur | 🟡 | Guide intégré `GET /api/aide`, écran `/aide` | Documentation du formateur | `source.spec.ts` › S10 | US-309 |
| FONC-S11 | Formation | ⚪ | — | Plan et matériel de formation | — | US-309 |
| FONC-S12 | Mises à jour sans retrait de fonction | 🟡 | Catalogue : un module retiré est daté, jamais effacé, et signalé au démarrage (US-103) | Registre des versions et notes de livraison | `source.spec.ts` › S12 | US-308 |
| FONC-S13 | Gouvernance de l'IA | 🟡 | Moteur `local` par défaut; module `ia-assistance` désactivable par établissement (US-104); consentement de l'usager à l'aide; validation humaine des synthèses (`StatuerUneSynthese`) | Autorisation écrite par tenant, registre des usages | `source.spec.ts` › S13 | US-310 |
| FONC-S14 | Interface en français | ✅ | Interface et messages d'erreur en français; libellés de modules traduits (`i18n/libelles.properties`) | — | `source.spec.ts` › S14 | Transverse |
| FONC-S15 | Minimisation, pseudonymisation | ✅ | Jeu d'évaluation pseudonymisé (`Pseudonyme`, `JeuDeDonnees`); consentements par usage | — | `source.spec.ts` › S15 | US-302 |
| FONC-S16 | Ajout d'établissements en cours de contrat | ✅ | Inscription au registre et premier administrateur (US-101, US-102) | — | `source.spec.ts` › S16 | US-101 |

## 3.2 MANDAT

| ID | Exigence | Statut | Preuve | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| DYN-01 | Espace super-administrateur | 🟡 | Inscrire, suspendre, réactiver, renommer; premier administrateur | Clôture, contrat, région | `mandat.spec.ts` › DYN-01 | US-101, US-102 |
| DYN-02 | Catalogue et activation par tenant | ✅ | `/exploitation/modules`; panneau « Modules »; garde unique | Configuration par JSON Schema | `mandat.spec.ts` › DYN-02 | US-103, US-104 |
| DYN-03 | Référentiels gérés par le tenant | ❌ | — (énumérations Java : `Role`, `Parametre`, `NiveauAlerte`…) | Tout | `mandat.spec.ts` › DYN-03 (fixme) | US-201–203 |
| DYN-04 | Rôles dynamiques | ❌ | — (rôles codés `Role`) | Tout | fixme | US-204 |
| DYN-05 | Paramètres typés par tenant | ❌ | — | Tout | fixme | US-205 |
| DYN-06 | Modèles de tenant | ❌ | — | Tout | fixme | US-106 |
| DYN-07 | Formulaires dynamiques versionnés | 🟡 | Questionnaires versionnés, immuables, adaptatifs (conditions d'affichage) — pour l'usager | Moteur général de formulaires (évaluations, notes) | `mandat.spec.ts` › DYN-07 | US-207 |
| DYN-08 | Workflows configurables | ❌ | — (cycles de vie codés) | Tout | fixme | US-208 |
| DYN-09 | Navigation calculée par le serveur | ❌ | Plan de navigation **côté client**, filtré par rôle | Calcul serveur selon modules et permissions | fixme | US-105 |

## 3.3 PROPOSITION SAD (à confirmer par le Devis)

| ID | Capacité | Statut | Preuve | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| FONC-P01 | Demande de services, triage | ❌ | — | Tout | fixme | US-401 |
| FONC-P02 | Identification de l'usager, proches, milieu de vie | 🟡 | Registre des usagers (NAM validé, recherche); espaces proche et milieu de vie | Rapprochement de doublons, index patient | `sad.spec.ts` › P02 | US-402 |
| FONC-P03 | Évaluations standardisées | ❌ | — | OEMC / ISO-SMAF | fixme | US-403 |
| FONC-P04 | Plan d'intervention / PSI | ❌ | — | Tout | fixme | US-404 |
| FONC-P05 | Planification des visites | ❌ | — | Tout | fixme | US-405 |
| FONC-P06 | Terrain hors ligne | ❌ | — (l'application mobile est celle de l'usager) | Tout | fixme | US-406, US-407 |
| FONC-P07 | Notes évolutives, correction tracée | 🟡 | `DocumenterUneIntervention` : note non modifiable, correction ajoutée et liée (AD-24) | Signature, cosignature, verrouillage | `sad.spec.ts` › P07 | US-408 |
| FONC-P08 | Statistiques I-CLSC | ❌ | — | Tout | fixme | US-409 |
| FONC-P09 | Services d'aide, équipements | 🟡 | Parc d'appareils (cycle logistique) | Services d'aide, EÉSAD, fournitures | `sad.spec.ts` › P09 | US-410 |
| FONC-P10 | Fin d'épisode, transfert | 🟡 | Clôture d'épisode de suivi (`GererEpisodeSuivi`) | Transfert inter-équipe | `sad.spec.ts` › P10 | US-411 |
| FONC-P11 | Messagerie, notifications | ✅ | Messagerie et temps réel, rappels réglables | — | `sad.spec.ts` › P11 | US-412 |
| FONC-P12 | Tableaux de bord | 🟡 | File d'alertes, cohorte, rapports, volumétrie | Indicateurs SAD (attente, délais, visites) | `sad.spec.ts` › P12 | US-413 |
| FONC-P13 | Télésurveillance | ✅ | Ingestion, protocoles, alertes, questionnaires, objets connectés | — | `sad.spec.ts` › P13 | Existant |
| FONC-P14 | Assistance IA, désactivée par défaut | ✅ | Moteur `local` par défaut; module désactivable; consentement | — | `sad.spec.ts` › P14 | US-310 |

## 3.4 Transversales

| ID | Règle | Statut | Preuve | Manque | Test e2e | Story |
|---|---|---|---|---|---|---|
| FONC-T01 | Autorisation serveur : permission + tenant + module + portée | 🟡 | Rôle, établissement (cloisonnement), **module actif** (US-104), équipe (`estMembreDe`) | Permissions dynamiques | `transverses.spec.ts` › T01 | US-204 |
| FONC-T02 | Auteur, horodatage, provenance, historique; pas de suppression | 🟡 | Auteur et horodatage sur les faits cliniques; provenance des questionnaires; mode de collecte des mesures; notes corrigées par ajout | Généralisation, preuve d'absence de suppression | `transverses.spec.ts` › T02 | US-301 |
| FONC-T03 | Aucune liste métier en dur | ❌ | — | Référentiels | fixme | US-201–203 |
| FONC-T04 | Valeur utilisée désactivée, non supprimée | 🟡 | Organisation : équipes désactivées, non supprimées | Référentiels | `transverses.spec.ts` › T04 | US-202 |
| FONC-T05 | Configuration publiée versionnée et immuable | 🟡 | Protocoles et questionnaires versionnés; la donnée référence sa version | Généralisation | `transverses.spec.ts` › T05 | US-207 |
| FONC-T06 | Module désactivé : API refusées, écrans masqués, données conservées | 🟡 | API refusées en 404 `erreur.module-indisponible`, données conservées (US-104) | Écrans masqués | `transverses.spec.ts` › T06 | US-105 |
| FONC-T07 | Export structuré, dictionnaire, manifeste, empreintes | 🟡 | Dictionnaire des données, quatre formats | Manifeste et empreintes | `transverses.spec.ts` › T07 | US-303 |

## Ce qui est ajouté dans ce changement

| Exigence | Ajout |
|---|---|
| FONC-S02 | Consultation du **journal détaillé** par l'administration de l'établissement : qui, quand, quel acte, sur quel dossier, réussi ou refusé, filtrable par période et paginé — l'organisme peut désormais « démontrer date et auteur » sans demande au fournisseur |

Les exigences ❌ relèvent de stories entières (référentiels, rôles, formulaires, workflows, cœur
SAD); elles sont traitées dans l'ordre de la roadmap, une à une, et cette matrice est mise à jour à
chaque livraison.
