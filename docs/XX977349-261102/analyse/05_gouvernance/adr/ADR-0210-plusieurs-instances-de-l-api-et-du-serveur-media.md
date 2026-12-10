# ADR-0210 — Plusieurs instances de l'API et du serveur média : frein du flux partagé, grappe LiveKit sur Redis, essai à deux instances

- **Statut** : Accepté (2026-12-10); **réalisé** (Liquibase 249), sur branche.
- **Date** : 2026-12-10
- **Exigences** : Devis **17.5** (haute disponibilité : plusieurs instances derrière un répartiteur, sans état propre
  à une instance)
- **S'appuie sur** : ADR-0049 (sessions, verrous et quotas partagés en base), ADR-0131 (courtier temps réel externe),
  ADR-0191 (présence partagée), ADR-0136 (chart Helm pour AKS)
- **Migration** : 249 `echec_du_flux_analytique`

## Contexte et problème

ADR-0049, ADR-0131 et ADR-0191 ont rendu l'API servable par plusieurs instances. Rien ne prouvait pourtant
qu'**aucun** autre état ne restait en mémoire, et rien ne l'empêchait d'y revenir. Deux restes étaient connus :

- le **serveur média** (LiveKit) tournait en une seule instance : une salle n'existait que sur le nœud qui l'avait
  créée;
- l'essai de charge ne visait qu'une instance : le partage des sessions, des compteurs et de la présence n'était
  éprouvé que par des essais d'intégration.

L'inventaire mené pour cette décision (toutes les classes de production portant un état mutable partagé entre
requêtes) a trouvé un troisième reste : le **frein du flux analytique** (`TentativesDuFlux`, 5 échecs en 15 minutes
par compte) comptait ses échecs en mémoire. Derrière deux instances, un attaquant disposait de 5 essais par instance.

## Facteurs de décision

- Toute règle observable (frein, quota, session, présence) vaut pour la plateforme, non pour une instance.
- Pas de composant nouveau quand PostgreSQL suffit; Redis seulement là où le logiciel tiers l'exige.
- Pod Security « restricted » du chart (ADR-0136) : ni `hostNetwork`, ni privilège.
- Une instance seule (poste, démonstration OVH) ne gagne rien en complexité : le mode grappe est une valeur, pas une
  condition dans le code.
- Le retour d'un état en mémoire doit faire échouer la construction, non attendre une revue.

## Options considérées

### Frein du flux analytique

1. **Table PostgreSQL** derrière un port `EchecsDuFlux` (retenue) — même mécanisme que le frein de connexion et les
   quotas d'ADR-0049, horloge injectée, clé condensée.
2. **Redis** — fenêtre glissante naturelle (ensembles triés), mais un service de plus pour l'API, qui n'en a aucun
   aujourd'hui.
