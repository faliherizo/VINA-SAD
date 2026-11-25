# ADR-0107 — Sauvegardes immuables, restauration éprouvée et terminaison TLS, en bac à sable

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **13.7** (sauvegarde, restauration, essais documentés), **17.2** (RPO 1 h), **17.3** (RTO
  4 h), **17.4** (sauvegardes automatiques, chiffrées, isolées, restaurations éprouvées), **16.9** (TLS 1.2+, suites
  robustes), **23.10** (certificats, prérequis réseau); en appui de 13.14 (preuves de restauration de l'OAT)
- **Dépendances externes** : E-10 (hébergeur qualifié au Canada), E-13 (terminaison TLS, domaines, certificats)
- **S'appuie sur** : ADR-0049 (API sans état, sessions en base), ADR-0086 (empreinte d'environnement de la base),
  FONC-S06 (empreinte SHA-256 par table du moteur de destruction), ADR-0096 (liaison au certificat client — branche
  `lot-oauth`, pas encore sur `develop`)
- **Migration** : aucune
- **Story** : US-459

## Contexte et problème

La matrice relevait « aucun mécanisme de sauvegarde dans le dépôt » (17.2), une cible PITR décrite mais jamais
exécutée (`08_disponibilite_continuite_slo.md §8.3`), un nginx qui n'écoute qu'en HTTP sans HSTS (16.9), et un
scénario de rançongiciel à RPO 24 h, incompatible avec le RPO de 1 h du Devis. L'hébergeur n'est pas désigné
(Q-13.3) : ni son stockage objet, ni ses certificats, ni ses sites ne sont disponibles. Ce qui ne dépend pas de lui
doit néanmoins exister, s'exécuter et se prouver — sans rien inventer des engagements qu'il prendra.

## Facteurs de décision

- RPO ≤ 1 h **y compris** après compromission : les journaux de transactions doivent partir en continu vers un
  stockage que la base compromise ne peut ni effacer ni réécrire.
- Une preuve exécutable plutôt qu'une description : restaurer automatiquement une base peuplée et en vérifier
  l'intégrité table par table, mesurer RPO et RTO, prouver l'immuabilité.
- Sobriété : aucun binaire téléchargé hors d'un dépôt de paquets signé, aucun démon de plus que nécessaire, le moins
  de code maison possible — et rien dans le code de l'application, qui n'a pas à le savoir.
- Portabilité : changer d'hébergeur ne change que des adresses, des comptes et des certificats.

## Options envisagées

### Outil de sauvegarde

1. **pgBackRest** (retenu) — paquet Alpine signé, à la révision de l'image `postgres:16-alpine`; sauvegardes
   complètes, différentielles, incrémentales; archivage des WAL; restauration à un instant donné; chiffrement
   `aes-256-cbc` du dépôt; dépôt S3; rétention; `check` qui prouve que l'archivage aboutit.
2. **WAL-G** — mêmes capacités essentielles, mais aucun paquet Alpine : un binaire glibc téléchargé de GitHub, à
   épingler et vérifier soi-même, sur une image Debian différente de celle de la pile.
3. **`pg_dump` chiffré, déposé périodiquement** (procédure actuelle du guide OVH §14) — le plus simple, mais le RPO
   vaut la période (1 h exigerait un vidage complet par heure), aucune restauration à un instant donné, et la
   restauration d'une base volumineuse est lente.
4. **Barman** — serveur de sauvegarde distinct (Python, SSH ou streaming) : un service de plus à exploiter.
5. **Instantanés de volume de l'hébergeur** — non disponibles sans hébergeur, sans granularité transactionnelle.

### Stockage immuable

1. **S3 à verrou d'objet en mode COMPLIANCE** (retenu) — chaque version est indestructible jusqu'à son échéance,
   compte racine compris; standard de fait chez les fournisseurs infonuagiques canadiens.
2. **Mode GOVERNANCE** — levable par un compte disposant de `s3:BypassGovernanceRetention` : un attaquant qui obtient
   ce compte efface tout.
3. **Conservation légale (legal hold)** — sans échéance, retirée par une permission : protège un objet nommé, pas un
   flux de sauvegardes.
4. **Seau simplement versionné** — une version se supprime par son identifiant.

