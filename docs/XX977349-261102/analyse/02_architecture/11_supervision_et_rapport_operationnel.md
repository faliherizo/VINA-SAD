# 11. Supervision, sondes et données du rapport opérationnel

> Complète [08 § 8.6 — Observabilité](08_disponibilite_continuite_slo.md) et
> [10 — SLA, SLI, SLO](10_sla_sli_slo_essais_de_charge.md) par **ce que l'API publie réellement**
> depuis le lot TI 13 (ADR-0049), et par la source de chaque rubrique du rapport opérationnel mensuel
> (Devis 13.8). Règle de ce document : **un chiffre non mesuré n'apparaît pas**. Aucune instance de
> production n'existe encore; l'exemple de rapport ci-dessous montre donc des sources, non des valeurs.

## 11.1 Ce que l'API publie

| Signal | Adresse | Accès | Contenu |
|---|---|---|---|
| Vie | `/actuator/health/liveness` | public, sans détail | Le processus répond. Échec → redémarrer l'instance. |
| Disponibilité | `/actuator/health/readiness` | public, sans détail | Le processus **et la base** répondent. Échec → retirer l'instance de la rotation, sans la redémarrer. |
| Métriques | `/actuator/prometheus` | jeton porteur `TELESOIN_SUPERVISION_JETON` seulement; fermé sans jeton | Format Prometheus. `http_server_requests_seconds_{count,sum,bucket}` par `uri` (gabarit d'adresse), `method`, `status`, `outcome`; seuils 0,2 / 0,5 / 0,8 / 1,5 / 2 s; étiquette `application="telesoin-api"`; métriques JVM, pool de connexions, Tomcat. Aucune étiquette ne porte de personne ni d'établissement. |
| En-têtes de quota | toute réponse `/api/**` | — | `RateLimit-Limit`, `RateLimit-Remaining`, `RateLimit-Reset`; 429 + `Retry-After` au-delà. |
| Version | toute réponse `/api/**` | — | `Api-Version: 1`. |

Le collecteur se configure ainsi chez l'hébergeur (le jeton est un secret de l'environnement, jamais
du dépôt) :

```yaml
scrape_configs:
  - job_name: telesoin-api
    metrics_path: /actuator/prometheus
    authorization:
      type: Bearer
      credentials_file: /etc/prometheus/secrets/telesoin-supervision-jeton
    static_configs:
      - targets: ['api-1.interne:8080', 'api-2.interne:8080']   # chaque instance, pas le répartiteur
rule_files:
  - regles-prometheus.yml   # telesoin/outils/supervision/
```

## 11.2 Sondes synthétiques

| Sonde | Quoi | Fréquence | Depuis | Mesure |
|---|---|---|---|---|
| Disponibilité par instance | `GET /actuator/health/readiness` sur chaque instance | 15 s | répartiteur / orchestrateur | Rotation |
| Parcours de bout en bout | [`telesoin/outils/supervision/sonde-synthetique.py`](../../../../telesoin/outils/supervision/sonde-synthetique.py) : disponibilité → connexion (mot de passe, puis TOTP si exigé) → lecture de la session → fermeture | 1 min | deux régions canadiennes | **SLO-2** (`telesoin_sonde_succes`) |

La sonde de parcours n'utilise que la bibliothèque standard de Python; elle écrit au format
Prometheus (collecteur de fichiers texte ou passerelle) et rend un code de sortie non nul en cas
d'échec. Son compte est un **accès local inventorié** (ADR-0025) sans autre droit que sa propre
session; ses secrets (`TELESOIN_SONDE_*`) viennent de l'environnement. Vérifié : calcul TOTP contre les
vecteurs de la RFC 6238; parcours contre une instance locale (voir le journal du lot TI 13). Non
vérifié : exécution depuis deux régions (🏗️ : Canada East vers Canada Central sur Azure, [15](15_hebergement_de_production_azure.md) § 8).

## 11.3 Règles et alertes

[`telesoin/outils/supervision/regles-prometheus.yml`](../../../../telesoin/outils/supervision/regles-prometheus.yml)
calcule, depuis les seules métriques publiées :

| Règle | SLI (10 § 10.3) |
|---|---|
| `telesoin:sli1_disponibilite_api:ratio30j` | SLO-1 — requêtes `/api/**` < 500 ÷ requêtes |
| `telesoin:sli2_sondes_reussies:ratio30j` | SLO-2 — sondes réussies ÷ sondes |
| `telesoin:sli3_lectures_sous_800ms:ratio30j` | SLO-3 — part des `GET` sous 800 ms (objectif ≥ 95 %) |
| `telesoin:sli4_ecritures_sous_1500ms:ratio30j` | SLO-4 — part des écritures sous 1,5 s (objectif ≥ 95 %) |
| `telesoin:requetes_api:taux5m`, `telesoin:erreurs_serveur_api:taux5m`, `telesoin:latence_api_p95:5m` | Débit, erreurs et p95 **par point d'entrée** (19.2) |
| `telesoin:refus_de_quota:taux5m` | Refus de quota (429) |

