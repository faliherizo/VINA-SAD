# 18. SLI, SLO et SLA à atteindre — par classe d'opération

> Ce document dit **quoi atteindre** et **comment c'est mesuré**, pour chacune des 643 opérations de l'API.
> Il complète [10 — SLA, SLI, SLO et essais de charge](10_sla_sli_slo_essais_de_charge.md) (le scénario de charge
> réaliste et ses profils) et [08 — Disponibilité, continuité et niveaux de service](08_disponibilite_continuite_slo.md)
> (RPO, RTO, continuité). Décision : [ADR-0163](../05_gouvernance/adr/ADR-0163-essais-de-performance-de-chaque-operation.md).
>
> **Les seuils ne s'écrivent qu'à un endroit** : `telesoin/performance/slo/slo.csv` (objectifs) et
> `telesoin/performance/slo/sla.csv` (engagements). Les tableaux ci-dessous les reprennent; l'essai
> `outils/essais/test_documentation.py` échoue si un seuil, une fenêtre, une cible ou une correspondance SLA → SLO
> de ce document ou du document 10 diffère des fichiers CSV.

## 18.1 Trois niveaux

| Niveau | Ce que c'est | Qui le fixe | Où il vit |
|---|---|---|---|
| **SLI** — indicateur | Une mesure automatique : bons événements ÷ événements valides, ou un percentile de durée | L'équipe, par définition exacte (§ 18.3) | Calculé par `analyser-sli.py` (essais) et par les règles Prometheus (production) |
| **SLO** — objectif | Le seuil interne que le SLI doit tenir sur une fenêtre, avec son budget d'erreur | L'équipe, plus strict que le SLA | `slo/slo.csv` |
| **SLA** — engagement | Ce que le contrat promet à l'organisme, et ses conséquences | Le contrat (10.08, 10.19.03, …) | `slo/sla.csv` |

Un SLO protège un SLA : on épuise le budget d'erreur interne bien avant de toucher l'engagement contractuel.

## 18.2 Chaîne de mesure

```mermaid
flowchart LR
  subgraph Code
    C[Contrôleurs Spring] --> O["/api/openapi<br/>(description servie)"]
  end
  subgraph Essais["Essais de performance (telesoin/performance)"]
    O -->|instantané versionné| I[openapi/telesoin-openapi.json]
    I --> G[outils/generer-plan-inventaire.py]
    R[jmeter/inventaire/*.csv<br/>classes · sensibles · valeurs] --> G
    S[slo/slo.csv] --> G
    G --> P[jmeter/telesoin-inventaire.jmx<br/>jmeter/inventaire/operations.csv]
    H[jmeter/telesoin-charge.jmx<br/>scénario de charge] --> J
    P --> J[JMeter 5.6.3]
    J -->|resultats.jtl| A[outils/analyser-sli.py]
    S --> A
    A --> V[sli-mesures.csv<br/>sli-par-classe.csv<br/>sli-par-domaine.csv<br/>verdict : code de sortie]
  end
  subgraph Production
    C --> M[Micrometer<br/>http.server.requests]
    M --> PR[Prometheus<br/>regles-prometheus.yml]
    SY[Sonde synthétique<br/>sonde-synthetique.py] --> PR
    PR --> AM[Alertmanager] --> IN[Registre des incidents<br/>gravité P1 à P4]
  end
  T1[PlanDInventaireCouvreChaqueOperationTest] -. compare .-> O
  T1 -. compare .-> I
  T1 -. compare .-> P
```

Deux sources de mesure, une seule définition :

| Source | Ce qu'elle mesure | Quand | Juge |
|---|---|---|---|
| **JMeter** (scénarios `charge` et `inventaire`) | Durée vue du client, statut de chaque réponse | À chaque changement du plan (fumée), avant chaque version (référence, en pré-production sur PostgreSQL) | `analyser-sli.py` : code de sortie 1 si un SLO n'est pas tenu |
| **Prometheus** (production) | `http_server_requests_seconds` par gabarit d'adresse (`uri`), méthode et statut; sondes synthétiques | En continu, fenêtres de 5 min à 30 j | Règles d'enregistrement et d'alerte de `telesoin/outils/supervision/regles-prometheus.yml` |

