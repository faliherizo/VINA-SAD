# Essais de charge et niveaux de service

| Élément | Fichier |
|---|---|
| Plan JMeter (5.6.3) | `jmeter/telesoin-charge.jmx` |
| Propriétés (résultats en CSV, témoins) | `jmeter/user.properties` |
| Données d'essai | `jmeter/donnees/intervenants.csv`, `gestionnaires.csv`, `usagers.csv`, `mesures.csv` |
| Engagements (SLA) | `slo/sla.csv` |
| Objectifs et indicateurs (SLO / SLI) | `slo/slo.csv` |
| Calcul des SLI et verdict | `outils/analyser-sli.py` |
| Résultats de référence | `resultats/<essai>/sli-mesures.csv`, `sli-par-requete.csv` |

Documentation : `docs/XX977349-261102/analyse/02_architecture/10_sla_sli_slo_essais_de_charge.md`.

## Lancer

```bash
# Essai de fumée (vérifie le plan, 60 s, charge légère)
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

Le code de sortie de l'analyse vaut 1 si un SLO mesuré n'est pas tenu : l'essai est une porte.

## Propriétés

| Propriété | Défaut | Rôle |
|---|---|---|
| `hote`, `port`, `protocole` | `localhost`, `18080`, `http` | Cible |
| `authentification` | `entetes` | `entetes` : en-têtes de développement (profil `dev` seulement); `session` : connexion réelle et jeton anti-rejeu |
| `motDePasse` | — | Mot de passe des comptes d'essai en mode `session`; **jamais** écrit dans un fichier du dépôt |
| `intervenants`, `appareils`, `gestionnaires` | 20, 10, 4 | Fils par groupe |
| `dureeSecondes`, `monteeSecondes` | 180, 30 | Durée de l'essai, montée en charge |
| `reflexionMs`, `reflexionVariationMs` | 800, 400 | Temps de réflexion entre deux requêtes |
| `donnees` | `donnees` | Dossier des CSV (relatif au répertoire de lancement) |

Les noms d'échantillonneurs commencent par l'identifiant du SLO qu'ils mesurent (`SLO-3 · …`,
`SLO-4 · …`) : c'est ainsi que l'analyse les rattache à leur objectif.
