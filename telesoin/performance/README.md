# Essais de charge et niveaux de service

Deux scénarios JMeter, une seule analyse :

- **charge** — le mélange réel d'usage (intervenants, appareils, gestionnaires) sous la charge cible : capacité;
- **inventaire** — **chaque opération** de l'API (643), à faible cadence : aucune erreur serveur et une latence
  bornée par la classe de l'opération (ADR-0163).

| Élément | Fichier |
|---|---|
| Plan de charge (5.6.3, écrit à la main) | `jmeter/telesoin-charge.jmx` |
| Plan d'inventaire (**engendré**, ne pas modifier à la main) | `jmeter/telesoin-inventaire.jmx` |
| Inventaire des opérations : classe, SLO, domaine, stratégie de données | `jmeter/inventaire/operations.csv` (engendré) |
| Règles du générateur : classes, actes sensibles, valeurs nommées | `jmeter/inventaire/classes.csv`, `sensibles.csv`, `valeurs.csv` |
| Pannes connues du profil `dev` (H2), chacune avec sa raison | `jmeter/inventaire/pannes-h2.csv` |
| Instantané de la description OpenAPI (profil `dev`) | `openapi/telesoin-openapi.json` |
| Propriétés (résultats en CSV, témoins) | `jmeter/user.properties` |
| Données d'essai | `jmeter/donnees/intervenants.csv`, `gestionnaires.csv`, `usagers.csv`, `mesures.csv`, `piece-jointe.txt` |
| Engagements (SLA) | `slo/sla.csv` |
| Objectifs et indicateurs (SLO / SLI), classe et scénario de chacun | `slo/slo.csv` |
| Calcul des SLI et verdict | `outils/analyser-sli.py` |
| Générateur du plan d'inventaire | `outils/generer-plan-inventaire.py`, paquet `outils/inventaire/` |
| Porte des outils (essais, couverture ≥ 96 % par fichier, plan à jour, documents) | `outils/verifier.sh` |
| Essai à deux instances (Devis 17.5, ADR-0210) : plan, compte, lanceur | `jmeter/telesoin-deux-instances.jmx`, `jmeter/donnees/deux-instances.csv`, `outils/deux-instances.sh` |
| Résultats de référence | `resultats/<essai>/resultats.jtl`, `sli-mesures.csv`, `sli-par-classe.csv`, `sli-par-requete.csv` |

Documentation : `docs/XX977349-261102/analyse/02_architecture/18_sli_slo_sla_par_classe_d_operation.md`
(SLI, SLO et SLA à atteindre, chaîne de mesure, alertes) et `10_sla_sli_slo_essais_de_charge.md` (profils de
charge).

## Lancer

```bash
# API locale : profil dev (H2 en mémoire, données de démonstration)
java -jar ../telesoin-api/telesoin-bootstrap/target/telesoin-bootstrap-0.1.0-SNAPSHOT.jar \
  --spring.profiles.active=dev --server.port=18080

# Inventaire : chaque opération (≈ 2 min)
jmeter -n -t jmeter/telesoin-inventaire.jmx -q jmeter/user.properties -Jdonnees=jmeter/donnees -Jport=18080 \
  -l resultats/inventaire/resultats.jtl
python3 -I outils/analyser-sli.py resultats/inventaire/resultats.jtl slo/slo.csv resultats/inventaire \
  --profil=inventaire --operations=jmeter/inventaire/operations.csv --pannes-connues=jmeter/inventaire/pannes-h2.csv

# Essai de fumée de la charge (vérifie le plan, 60 s, charge légère)
jmeter -n -t jmeter/telesoin-charge.jmx -q jmeter/user.properties -Jdonnees=jmeter/donnees \
  -Jport=18080 -Jintervenants=4 -Jappareils=2 -Jgestionnaires=1 -JdureeSecondes=60 \
  -l resultats/fumee/resultats.jtl
python3 -I outils/analyser-sli.py resultats/fumee/resultats.jtl slo/slo.csv resultats/fumee --profil=fumee

# Essai de référence (profil de charge cible, en pré-production sur PostgreSQL)
jmeter -n -t jmeter/telesoin-charge.jmx -q jmeter/user.properties -Jdonnees=jmeter/donnees \
  -Jhote=preprod.example -Jport=443 -Jprotocole=https -Jauthentification=session -JmotDePasse="$MOT_DE_PASSE" \
  -Jintervenants=150 -Jappareils=60 -Jgestionnaires=10 -JdureeSecondes=1800 -JmonteeSecondes=300 \
  -l resultats/reference/resultats.jtl -e -o resultats/reference/rapport
python3 -I outils/analyser-sli.py resultats/reference/resultats.jtl slo/slo.csv resultats/reference
```

Le code de sortie de l'analyse vaut 1 si un SLO jugé n'est pas tenu (ou si une opération de l'inventaire n'a pas
été échantillonnée) : l'essai est une porte. `--pannes-connues` ne se passe que sur H2; sur PostgreSQL, toute
erreur serveur compte.

## Régénérer le plan d'inventaire

Après l'ajout, le retrait ou la modification d'un contrôleur, `PlanDInventaireCouvreChaqueOperationTest` échoue
et nomme les opérations en cause. Rafraîchir l'instantané, puis régénérer :