La durée JMeter inclut le réseau et la file d'attente du serveur; celle de Micrometer commence à l'entrée du
contrôleur. À charge égale, le SLI JMeter est donc le plus sévère des deux : un essai tenu promet la production.

## 18.3 Classes d'opération

Chaque opération de la description OpenAPI reçoit une classe, par la première règle de
`jmeter/inventaire/classes.csv` qui la désigne (motif sur « VERBE /chemin », chacune avec sa raison); à défaut,
`GET` est une **lecture** et tout autre verbe une **écriture**. La classe fixe le SLO de latence.

| Classe | Opérations | Ce qu'elle regroupe | SLO de latence |
|---|---:|---|---|
| `lecture` | 257 | Consultations courantes : tableaux de bord, dossiers, listes, référentiels | SLO-3 |
| `ecriture` | 315 | Créations, modifications, transitions d'état, suppressions | SLO-4 |
| `export` | 44 | Fichiers produits à la demande (CSV, PDF, tableur, contenu d'une pièce), rapports calculés, téléversements et imports | SLO-13 |
| `authentification` | 17 | Session, second facteur, questions de récupération, mot de passe | SLO-14 |
| `public` | 10 | Ouvertes sans session : connexion fédérée, libellés de connexion, OData, webhooks, accusé de fin de contrat, récepteur d'Alertmanager | SLO-15 |
| **Total** | **643** | Toutes les opérations de l'instantané du 2026-11-28 | |

Les nombres sont ceux de `jmeter/inventaire/operations.csv`, régénéré avec le plan.

## 18.4 Indicateurs (SLI) — définitions exactes

Un **événement valide** est une requête `/api/**` reçue. Un échec « sans réponse » (connexion refusée, délai
dépassé : code JMeter non numérique) compte comme une erreur serveur.

| SLI | Bons événements ÷ événements valides (ou percentile) | Mesure JMeter | Mesure en production |
|---|---|---|---|
| SLI-1 Disponibilité de l'API | Réponses à statut < 500 ÷ réponses | Tous les échantillonneurs `SLO-*` | `telesoin:sli1_disponibilite_api:ratio30j` |
| SLI-2 Disponibilité de bout en bout | Sondes réussies ÷ sondes (1/min, 2 régions) | — | `telesoin:sli2_sondes_reussies:ratio30j` |
| SLI-3 Latence de lecture | p95 de la durée des opérations de classe `lecture` | Échantillonneurs `SLO-3 · …` | `telesoin:sli3_lectures_sous_800ms:ratio30j` (part des `GET` sous 800 ms ≥ 95 %) |
| SLI-4 Latence d'écriture | p95 de la durée des opérations de classe `ecriture` | `SLO-4 · …` | `telesoin:sli4_ecritures_sous_1500ms:ratio30j` |
| SLI-11 Débit d'ingestion | Mesures acceptées (202) par seconde | `SLO-4 · POST /api/ingestion…` du scénario de charge | `telesoin:requetes_api:taux5m{uri="/api/ingestion/mesures"}` |
| SLI-12 Erreurs sous charge | Réponses 5xx ÷ réponses, pendant l'essai | Tous les `SLO-*` | `telesoin:erreurs_serveur_api:taux5m` ÷ `telesoin:requetes_api:taux5m` |
| SLI-13 Latence des exports | p95 de la durée des opérations de classe `export` | `SLO-13 · …` | Écart E-PERF-1 (§ 18.9) |
| SLI-14 Latence de l'authentification | p95 de la durée des opérations de classe `authentification` | `SLO-14 · …` | Écart E-PERF-1 |
| SLI-15 Latence des points publics | p95 de la durée des opérations de classe `public` | `SLO-15 · …` | Écart E-PERF-1 |
| Part utile (informative) | Réponses 2xx ÷ réponses, par classe et par domaine | `sli-par-classe.csv`, `sli-par-domaine.csv` | — |
| Couverture de l'inventaire | Opérations échantillonnées ÷ opérations de `operations.csv` | Ligne `COUVERTURE` de `sli-mesures.csv` | — |

Le percentile est celui du rang le plus proche (méthode des rapports JMeter). Les SLI 5 à 10 (synchronisation,
paramétrage, notifications, soutien, sauvegarde, restauration) ne relèvent pas d'un essai HTTP; leur source est
décrite au document 10 § 10.3.

## 18.5 Objectifs (SLO) à atteindre

| SLO | Indicateur | Classe | Seuil | Fenêtre | Budget d'erreur | Scénario qui le juge |
|---|---|---|---|---|---|---|
| SLO-1 | Disponibilité de l'API | toutes | ≥ 99,9 % | 30 j glissants | 43 min/mois | charge, inventaire |
| SLO-2 | Disponibilité de bout en bout | — | ≥ 99,9 % | 30 j glissants | 43 sondes | production seulement |
| SLO-3 | Latence de lecture | `lecture` | ≤ 800 ms | 30 j glissants | 5 % au-dessus | charge, inventaire |
| SLO-4 | Latence d'écriture | `ecriture` | ≤ 1 500 ms | 30 j glissants | 5 % au-dessus | charge, inventaire |
| SLO-11 | Débit d'ingestion soutenu | — | ≥ 20 req/s | durée de l'essai | — | charge (profils référence, pointe, endurance) |
| SLO-12 | Taux d'erreur applicatif sous charge | toutes | ≤ 0,1 % | durée de l'essai | — | charge, inventaire |
| SLO-13 | Latence des exports et traitements lourds | `export` | ≤ 5 000 ms | 30 j glissants | 5 % au-dessus | inventaire |
| SLO-14 | Latence de l'authentification | `authentification` | ≤ 1 200 ms | 30 j glissants | 5 % au-dessus | inventaire |
| SLO-15 | Latence des points publics | `public` | ≤ 800 ms | 30 j glissants | 5 % au-dessus | inventaire |

SLO-5 à SLO-10 sont au document 10 § 10.3, avec les mêmes fichiers pour source.

**Pourquoi ces seuils.** 800 ms est le délai au-delà duquel une consultation clinique cesse de paraître
immédiate; 1,5 s laisse à une écriture la validation, le journal inaltérable et la transaction. Un export
assemble et chiffre un fichier : 5 s reste acceptable pour un geste rare et explicite. L'authentification dérive
volontairement un mot de passe (fonction de hachage lente) : 1,2 s. Les points publics sont les plus exposés aux
abus : 800 ms, avec le quota en amont.

**Lecture du budget d'erreur.** Un SLO de 99,9 % sur 30 jours admet 0,1 % de requêtes en erreur, soit environ
43 minutes d'indisponibilité totale. Un SLO de latence « p95 ≤ s » admet que 5 % des requêtes de la classe
dépassent s sur la fenêtre. La politique de consommation (livraisons normales, revue, gel) est au document 10
§ 10.3.

## 18.6 Engagements (SLA) et les SLO qui les protègent

| SLA | Engagement | Source | Cible contractuelle | SLO |
|---|---|---|---|---|
| SLA-01 | Réponse à une demande P1/P2 pendant les heures de soutien | Contrat 10.19.03 | 30 min | SLO-8 |
| SLA-02 | Réponse à une demande P1/P2 hors heures | Contrat 10.19.03 | 3 h | SLO-8 |
| SLA-03 | Résolution P1/P2 (correction ou contournement appliqué) | Contrat 10.19.03 | 3 h | SLO-8 |
| SLA-04 | Réponse et résolution P3 | Contrat 10.19.03 | 12 h / 12 h | SLO-8 |
| SLA-05 | Réponse et résolution P4 | Contrat 10.19.03 | 48 h / 48 h | SLO-8 |
| SLA-06 | Disponibilité | Contrat 10.08 (taux au Devis) | Au Devis (proposition : 99,5 %) | SLO-1, SLO-2 |
| SLA-07 | Interruption des opérations du fournisseur | Contrat 13.02 d) | < 5 jours | SLO-10 |
| SLA-08 | Extraction de fin de contrat | Contrat 10.06 | ≤ 30 jours | — |
| SLA-09 | Attestation de destruction | Contrat 10.23.06 b) iv) | ≤ 60 jours | — |
| SLA-10 | Signalement d'un événement de sécurité | Contrat 10.23.05 b) | Immédiat | — |
| SLA-11 | Journaux disponibles | Contrat 10.12 | ≥ 12 mois | — |