3. **Garder le frein par instance** et diviser le seuil par le nombre d'instances — le nombre d'instances varie
   (mise à l'échelle, bascule); la règle deviendrait fausse à chaque changement.

### Serveur média en plusieurs instances

1. **Grappe LiveKit reliée par Redis** (retenue) — mode multi-nœud documenté par LiveKit : chaque nœud s'annonce dans
   Redis, une salle est routée vers le nœud qui l'héberge, l'API de salle répond depuis n'importe quel nœud.
2. **`hostNetwork`** pour exposer les ports RTC de chaque nœud — interdit par Pod Security « restricted ».
3. **Rester à une instance** avec redémarrage rapide — une panne coupe tous les appels en cours; contraire à 17.5.

### Redis du serveur média

1. **Service géré (Azure Cache for Redis) en production, Redis dans le chart en local** (retenue) — le chart refuse
   le Redis interne quand `environnement=production` (`validations.yaml`).
2. **Redis dans le chart partout** — un état de plus à sauvegarder, chiffrer et rendre disponible soi-même.

### Exposition des nœuds média

1. **Un Deployment et un Service LoadBalancer par instance, chacun avec son adresse publique** (retenue) — un
   participant joint le nœud qui héberge sa salle; ICE annonce `--node-ip` propre à chaque nœud.
2. **Un seul LoadBalancer devant tous les nœuds** — le flux RTC d'une salle arriverait sur un nœud qui ne l'héberge
   pas.

## Décision

**API.** Port `EchecsDuFlux` (application) : `noter`, `depuis`, `effacer`. `TentativesDuFlux` en dépend, avec une
`FonctionDEmpreinte` (la clé est l'empreinte de `flux-analytique:<compte>`, jamais l'identifiant en clair) et une
`Clock`. Deux adaptateurs, passant le même contrat (`ContratDesEchecsDuFlux`) : `EchecsDuFluxJdbc` (table
`echec_du_flux_analytique`, Liquibase 249) et `EchecsDuFluxEnMemoire`. Le choix suit `telesoin.debit.compteur`
(`partage` par défaut, `instance` au poste) dans `ConfigurationHauteDisponibilite`, comme les quotas. La table entre
dans le périmètre de l'export et de la destruction.

**Inventaire exécutable.** `EtatEnMemoireDesInstancesArchitectureTest` énumère nominativement chaque classe de
production admise à porter une collection concurrente ou un champ `volatile`, avec son motif, et exige que toute
tâche `@Scheduled` porte `@SchedulerLock` sauf celles déclarées propres à l'instance. Ajouter un état en mémoire sans
l'inscrire fait échouer la construction.

| État | Partage |
|---|---|
| Sessions HTTP | Spring Session JDBC (ADR-0049) |
| Quotas de débit, frein de connexion | Tables PostgreSQL (ADR-0049) |
| Frein du flux analytique | Table `echec_du_flux_analytique` (cette décision) |
| Tâches planifiées | ShedLock; seule `OrdonnanceurDeLaPresence.renouveler` tourne sur chaque instance, par construction |
| Présence temps réel | Table `presence_temps_reel` dès qu'un courtier externe est réglé (ADR-0191) |
| Diffusions temps réel | Relais Artemis (ADR-0131) |
| Salles média | Redis de la grappe LiveKit (cette décision) |
| Admis par instance | Caches en lecture (métadonnées OIDC, traductions, jours fériés, clés de jetons externes), routage de la source de données cloisonnée, connexions STOMP locales, écouteur MLLP, adaptateurs en mémoire choisis par réglage |

**Serveur média.** Le chart passe en mode grappe dès que `media.grappe.instances` compte au moins deux entrées
(adresse publique et, au besoin, zone de chacune) : un Deployment `media-N` et un Service `media-public-N` par
instance, un Service `media` interne commun pour l'API, un PodDisruptionBudget, `LIVEKIT_REDIS_*` lus du coffre
(`telesoin-media-redis-motdepasse`). `media.grappe.redis.interne: true` (valeurs locales seulement) rend un Redis
restreint (uid 999, politique réseau) dans le chart; sinon `adresse`, `port` (6380), `tls` et `reseau` désignent le
service géré. Sans grappe, le rendu est identique à celui d'avant.

**Essais.** `ServeurMediaEnGrappeSurRedisTest` (Testcontainers) : deux nœuds LiveKit sur un Redis protégé, avec la
configuration livrée (`media/livekit.yaml`); une salle créée sur A est vue et fermée depuis B, et invisible d'un nœud
témoin sans Redis; un jeton émis par `EmetteurJetonLiveKit` est validé par les deux nœuds.
`jmeter/telesoin-deux-instances.jmx` charge deux API réelles sur une même base et un même courtier
(`performance/outils/deux-instances.sh`) : session ouverte sur A lue sur B, compteur strictement décroissant à
travers les deux, session fermée sur B refusée sur A, présence STOMP ouverte sur B vue depuis A. Un témoin négatif
(B en compteur `instance`) fait échouer l'essai. `docker-compose.deux-instances.yml` sert la même topologie avec deux
nœuds média sur Redis.

## Conséquences

- Le frein du flux vaut pour la plateforme; coût : une écriture par échec, une lecture par tentative refusée.
- L'inventaire de l'état en mémoire est une porte de construction, non un document.
- Le chart reste valide (`helm lint`, kubeconform) en instance seule comme en grappe; la production exige un Redis
  géré et une adresse publique par nœud média.
- Un appel reste sur le nœud qui héberge sa salle : la perte de ce nœud coupe l'appel, les autres salles continuent,
  et l'appel se rouvre sur un nœud survivant. LiveKit ne migre pas une salle en cours.
- Le plan à deux instances n'écrit rien : SLO-4 n'y est pas échantillonné.
- Le certificat du relais TLS local (`media-tls`) ne couvre pas `media-b` : dans la surcharge compose, le second nœud est
  joint en clair au poste.

## Ce qui reste hors de cette décision (⛔ E-10)

Abonnement Azure : Azure Cache for Redis, adresses publiques par nœud média, essais de bascule de nœud et de zone sur
AKS, trafic ICE des participants sur l'hébergement réel, essai de charge à deux instances en pré-production.