Alertes, chacune avec son étiquette `gravite` : consommation rapide du budget d'erreur (P1), instance
injoignable (P2), sonde en échec 5 min (P1, déclenche la déclaration d'incident de 08 § 8.4), p95 des
lectures (SLO-3) et des écritures (SLO-4) hors objectif (P3), refus de quota inhabituels (P3), interfaces
HL7 en erreur, en panne ou indisponibles (P3, P2, P1), connexions à la base en attente (P2), tas de la JVM
presque comblé (P3). **Vérifiées à chaque construction** (ADR-0100) : `promtool check rules` et
**`promtool test rules`** ([`essais-regles.yml`](../../../../telesoin/outils/supervision/essais-regles.yml) :
chaque alerte se déclenche sur des séries de la forme publiée, et se tait quand l'engagement est tenu),
`promtool check config`, `amtool check-config` — `ReglesDeSupervisionPromtoolTest`, dans les images
`prom/prometheus` et `prom/alertmanager`. Aucune règle sur la file des notifications ni sur les
sauvegardes : aucune série n'est publiée pour elles.

### 11.3 bis Bac à sable de supervision et registre des incidents (ADR-0100)

```text
docker compose --profile supervision up -d        # telesoin/docker-compose.yml
  Prometheus :9090  ──collecte sous jeton──▶ api:8080/actuator/prometheus
       │ règles (regles-prometheus.yml)
       ▼
  Alertmanager :9093 ──webhook, jeton propre──▶ api:8080/api/supervision/alertmanager
                                                 │ RecevoirLesAlertes
                                                 ▼
                                       signal_d_alerte (ajout seul, Liquibase 140)
                                                 │ SourceDIncidents
                                                 ▼
                     GET /api/exploitation/incidents ─▶ écran « Incidents d'exploitation »
  Grafana :3000 (tableau « indicateurs de service »)
```

Configurations : [`prometheus.yml`](../../../../telesoin/outils/supervision/prometheus.yml),
[`alertmanager.yml`](../../../../telesoin/outils/supervision/alertmanager.yml) (toutes les alertes au
registre, P1/P2 sans attente, inhibition des alertes dérivées d'une instance injoignable),
[`grafana/`](../../../../telesoin/outils/supervision/grafana). Secrets (`TELESOIN_SUPERVISION_JETON`,
`TELESOIN_ALERTMANAGER_JETON`, `TELESOIN_GRAFANA_MOT_DE_PASSE`) tirés du `.env`, remis en secrets Docker.
Preuve de bout en bout : `SupervisionDeBoutEnBoutSurPostgresTest` (Alertmanager réel → récepteur → PostgreSQL).
Sur Azure (ADR-0133), les mêmes fichiers s'installent dans AKS (Prometheus et Alertmanager), avec écriture distante
vers Azure Monitor pour la conservation; l'astreinte et l'outil de billetterie s'ajoutent comme récepteurs
d'Alertmanager.

## 11.4 Exemple de rapport opérationnel mensuel — sources

Le rapport du Devis 13.8 reprend dix rubriques. Pour chacune : d'où vient le chiffre, et s'il existe
aujourd'hui. La colonne « Valeur » restera vide tant qu'aucune production ne l'aura mesurée.

| Rubrique (13.8) | Indicateur | Source | Valeur |
|---|---|---|---|
| Disponibilité mesurée | SLI-1 sur le mois civil, maintenances annoncées retranchées | règle `sli1`, registre des changements (ADR-0046) | non mesurée |
| Résultats relatifs aux SLA | SLI-1 à SLI-4 contre `sla.csv` / `slo.csv`; budget d'erreur consommé | règles `sli1` à `sli4`; sonde (`sli2`) | non mesurés |
| Incidents significatifs | nombre par gravité, en cours, durée | **registre des incidents** alimenté par Alertmanager (ADR-0100, `GET /api/exploitation/incidents`, écran « Incidents d'exploitation »); registre des événements de sécurité (`EvenementDeSecurite`, Liquibase 046) pour le volet sécurité | non mesuré (bac à sable seulement) |
| Délais de prise en charge et de rétablissement | P1/P2 dans le SLA | **rétablissement** : début → résolution de l'alerte, comparé à la cible P1/P2 de 3 h (ADR-0100); **prise en charge** : aucune source — outil ITSM | rétablissement non mesuré; prise en charge — |
| Changements et travaux planifiés | changements, maintenances | registre des changements (ADR-0046), notes de version (ADR-0038) | existant, à extraire |
| Sauvegardes et essais de restauration | SLO-9, SLO-10 | journaux de l'hébergeur | 🏗️ |
| Capacité et performance | débit et p95 par point d'entrée, saturation du pool de connexions | règles `requetes_api`, `latence_api_p95`; `hikaricp_connections_*`; `jvm_memory_*` | non mesurés |
| Vulnérabilités et correctifs en retard | constats ouverts au-delà du délai | registre des vulnérabilités (ADR-0046) | existant |
| Suivi des interfaces | succès, erreurs, rejets, délais par interface | **aucune source** — tableau de suivi (19.12, lot TI 5) | — |
| Mesures correctives en cours | actions issues des incidents | **aucune source** — outil ITSM | — |

Requêtes du mois (à exécuter sur le Prometheus de l'hébergeur, fenêtre `[30d]` ramenée au mois civil
par `@` et `offset`) :

```promql
# Disponibilité de l'API (SLO-1)
telesoin:sli1_disponibilite_api:ratio30j
# Les dix points d'entrée les plus lents (p95, mois)
topk(10, histogram_quantile(0.95, sum by (le, uri, method) (increase(http_server_requests_seconds_bucket{application="telesoin-api", uri=~"/api/.*"}[30d]))))
# Erreurs serveur par point d'entrée (mois)
sort_desc(sum by (uri, method) (increase(http_server_requests_seconds_count{application="telesoin-api", status=~"5.."}[30d])))
# Refus de quota (mois)
sum(increase(http_server_requests_seconds_count{application="telesoin-api", status="429"}[30d]))
```

Les données qui permettent de vérifier ces résultats restent consultables par l'organisme : les séries
Prometheus (rétention 13 mois, 08 § 8.6) et les registres cités, sur demande.
