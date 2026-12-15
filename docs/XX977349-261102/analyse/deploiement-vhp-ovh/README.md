# US-639 — Solution finale VHP sur OVH avec le SAD : étude et plan de déploiement

Étude du 2026-12-12. Le plan s'exécute vague par vague, après l'approbation de chacune.

**État : vagues 0, 1 et 2 exécutées le 2026-12-12, vertes** (journal, mesures et retours arrière dans
[07-execution-vagues-0-1.md](07-execution-vagues-0-1.md) et [08-execution-vague-2.md](08-execution-vague-2.md)).
vina-cms est resté en marche ; 17 conteneurs hors santé sont arrêtés. Portail (`portail-bff`) et console en ligne sur
`*.demo.sante.vinaitsolution.com`, tenant `cisss-demo` créé ; B-06 et B-14 levés. Reste ≈ 2,6 Gio au-dessus de la
réserve pour les vagues 4, 3a, 3b et la vitrine.

| Document | Contenu |
|---|---|
| [01-inventaire.md](01-inventaire.md) | Chaque composant : dépôt, image, exécution, dépendances, secrets (noms), ports, nom public, mémoire |
| [02-etat-ovh-2026-12-12.md](02-etat-ovh-2026-12-12.md) | État mesuré de l'hôte : mémoire, échange, disque, conteneurs, projets, nginx, certificats, DNS |
| [03-budget-capacite.md](03-budget-capacite.md) | Budget mémoire et disque par composant, verdict, report classé |
| [04-plan-de-vagues.md](04-plan-de-vagues.md) | Vagues 0 à 6 : commandes, compose, nginx, DNS, secrets, sondes, retour arrière |
| [05-bloquants.md](05-bloquants.md) | Bloquants ⛔ vérifiés, dépendances Azure, points à vérifier |
| [06-e2e-portail-vers-sad.md](06-e2e-portail-vers-sad.md) | Essai de bout en bout portail → module SAD (plan Playwright) |
| [07-execution-vagues-0-1.md](07-execution-vagues-0-1.md) | Exécution des vagues 0 et 1 : arrêts et commande de remise en marche, images, sondes, mesures |
| [08-execution-vague-2.md](08-execution-vague-2.md) | Exécution de la vague 2 : portées de service, MFA, certificat, BFF, parcours de connexion, mesures |
| [09-execution-vague-3.md](09-execution-vague-3.md) | Exécution de la vague 3 (3a, 3b) : Kafka, absences, notification, audit; écart de la poussée corrigé; mesures |
| [10-execution-vague-4.md](10-execution-vague-4.md) | Exécution de la vague 4 : Télésoin module SAD, accès ouvert et fermé par VHP; suspension du second facteur prolongée |
| [ADR-0241](../05_gouvernance/adr/ADR-0241-topologie-vhp-sur-ovh-avec-le-sad.md) | Décision de topologie, options écartées |
| `telesoin/deploiement/ovh/vhp/` | Fichiers compose par vague, scripts de secrets, de SQL, de royaume et d'édition nginx |

## Verdict de capacité

**La solution complète ne tient pas sur l'hôte actuel.**

| Poste | Valeur |
|---|---|
| Disponible aujourd'hui | 3 112 Mio, mémoire d'échange **pleine** (4 083/4 095) |
| Libéré par l'arrêt des 19 conteneurs hors santé (mesuré) | +2 807 Mio de mémoire, +1 789 Mio d'échange |
| Utilisable pour VHP, une fois la réserve de 1,2 Gio déduite | ≈ 4,7 Gio |
| Besoin de toute la solution (mémoire résidente attendue) | ≈ 8,3 Gio |

**Ce qui tient** (≈ 4,5 Gio) : vagues 0, 1, 2 et 4, plus Kafka, absences, notification et audit (3a et 3b), et la
vitrine. C'est assez pour le parcours de bout en bout **portail → module SAD**.

**Ce qui est différé, du moins utile au plus utile :**