Aucun SLA ne porte sur la latence : les SLO 3, 4 et 13 à 15 sont des engagements **internes**, qui protègent
SLA-06 (une API trop lente est perçue comme indisponible, et la sonde synthétique de SLO-2 échoue au-delà de son
délai). Les SLA sans SLO se suivent par processus (US-304 à US-306, FONC-S02), non par une mesure continue.

## 18.7 Alertes de consommation du budget (burn rate)

Le **taux de consommation** est le rythme auquel le budget s'épuise : 1 l'épuise en exactement 30 jours, 14,4 en
deux jours. Chaque alerte exige deux fenêtres — une longue qui prouve la durée, une courte qui prouve que cela
dure encore — pour ne réveiller personne pour un pic résorbé.

| Taux | Fenêtres (longue / courte) | Budget consommé à l'alerte | Gravité | État |
|---|---|---|---|---|
| 14,4 | 1 h / 5 min | 2 % | P1 — appel immédiat | **En place** pour SLO-1 (`TelesoinBudgetDErreurConsommeVite`) |
| 6 | 6 h / 30 min | 5 % | P2 | Proposé (E-PERF-2) |
| 1 | 3 j / 6 h | 10 % | P3 — billet | Proposé (E-PERF-2) |

Pour SLO-1, l'expression en place est :
`ratio_erreurs(1h) > 14,4 × 0,001 et ratio_erreurs(5m) > 14,4 × 0,001`, où
`ratio_erreurs(f) = Σ rate(http_server_requests_seconds_count{status=~"5.."}[f]) ÷ Σ rate(…_count[f])`.
Pour un SLO de latence « 95 % sous s », la même forme s'applique au ratio des requêtes **au-dessus** de s
(`1 − bucket{le="s"} ÷ count`), avec un budget de 0,05 : l'alerte P1 se déclenche quand plus de 72 %
(14,4 × 0,05) des requêtes de la classe dépassent s depuis une heure. Les alertes de latence en place
(`TelesoinLatenceDeLectureHorsObjectif`, `…DEcritureHorsObjectif`) sont des seuils de p95 sur 15 minutes, P3.

