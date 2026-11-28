# 10. SLA, SLI, SLO et essais de charge

> Complète [08 — Disponibilité, continuité et niveaux de service](08_disponibilite_continuite_slo.md)
> par la **mesure** : comment chaque indicateur est calculé, quels essais le produisent, sur quelles
> données, et avec quel verdict. Les objectifs **par classe d'opération** (lecture, écriture, export,
> authentification, public), le scénario « inventaire » qui exerce chacune des 643 opérations de l'API et les
> alertes de consommation du budget sont au [document 18](18_sli_slo_sla_par_classe_d_operation.md) (ADR-0163). Les définitions de référence vivent dans deux fichiers CSV versionnés
> avec le code, lus par l'outil d'analyse : un seuil ne peut pas différer entre ce document et la
> porte qui l'applique.
>
> | Fichier | Contenu |
> |---|---|
> | [`telesoin/performance/slo/sla.csv`](../../../../telesoin/performance/slo/sla.csv) | 11 engagements contractuels |
> | [`telesoin/performance/slo/slo.csv`](../../../../telesoin/performance/slo/slo.csv) | 15 objectifs, leur SLI, seuil, fenêtre, budget d'erreur, classe d'opération et scénario qui les juge |
> | [`telesoin/performance/jmeter/donnees/*.csv`](../../../../telesoin/performance/jmeter/donnees/) | Données d'essai (comptes, usagers, mesures) |
> | `telesoin/performance/resultats/<essai>/sli-*.csv` | Mesures produites par chaque essai |

## 10.1 Trois niveaux, trois rôles

| Niveau | Qui s'engage, envers qui | Exemple | Conséquence d'un manquement |
|---|---|---|---|
| **SLA** | Le fournisseur envers l'organisme (contrat) | Réponse P1 en 30 min (10.19.03) | Contractuelle : évaluation de rendement, résiliation |
| **SLO** | L'équipe envers elle-même, **plus strict** que le SLA | Disponibilité API 99,9 % quand le SLA proposé est 99,5 % | Gel des livraisons non correctives (politique du budget d'erreur) |
| **SLI** | Une mesure automatique, sans jugement humain | Requêtes `/api/**` < 500 ÷ requêtes totales | — c'est le thermomètre |

La marge entre SLO et SLA est voulue : on dépense le budget d'erreur interne bien avant de toucher
l'engagement contractuel.

## 10.2 Engagements (SLA)

Source unique : `slo/sla.csv`.

| ID | Engagement | Source | Cible | SLO qui le protège |
|---|---|---|---|---|
| SLA-01 | Réponse P1/P2, heures de soutien | 10.19.03 | 30 min | SLO-8 |
| SLA-02 | Réponse P1/P2, hors heures | 10.19.03 | 3 h | SLO-8 |
| SLA-03 | Résolution P1/P2 | 10.19.03 | 3 h | SLO-8 |
| SLA-04 | Réponse / résolution P3 | 10.19.03 | 12 h / 12 h | SLO-8 |
| SLA-05 | Réponse / résolution P4 | 10.19.03 | 48 h / 48 h | SLO-8 |
| SLA-06 | Disponibilité | 10.08 (au Devis) | Au Devis (proposition : 99,5 %) | SLO-1, SLO-2 |
| SLA-07 | Interruption des opérations du fournisseur | 13.02 d) | < 5 jours | SLO-10 |
| SLA-08 | Extraction de fin de contrat | 10.06 | ≤ 30 jours | — (US-304) |
| SLA-09 | Attestation de destruction | 10.23.06 b) iv) | ≤ 60 jours | — (US-305) |
| SLA-10 | Signalement d'un événement de sécurité | 10.23.05 b) | Immédiat | — (US-306) |
| SLA-11 | Journaux disponibles | 10.12 | ≥ 12 mois | — (FONC-S02) |

## 10.3 Objectifs et indicateurs (SLO / SLI)

Source unique : `slo/slo.csv`. La colonne « JMeter » indique si l'essai de charge mesure l'objectif;
les autres se mesurent en production (sondes, relais de courriel, outil de soutien, sauvegardes).