Bac à sable : **MinIO**, qui implémente le verrou d'objet de S3. Le dépôt `minio/minio` **n'est plus publié sur
Docker Hub** (« repository does not exist », vérifié le 2026-11-24) et `quay.io/minio/*` exige une authentification;
l'image `cgr.dev/chainguard/minio` (reconstruite depuis les sources, AGPLv3, RELEASE.2026-11-23) est employée,
**épinglée par empreinte**, de même que le client `mc`. Écartés : LocalStack (émulation, application du verrou non
garantie), Ceph RGW (lourd), Garage (pas de verrou d'objet).

### Terminaison TLS

1. **Relais nginx non privilégié** (retenu) — même image que l'interface (`nginx-unprivileged` 1.29), gabarit
   `envsubst`, aucune dépendance nouvelle; remplaçable par l'équilibreur de l'hébergeur avec les mêmes réglages.
2. **TLS dans Spring Boot** — chiffre l'API mais pas l'interface, et place la clé privée dans l'application.
3. **Traefik ou Caddy avec ACME** — certificats automatiques, mais un produit de plus et un domaine public requis,
   absent au bac à sable.
4. **Attendre l'équilibreur de l'hébergeur** — rien d'éprouvé d'ici là.

## Décision

### 1. Sauvegardes : pgBackRest, archivage continu, coffre à verrou COMPLIANCE

- Image de la base `telesoin/outils/sauvegarde/Dockerfile`, cible `base` : `postgres:16-alpine` + `pgbackrest`
  (2.58). Le point d'entrée `demarrer-la-base.sh` enveloppe celui de l'image officielle; sans
  `TELESOIN_SAUVEGARDE_ARCHIVAGE=actif`, rien ne change.
- Archivage : `archive_mode=on`, `archive_command=pgbackrest archive-push`, `archive_timeout=60` s
  (`TELESOIN_SAUVEGARDE_DELAI_ARCHIVAGE`) — borne de la perte de données.
- Sauvegarde complète quotidienne par `sauvegarde-planifiee` (même image, données en lecture seule, connecteur
  partagé) ou à la demande (`sauvegarder.sh`), précédée de `pgbackrest check`.
- **Chiffrement obligatoire** : sans `aes-256-cbc` et sa phrase, la base refuse d'archiver (code 64) — jamais de
  données de santé en clair au coffre.
- Coffre préparé par `preparer-le-coffre.sh` (image `outillage`) : seau créé **avec** verrou, rétention par défaut
  **COMPLIANCE** `TELESOIN_COFFRE_VERROU_JOURS` (35), compte de sauvegarde **distinct** du compte racine, autorisé à
  lire, déposer, lister et poser des marqueurs de suppression, explicitement privé de `DeleteObjectVersion`, de
  contournement, de modification du verrou, du versionnement, du cycle de vie et de la politique.
- Transport vers le coffre en **TLS** (pgBackRest n'accepte pas S3 en clair), vérifié contre l'autorité configurée.
- Rétention pgBackRest (`TELESOIN_SAUVEGARDE_RETENTION_JOURS`) ≤ verrou : une sauvegarde reste verrouillée toute sa
  vie utile. L'expiration par pgBackRest ne pose que des marqueurs : les versions verrouillées demeurent.

### 2. Restauration : dans une base vierge, à la dernière transaction ou à un instant donné

`TELESOIN_RESTAURATION=derniere` (dernière complète + tous les WAL) ou `=<horodatage>` (`--type=time`,
`--target-action=promote`), exécutée par le point d'entrée avant le premier démarrage, sur un répertoire vide.

### 3. Preuves automatisées (`mvn verify`, module `telesoin-bootstrap`)

- `SauvegardesImmuablesEtRestaurationTest` : base de la pile, schéma complet par Liquibase + cohorte `demo`,
  sauvegarde par le script livré, activité, **empreintes des 257 tables à T1** (nombre de lignes + SHA-256 des lignes
  triées, formule du moteur de destruction), corruption logique, écritures continues puis `docker kill`. Restaure à
  T1 (empreintes identiques), restaure au plus loin (RPO mesuré), joue `eprouver-l-immuabilite.sh` contre le coffre,
  vérifie le refus d'archiver en clair.
- `eprouver-l-immuabilite.sh` : avec le compte **racine**, sur un fichier réel de la dernière complète — verrou
  COMPLIANCE à échéance future, contenu chiffré (`Salted__`), suppression de version refusée (même avec
  contournement), levée du verrou et passage en gouvernance refusés, écrasement qui ajoute une version sans altérer
  l'originale (SHA-256) puis remise de l'originale, suppression du seau refusée; chaque refus doit citer le verrou.
- `RelaisTlsTest` : relais livré devant la **configuration réelle** du nginx de l'interface et une API d'essai qui
  renvoie ses en-têtes; `openssl s_client` abaissé au niveau de sécurité 0 pour que le **serveur** refuse.

### 4. TLS

Gabarit `telesoin/outils/tls/relais-tls.conf.template`, profil `tls` : TLS 1.2/1.3, suites ECDHE + AEAD seulement,
courbes X25519/P-256/P-384, tickets désactivés, HSTS 2 ans `includeSubDomains`, HTTP → 301 vers l'hôte public
**configuré**, `server_tokens off`, en-têtes de provenance écrasés, en-têtes de certificat client effacés
(`X-Client-Cert` ne porte que `$ssl_client_escaped_cert`, vide tant que le relais ne demande pas de certificat),
agrafage OCSP quand le certificat désigne un répondeur. Certificats d'essai produits à l'exécution par
`generer-certificats-d-essai.sh` (ECDSA P-256, clé de l'autorité détruite aussitôt), jamais versionnés.

Le nginx de l'interface reprend désormais `X-Forwarded-Proto` et `X-Forwarded-Port` du relais (repli sur les siens
sans relais) : il les réécrivait en `http`/`8080`, et l'API — qui fait confiance aux en-têtes relayés
(`forward-headers-strategy: framework`) — se serait crue servie en clair sur 8080.

### 5. Horodatage

Pas de code : les conteneurs lisent l'horloge du noyau de l'hôte. La synchronisation NTP des hôtes et la supervision
de leur dérive sont exigées de l'hébergeur (E-10, 16.14); la cible d'une restauration à un instant donné s'exprime
dans l'heure de la base (UTC).

## Mesures (bac à sable, 2026-11-24)

Machine d'intégration partagée et chargée (Docker Desktop, x86_64, 12 cœurs); base de la cohorte de démonstration
après toutes les migrations : 257 tables, 29,6 Mo, 5,8 Mo au coffre après compression lz4 et chiffrement.

| Mesure | Obtenue | Cible écrite | Source de la cible |
|---|---:|---:|---|
| Sauvegarde complète (`sauvegarder.sh full`, `check` compris) | 29 s | — | aucune cible écrite : mesurée seulement |
| RTO technique, corruption logique (restauration à T1 + rejeu + empreintes de 257 tables) | 22 s | 2 h | `08 §8.3` |
| RTO technique, perte du serveur (dernière complète + tous les WAL + lecture) | 22 s | 4 h | Devis 17.3 |
| RPO, perte brutale du serveur (`docker kill`, archivage ≤ 60 s) | 29 s | 15 min; 1 h | `08 §8.3`; Devis 17.2 |
| Empreintes à T1 / après restauration | 257 / 257 identiques | identité | — |
| Preuve d'immuabilité (compte racine) | 8 refus ou constats sur 8 | — | Devis 13.7, 17.4 |

Le RTO mesuré est la seule part technique; la détection, la décision et la bascule (`08 §8.4`, 1 h 30 de cibles
cumulées) s'y ajoutent, et sa durée croît avec le volume réel de la base et du rejeu. Le RPO est borné par
construction par `archive_timeout` (60 s) plus la durée d'un dépôt au coffre; l'essai exige ≤ 120 s (un segment
fermé mais pas encore parti au moment de la panne). Durée de l'essai complet : 4 min 27 s (dont 85 s d'écritures
continues volontaires); essai TLS : 28 s.

## Conséquences

- **Positives** : un mécanisme de sauvegarde existe, s'exécute dans la pile (profil `sauvegarde`) et se prouve à
  chaque `mvn verify`; le RPO mesuré est de l'ordre de la minute, et **le scénario de rançongiciel tombe sous 1 h**
  (journaux sous verrou au fil de l'eau) — `08 §8.3` est aligné sur le Devis; l'immuabilité se rejoue à chaque
  exercice par un script, avec le compte le plus puissant; TLS 1.0/1.1 et suites faibles refusés, HSTS et
  redirection prouvés; la condition de déploiement d'ADR-0096 (effacer l'en-tête du certificat) est tenue et éprouvée.
- **Négatives** : l'image de la base est désormais construite (`build`) — quelques secondes, et une couche Alpine à
  suivre en veille de vulnérabilités. Une **donnée détruite survit dans les sauvegardes jusqu'à l'échéance du
  verrou** (22.4) : l'attestation de destruction doit le dire. Un verrou COMPLIANCE mal dimensionné ne se corrige pas.
  L'immuabilité tient à l'API S3 : qui détient le disque du coffre (ici le volume `donnees-coffre`, supprimé par
  `docker compose down -v`) le détruit — d'où l'exigence d'un coffre chez un tiers, dans une 2e région, sous un
  autre compte. Le relais demande un certificat par nom public; l'agrafage OCSP n'a pas été éprouvé (aucun
  répondeur au bac à sable).
- **Externe, jamais inventé (E-10, E-13)** : l'hébergeur et ses **sites canadiens** (région principale et 2e région
  pour le coffre), son stockage objet à verrou et ses comptes, la réplique synchrone (RPO 0 de `08 §8.3`), la durée
  de verrou alignée sur la politique de conservation de l'organisme, la synchronisation NTP des hôtes, les **noms de
  domaine et certificats publics**, l'équilibreur qui reprendra ces réglages TLS, le TLS vers PostgreSQL et vers
  les fournisseurs, et l'essai de relève régionale réel (annuel, `08 §8.4`).