## 18.8 Exécuter les essais et lire le verdict

Depuis `telesoin/performance`, l'API démarrée (profil `dev` : `java -jar …/telesoin-bootstrap-*.jar
--spring.profiles.active=dev --server.port=18080`) :

```bash
# Scénario « inventaire » : chaque opération, à faible cadence (≈ 2 min sur un poste)
jmeter -n -t jmeter/telesoin-inventaire.jmx -q jmeter/user.properties -Jdonnees=jmeter/donnees -Jport=18080 \
  -l resultats/inventaire/resultats.jtl
python3 -I outils/analyser-sli.py resultats/inventaire/resultats.jtl slo/slo.csv resultats/inventaire \
  --profil=inventaire --operations=jmeter/inventaire/operations.csv --pannes-connues=jmeter/inventaire/pannes-h2.csv

# Scénario « charge » : le mélange réel intervenants / appareils / gestionnaires (doc 10 § 10.4)
jmeter -n -t jmeter/telesoin-charge.jmx -q jmeter/user.properties -Jdonnees=jmeter/donnees -Jport=18080 \
  -Jintervenants=4 -Jappareils=2 -Jgestionnaires=1 -JdureeSecondes=60 -l resultats/fumee/resultats.jtl
python3 -I outils/analyser-sli.py resultats/fumee/resultats.jtl slo/slo.csv resultats/fumee --profil=fumee
```

`--pannes-connues` ne sert **qu'au profil `dev`** (H2) : les opérations qui y sont énumérées emploient du SQL propre
à PostgreSQL. Sur PostgreSQL, on ne le passe pas.

**Le verdict** est le code de sortie : 0 tous les SLO jugés sont tenus; 1 au moins un ne l'est pas (la liste est
imprimée); 2 usage incorrect ou résultats vides. `sli-mesures.csv` en donne le détail :

| Colonne `conforme` | Sens |
|---|---|
| `oui` / `non` | SLO jugé, tenu ou non |
| `non évalué (fumee)`, `non évalué (inventaire)` | Débit : une charge volontairement faible ne dit rien de la capacité |
| `non mesuré (scénario charge)` | SLO d'une classe que le scénario de charge n'exerce pas (13 à 15) : jugé par l'inventaire |

Un SLO **dû** par le scénario (colonne `scenarios` de `slo.csv`) sans aucun échantillon est `non` : un essai qui
n'a rien mesuré n'a rien prouvé.

**Propriétés du scénario inventaire** : `filsInventaire` (1), `iterationsInventaire` (1), `pauseInventaireMs`
(100), `utilisateurInventaire` (`admin.capitale`), `rolesInventaire` (toutes les habilitations),
`etablissement` (`SQ-CN`), `authentification` et `motDePasse` comme au scénario de charge.

## 18.9 Essai de fumée du 2026-11-28 (poste de développement, profil `dev`, H2)

Chiffres qui **prouvent que les plans fonctionnent**, pas la capacité de la production : la même machine
exécutait en parallèle une vérification complète du dépôt.

**Inventaire** — 686 requêtes (643 opérations + 43 de préparation), couverture 100 %.

| Classe | Requêtes | Part 2xx | 5xx | p95 | SLO | Verdict |
|---|---:|---:|---:|---:|---|---|
| `lecture` | 257 | 62,6 % | 0 | 198 ms | ≤ 800 ms | ✅ |
| `ecriture` | 315 | 4,4 % | 1 (panne H2 connue) | 104 ms | ≤ 1 500 ms | ✅ |
| `export` | 44 | 22,7 % | 3 (pannes H2 connues) | 251 ms | ≤ 5 000 ms | ✅ |
| `authentification` | 17 | 35,3 % | 0 | 168 ms | ≤ 1 200 ms | ✅ |
| `public` | 10 | 20,0 % | 0 | 6 ms | ≤ 800 ms | ✅ |

**Charge (fumée, 60 s, 4/2/1 fils)** — 317 requêtes, 0 erreur; SLO-1 100 %, p95 lecture 203 ms, p95 écriture
101 ms, SLO-12 0 %.

Les résultats bruts et les fichiers `sli-*.csv` sont dans `telesoin/performance/resultats/inventaire-locale/` et
`resultats/fumee-locale/`.

## 18.10 Limites et écarts ouverts

- **La part utile des écritures est faible (≈ 5 %)**, par construction : une suppression, une transition sur une
  ressource que le plan n'a pas créée, une modification d'un paramétrage de l'établissement et tout acte sensible
  (`jmeter/inventaire/sensibles.csv`) visent un identifiant inexistant ou reçoivent un corps refusé; les corps
  composés depuis le schéma ne satisfont pas toujours les règles métier (400, 422). L'inventaire mesure donc pour
  les écritures surtout les **chemins de refus**, ce qu'il doit prouver : aucune erreur serveur et une latence
  bornée sur chaque opération. Les chemins d'écriture réussis à fort volume (ingestion) sont mesurés par le
  scénario de charge.
- **E-PERF-1 — SLI de production par classe.** Les règles Prometheus distinguent lectures (`GET`) et écritures
  (autres verbes), pas encore les classes `export`, `authentification` et `public` : un export lent compte
  aujourd'hui dans SLI-3. À ajouter : une règle d'enregistrement par classe, l'expression régulière des `uri`
  engendrée depuis `operations.csv`, et ses cas dans `essais-regles.yml` (vérifiés par `promtool`, dans Docker).
- **E-PERF-2 — alertes de consommation à 6 et 1.** Seule l'alerte à 14,4 existe; les deux autres paliers du
  § 18.7 sont à écrire avec leurs essais `promtool`.
- **L'essai de référence sur PostgreSQL** (pré-production, profil de référence du document 10) reste à exécuter;
  aucun engagement de capacité n'est pris sur la base des essais locaux.