| ID | SLO | SLI — définition exacte | Seuil | Fenêtre | Budget d'erreur | JMeter |
|---|---|---|---|---|---|---|
| SLO-1 | Disponibilité de l'API | Requêtes `/api/**` à statut < 500 (ou sans réponse) ÷ requêtes | ≥ 99,9 % | 30 j glissants | 43 min/mois | oui |
| SLO-2 | Disponibilité de bout en bout | Sondes synthétiques réussies ÷ sondes (1/min, 2 régions) | ≥ 99,9 % | 30 j | 43 sondes | non |
| SLO-3 | Latence de lecture | p95 de la durée des lectures courantes (classe `lecture` : `GET` hors exports, authentification et points publics) | ≤ 800 ms | 30 j | 5 % au-dessus | oui |
| SLO-4 | Latence d'écriture | p95 des écritures (classe `ecriture` : `POST/PUT/PATCH/DELETE` hors exports, authentification et points publics) | ≤ 1 500 ms | 30 j | 5 % | oui |
| SLO-5 | Synchronisation hors ligne | Lots acquittés sans erreur ÷ lots | ≥ 99,5 % | 30 j | 0,5 % | non (US-407) |
| SLO-6 | Fraîcheur du paramétrage | p99 publication → visibilité | ≤ 60 000 ms (60 s) | 30 j | — | non (US-203) |
| SLO-7 | Notifications | Remises ÷ émises | ≥ 99 % | 30 j | 1 % | non |
| SLO-8 | Soutien | P1/P2 répondues dans le SLA ÷ P1/P2 | 100 % | mois civil | 0 | non |
| SLO-9 | Sauvegarde | Vérifiées ÷ planifiées | 100 % | mois civil | 0 | non |
| SLO-10 | Restauration | Exercices réussis dans le RTO ÷ exercices | 100 % | trimestre | 0 | non |
| SLO-11 | Débit d'ingestion soutenu | Mesures acceptées (202) par seconde, profil de référence | ≥ 20 req/s *(proposition)* | durée de l'essai | — | oui |
| SLO-12 | Erreurs sous charge | Réponses 5xx (ou sans réponse) ÷ réponses | ≤ 0,1 % | durée de l'essai | — | oui |
| SLO-13 | Latence des exports | p95 de la classe `export` (fichiers, rapports, téléversements) | ≤ 5 000 ms | 30 j | 5 % au-dessus | oui (inventaire) |
| SLO-14 | Latence de l'authentification | p95 de la classe `authentification` | ≤ 1 200 ms | 30 j | 5 % au-dessus | oui (inventaire) |
| SLO-15 | Latence des points publics | p95 de la classe `public` (sans session) | ≤ 800 ms | 30 j | 5 % au-dessus | oui (inventaire) |