| Rang | Élément | Mio |
|---:|---|---:|
| 1 | Bancs (vague 6) | 980 |
| 2 | integration et patient (3d) | 740 |
| 3 | VinaMedic (vague 5) | 898 |
| 4 | document, avec clamd et Azurite (3c) | 1 160 |

**Disque.** Il faut ≈ 8,9 Go au pire (images, volumes, journaux) sur 20 Go libres. Ça tient, mais l'hôte passe à
88 % ; supprimer nommément les images de la version précédente de VinaSign rend ≈ 1,1 Go.

## Topologie recommandée (ADR-0241)

- **Base** : SQL Server 2022 **Express**, une base `VHP` avec un schéma par module, 2 304 Mio sans échange.
  PostgreSQL est écarté : les changelogs sont en T-SQL et aucune API n'a de pilote `postgresql` à l'exécution.
- **Identité** : le royaume `vhp` dans le **Keycloak de VinaSign**, comme l'ADR-0235. L'émetteur est
  `https://id.vinasign.vinaitsolution.com/realms/vhp`, et la limite du Keycloak passe à 1 Gio.
- **Courtier** : **Kafka** 4.1 en KRaft à nœud unique, en clair sur le réseau interne, à partir de la vague 3. Avant
  cela, il n'y a pas de courtier : les événements attendent dans la boîte d'envoi.
- **JVM** : `-XX:MaxRAMPercentage=50 -XX:+UseSerialGC -Xss512k`, avec métaespace et cache de code bornés.
  L'entrypoint des images est remplacé, puisque leur `MaxRAMPercentage=75` l'emporterait.
- **Conteneurs** : `mem_limit` égal à `memswap_limit`, lecture seule, `cap_drop: ALL`.
- **Réseaux** : `vhp_donnees`, interne, et `vhp_partage`, qui accueille `vina_nginx` et Télésoin. Aucun port n'est
  publié sur l'hôte.
- **Relais TLS interne** de plateforme-api : `plateforme-client` exige HTTPS. `vina_nginx` le fournit sous l'alias
  `plateforme-api.demo.sante.vinaitsolution.com`, limité à `/api/v1/service/` et aux réseaux Docker.
- **Domaine de démonstration** : `demo.sante.vinaitsolution.com`. `sante.vinaitsolution.com` reste à la production
  Azure et à la vitrine.
- **Télésoin en module SAD, phase A** :
  - la tuile `/sad/` redirige vers `telesoin.vinaitsolution.com` ;
  - un fournisseur d'identité d'établissement pointe sur le royaume `vhp`, pour le SSO ;
  - un **adaptateur Télésoin** parle le contrat HTTP de la plateforme (manifeste SAD, activations).
  - `plateforme-client`, compilé en Java 25, ne se charge pas dans `telesoin-api`, qui tourne en Java 21.

## Vagues et durées attendues

| Vague | Contenu | Durée |
|---|---|---|
| 0 | Amonts nginx passés par variable, `restart=no` sur les « always », arrêt des 19 conteneurs, mesure | 30 à 45 min |
| 1 | SQL Server, schémas et comptes, migration, plateforme-api, royaume `vhp` | 2 à 3 h |
| 2 | DNS et certificat `demo.sante`, nginx, Redis, portail-bff, console-bff | 1 h 30 à 2 h, plus l'attente du DNS |
| 3 | 3a Kafka, absences, notification ; 3b audit ; 3c document ; 3d integration et patient | 3 à 4 h, à partager selon la mémoire |
| 4 | Télésoin en module SAD (surcharge, fournisseur VHP, activation) | 1 h de configuration, après une story Télésoin de 2 à 3 jours (G-1 à G-5) |
| 5 | GePS, PCI et Transport inchangés (redirections) ; VinaMedic | 0 h ; ½ à 1 jour une fois B-07 levé |
| 6 | Vitrine sur `sante.`, Transport sur `transport.`, bancs | 2 à 3 h |
| e2e | Portail → SAD (06) | ½ jour |