```bash
curl -s -H "X-Telesoin-Utilisateur: essai.performance" -H "X-Telesoin-Etablissement: SQ-CN" \
  -H "X-Telesoin-Roles: ROLE_TS_PILOTAGE" http://localhost:18080/api/openapi \
  | python3 -I -c "import json,sys; d=json.load(sys.stdin); d.pop('servers',None); \
print(json.dumps(d,ensure_ascii=False,indent=1,sort_keys=True))" > openapi/telesoin-openapi.json
python3 -I outils/generer-plan-inventaire.py
outils/verifier.sh        # exige « coverage » (pip install coverage, ou PYTHON_COUVERTURE=<python>)
```

Une opération nouvelle reçoit sa classe et sa stratégie de données par les règles : si elle détruit, clôt,
importe en masse ou touche le compte d'essai, l'inscrire dans `jmeter/inventaire/sensibles.csv` avec sa raison.

## Propriétés

| Propriété | Défaut | Rôle |
|---|---|---|
| `hote`, `port`, `protocole` | `localhost`, `18080`, `http` | Cible |
| `authentification` | `entetes` | `entetes` : en-têtes de développement (profil `dev` seulement; le témoin de session est alors vidé avant chaque requête); `session` : connexion réelle et jeton anti-rejeu |
| `motDePasse` | — | Mot de passe des comptes d'essai en mode `session`; **jamais** écrit dans un fichier du dépôt |
| `intervenants`, `appareils`, `gestionnaires` | 20, 10, 4 | Charge : fils par groupe |
| `dureeSecondes`, `monteeSecondes` | 180, 30 | Charge : durée de l'essai, montée en charge |
| `reflexionMs`, `reflexionVariationMs` | 800, 400 | Charge : temps de réflexion entre deux requêtes |
| `filsInventaire`, `iterationsInventaire`, `pauseInventaireMs` | 1, 1, 100 | Inventaire : fils par classe, passages, pause entre deux opérations |
| `utilisateurInventaire`, `rolesInventaire`, `etablissement` | `admin.capitale`, toutes les habilitations, `SQ-CN` | Inventaire : identité de l'essai; toutes les requêtes restent dans cet établissement |
| `donnees` | `donnees` | Dossier des CSV (relatif au répertoire de lancement) |

Les noms d'échantillonneurs commencent par l'identifiant du SLO qu'ils mesurent (`SLO-3 · …`; dans l'inventaire
`SLO-13 · export · rapports · GET /api/rapports/{code}/csv`) : c'est ainsi que l'analyse les rattache à leur
objectif, à leur classe et à leur domaine. Les requêtes de préparation (`Préparation · …`) et de connexion
(`Session · …`) ne comptent dans aucun SLO.

## Deux instances (Devis 17.5, ADR-0210)

`jmeter/telesoin-deux-instances.jmx` éprouve ce que deux instances de l'API doivent partager : chaque utilisateur
virtuel ouvre sa session sur A puis la lit sur B; le compteur de débit (`RateLimit-Remaining`) doit décroître
strictement d'une requête à l'autre, quelle que soit l'instance; une session fermée sur B est refusée sur A (401);
une présence ouverte en STOMP sur B est vue depuis A. Le témoin de session est porté explicitement d'une instance à
l'autre : rien ne relie A et B que la base et le courtier.

```bash
# PostgreSQL et Artemis en conteneurs, puis l'API A (18081) et l'API B (18082, sans Liquibase)
outils/deux-instances.sh demarrer

jmeter -n -t jmeter/telesoin-deux-instances.jmx -q jmeter/user.properties -Jdonnees=jmeter/donnees \
  -JmotDePasse="$MOT_DE_PASSE" -Jutilisateurs=4 -JdureeSecondes=120 \
  -l resultats/deux-instances-locale/resultats.jtl
python3 -I outils/analyser-sli.py resultats/deux-instances-locale/resultats.jtl slo/slo.csv \
  resultats/deux-instances-locale --profil=fumee

outils/deux-instances.sh arreter
```

`MOT_DE_PASSE` est celui de la cohorte de démonstration du profil `test-postgres`. Tous les fils partagent le compte
de `deux-instances.csv` (le seul intervenant de la cohorte) : son quota de 1 200 requêtes par minute borne
`utilisateurs`; au-delà, les 429 sont des refus légitimes, non des erreurs. Le plan n'écrit rien : SLO-4 n'est pas
échantillonné et l'analyse le signale (code de sortie 1 pour cette seule raison); les SLO jugés sont SLO-1, SLO-3 et
SLO-12. Référence locale (4 utilisateurs, 120 s) : 394 échantillons, 0 erreur, p95 292 ms.

**Témoin négatif.** Relancer B avec `--telesoin.debit.compteur=instance` : l'assertion du compteur doit échouer (11
échecs au relevé du 2026-12-10). Un essai qui passe aussi dans ce cas n'éprouve rien.

**Avec Docker Compose.** `docker compose -f docker-compose.yml -f docker-compose.deux-instances.yml up -d` sert
l'API sur 18081 et 18082 et deux nœuds du serveur média reliés par Redis (`TELESOIN_MEDIA_REDIS_MOTDEPASSE` dans
`.env`); le plan s'y lance tel quel.