**SLO-11** est une proposition : environ 200 usagers télésurveillés transmettant chacun une
quinzaine de mesures par jour produisent une moyenne inférieure à 1 req/s; 20 req/s couvre les
retransmissions groupées après une coupure (lots jusqu'à 500 mesures) avec une marge d'un ordre de
grandeur. Il sera recalé sur la volumétrie du Devis.

### Politique du budget d'erreur

| Budget consommé (30 j) | Décision |
|---|---|
| < 50 % | Livraisons normales |
| 50 – 100 % | Revue de chaque livraison par l'équipe d'exploitation; essai de charge obligatoire avant mise en production |
| > 100 % | Gel des livraisons non correctives jusqu'au retour sous le seuil; analyse post-incident |

## 10.4 Essais de charge (JMeter)

### Deux scénarios

| Scénario | Plan | Ce qu'il prouve | SLO jugés |
|---|---|---|---|
| **charge** | `jmeter/telesoin-charge.jmx`, écrit à la main | Le mélange réel d'usage tient ses objectifs sous la charge cible | 1, 3, 4, 11, 12 |
| **inventaire** | `jmeter/telesoin-inventaire.jmx`, **engendré** depuis la description OpenAPI | Chacune des 643 opérations répond sans erreur serveur, en un temps borné par sa classe | 1, 3, 4, 12, 13, 14, 15 et la couverture |

Le scénario inventaire, ses règles de données (identifiants recensés, données créées par le plan, cibles
inexistantes pour les actes sensibles) et sa porte de couverture sont décrits au
[document 18](18_sli_slo_sla_par_classe_d_operation.md) et dans l'[ADR-0163](../05_gouvernance/adr/ADR-0163-essais-de-performance-de-chaque-operation.md).

### Plan de charge

`telesoin/performance/jmeter/telesoin-charge.jmx` — trois groupes, qui reproduisent le mélange réel :

| Groupe | Fils (défaut) | Données | Échantillonneurs | SLO |
|---|---|---|---|---|
| Intervenants — consultation clinique | 20 | `intervenants.csv`, `usagers.csv` | file d'alertes, cohorte, dossier d'un usager, tâches | SLO-3 |
| Appareils — ingestion | 10 | `mesures.csv` (horodatage calculé à l'envoi) | `POST /api/ingestion/mesures` | SLO-4, SLO-11 |
| Gestion — pilotage et administration | 4 | `gestionnaires.csv` | journal détaillé, licences | SLO-3 |

Chaque réponse est vérifiée (statut attendu). Le nom de chaque échantillonneur commence par le SLO
qu'il mesure : `analyser-sli.py` les rattache sans table de correspondance.

**Authentification.** Deux modes : `entetes` (en-têtes de développement, profil `dev` seulement —
refusés en production) et `session` (connexion réelle, témoin de session et jeton anti-rejeu, une
fois par fil). Le mot de passe des comptes d'essai passe par `-JmotDePasse`, jamais par un fichier. En mode
`entetes`, le témoin de session est vidé avant chaque requête : depuis novembre 2026, l'API répond 401 à une
requête qui présente le témoin d'une identité par en-têtes (constat de l'essai du 2026-11-28 : 22 % de 401 sans ce
correctif).

### Profils

| Profil | Fils (int./app./gest.) | Durée | Réflexion | Usage | Débit jugé |
|---|---|---|---|---|---|
| **Fumée** | 4 / 2 / 1 | 60 s | 800 ± 400 ms | À chaque changement du plan; vérifie le plan et les latences à vide | Non |
| **Référence** | 150 / 60 / 10 | 30 min (montée 5 min) | 800 ± 400 ms | Avant chaque version, en pré-production sur PostgreSQL | Oui |
| **Pointe** | 300 / 120 / 20 | 15 min | 400 ± 200 ms | Trimestriel : marge au-delà de la référence | Oui |
| **Endurance** | référence | 8 h | référence | Avant mise en production majeure : fuites mémoire, pool de connexions | Oui |

### Verdict

`outils/analyser-sli.py <resultats.jtl> slo/slo.csv <sortie>` produit `sli-par-requete.csv`
(percentiles par échantillonneur), `sli-par-classe.csv` (les mêmes indicateurs par classe d'opération) et
`sli-mesures.csv` (chaque SLO mesurable, sa valeur, son seuil, sa conformité). Un SLO que le scénario ne
mesure pas (colonne `scenarios` de `slo.csv`) est rapporté « non mesuré », sans faire échouer l'essai. Il sort en erreur si un SLO n'est pas tenu : l'essai est une **porte de livraison**,
pas un rapport qu'on lit quand on y pense.

## 10.5 Résultats

### Essai de fumée — poste de développement (2026-11-17)

Conditions : API en profil `dev` (H2 en mémoire, données de démonstration) sur le poste de
développement, **pendant l'exécution de la suite bout en bout** sur la même machine. Ces chiffres
**prouvent que le plan fonctionne**; ils ne mesurent pas la capacité de la production.

| SLO | Valeur | Seuil | Verdict |
|---|---:|---:|---|
| SLO-1 Disponibilité | 100,0 % | ≥ 99,9 % | ✅ |
| SLO-3 Latence de lecture (p95) | 68 ms | ≤ 800 ms | ✅ |
| SLO-4 Latence d'écriture (p95) | 89 ms | ≤ 1 500 ms | ✅ |
| SLO-11 Débit d'ingestion | 1,8 req/s | ≥ 20 req/s | non évalué (profil fumée) |
| SLO-12 Erreurs sous charge | 0,0 % | ≤ 0,1 % | ✅ |

365 requêtes, 0 erreur. Détail : `telesoin/performance/resultats/reference-locale/`.

### Essais de fumée — poste de développement (2026-11-28)

Scénario de charge (60 s, 4/2/1 fils) : 317 requêtes, 0 erreur, p95 lecture 203 ms, p95 écriture 101 ms
(`resultats/fumee-locale/`). Scénario inventaire : 643 opérations toutes échantillonnées, aucune erreur serveur
hors les quatre pannes propres à H2 énumérées dans `jmeter/inventaire/pannes-h2.csv`, chaque classe sous son
seuil (`resultats/inventaire-locale/`, détail au [document 18 § 18.9](18_sli_slo_sla_par_classe_d_operation.md)).

### Essai de référence

À exécuter en pré-production (PostgreSQL géré, même dimensionnement que la production) avant la
première mise en service; ses `sli-mesures.csv` seront versés ici. Tant qu'il n'a pas eu lieu,
**aucun engagement de capacité n'est pris** sur la base des essais locaux.