## Bloquants ⛔ (détail et preuves dans 05)

| # | Bloquant |
|---|---|
| B-01 | Mémoire insuffisante pour tout déployer |
| B-02 | DNS : `*.demo.sante` en place (levé) ; reste `vinamedic` |
| B-03 | Portail = `portail-bff`, déployé ; SPA du hub VHP-082 non construite (`vhp-front`), contrat BFF ↔ `@vhp/acces` à aligner |
| B-04 et B-05 | Télésoin ne peut pas utiliser `plateforme-client` et ne connaît pas VHP : il faut une story |
| B-06 | Parcours MFA et `amr` du royaume `vhp` — **levé** le 2026-12-12 (vague 2) |
| B-07 | VinaMedic sans palier OVH |
| B-08 | PCI, GePS et VinaMedic ne publient pas de manifeste |
| B-09 | Pas de droit de publication dans un registre (contourné par `docker save`/`load`) |
| B-10 | `sante.` est servi par Transport santé, et non par la vitrine |
| B-11 | Les conteneurs « always » reviennent au redémarrage |
| B-12 | Arrêter `vina_cms_backend` coupe l'API du site de l'entreprise |
| B-13 | Amonts nginx écrits en dur — **levé** le 2026-12-12 (vague 0) |
| B-14 | Portées de service `vhp.plateforme.*` — **levé** le 2026-12-12 (vague 2), par rôle de portée |
| B-15 | Royaume `vhp` sans connexion d'utilisateur possible (portées intégrées, kid, redirections) — **levé** le 2026-12-12 (vague 2) |

## Décisions attendues du responsable technique

| # | Décision | Recommandation |
|---|---|---|
| D-01 | Capacité : plus de mémoire pour le VPS (≥ 16 Gio, 24 Gio pour être à l'aise), un second VPS, ou un report classé | Plus de mémoire si la « solution finale » doit être complète ; sinon, report classé (03 § 3) |
| D-02 | `docker update --restart=no` sur les 4 conteneurs « always », et arrêts facultatifs `vina_analytics` (+238 Mio), `vina_rabbitmq` (+47 Mio) | Oui pour `restart=no` ; analytics à confirmer |
| D-03 | Domaine des tenants OVH `demo.sante.vinaitsolution.com`, tenants `cisss-demo` et `vina-operateurs`, console `console.demo.sante` ; DNS générique ou noms explicites | Générique `*.demo.sante` |
| D-04 | Royaume `vhp` dans `vinasign-keycloak` (émetteur `id.vinasign…/realms/vhp`), limite à 1 Gio, à reporter dans le compose de VinaSign | Oui |
| D-05 | SQL Server 2022 **Express** (plutôt que Developer) | Express |
| D-06 | `sante.vinaitsolution.com` à la vitrine, Transport santé sur `transport.vinaitsolution.com` (reconfiguration de Transport) | Oui, en vague 6 |
| D-07 | Transfert des images par `docker save \| ssh docker load`, ou bien accorder `write:packages` | `save`/`load` |
| D-08 | Révisions des dépôts `vhp-*` à déployer (instantanés 0.1.0-SNAPSHOT), et `verify` vert pour chacun | À fixer |
| D-09 | Ouvrir une story « portail minimal » (vhp-front et plateforme-bff) | Oui |
| D-10 | Ouvrir la story Télésoin « module SAD » (G-1 à G-5, phase A) | Oui |
| D-11 | VinaMedic : Keycloak 26.8.2 dédié (+450 Mio) ou report | Report tant que D-01 n'est pas tranché |
| D-12 | Supprimer nommément `vinasign/*:bfb6b81f0bc2` (≈ 1,1 Go) | Oui, après accord de VinaSign |
| D-13 | Confirmer l'arrêt de `vina_cms_backend`, qui coupe l'API et l'administration de `vinaitsolution.com` | À confirmer |
