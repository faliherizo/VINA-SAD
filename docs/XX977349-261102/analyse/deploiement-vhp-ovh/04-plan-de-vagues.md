# 04 — Plan de déploiement par vagues (US-639)

**Rien n'est exécuté avant l'approbation de chaque vague.** Une vague ne commence que si la précédente est
« verte » : sondes saines, mémoire remesurée, sites existants intacts.

Les commandes **locales** (poste de travail) et **hôte** (`ssh deploy@51.222.86.37`) sont distinguées.

## Fichiers versionnés

Ils sont dans ce dépôt, sous `telesoin/deploiement/ovh/vhp/`, et se déposent sur l'hôte dans
`~/vhp/versions/<révision>/`, avec un lien `~/vhp/courante`.

| Fichier | Rôle |
|---|---|
| `docker-compose.vague-1.yml` | SQL Server, sql-init, plateforme-migration, plateforme-api ; réseaux `vhp_donnees` (interne) et `vhp_partage` |
| `docker-compose.vague-2.yml` | Redis, portail-bff, console-bff |
| `docker-compose.vague-3.yml` | Kafka, Azurite, Mailpit, clamd, 6 services et leurs 6 migrations ; surcharge des événements de plateforme-api |
| `docker-compose.vague-4-telesoin.yml` | Surcharge du projet `telesoin` (réseau `vhp_partage`, variables `TELESOIN_VHP_*` lues par l'adaptateur de l'ADR-0271) |
| `docker-compose.vague-5-vinamedic.yml` | VinaMedic — **ébauche**, bloquant B-07 |
| `docker-compose.vague-6-bancs.yml` | index patient, poussée, banc HL7, banc d'objets (à la demande), vitrine |
| `preparer-le-palier-vhp.sh` | Tire tous les secrets sur l'hôte (0600, rien affiché) |
| `sql/init-ovh.sh` | Applique les scripts générés par `vhp-deploiement`, puis un mot de passe par connexion ; désactive les autres |
| `sql/bancs-initdb.sh` | Deux bases et deux comptes pour les bancs |
| `keycloak/vhp-realm-ovh.json` | Royaume `vhp` sans secret (dérivé du royaume de développement) |
| `keycloak/configurer-royaume-vhp.sh` | Sauvegarde, création ou mise à jour du royaume, pose des secrets et des clés publiques |
| `nginx/editer-prod-conf-en-place.sh` | Édition **en place** de `prod.conf` (même inode), `nginx -t`, rechargement, retour automatique en cas d'échec |
| `nginx/vhp-vague-{2,5,6}.conf` | Blocs `server` à ajouter |

**Convention de commande.** Sur l'hôte, `C` désigne :

```bash
C="docker compose --env-file $HOME/vhp/.env --project-directory $HOME/vhp/courante -f $HOME/vhp/courante/docker-compose.vague-1.yml"
# puis « -f …vague-2.yml », « -f …vague-3.yml » s'ajoutent à C au fil des vagues.
```

**`~/vhp/.env`** (0600, écrit à la main sur l'hôte, sans secret) :

- `VHP_SECRETS=$HOME/vhp/secrets`, `VHP_UID=1001`, `VHP_GID=1001` ;
- `VHP_EMETTEUR=https://id.vinasign.vinaitsolution.com/realms/vhp` ;
- `VHP_DOMAINE_TENANTS=demo.sante.vinaitsolution.com` ;
- `VHP_IMAGE_SQL`, `VHP_IMAGE_REDIS`, `VHP_IMAGE_KAFKA`, `VHP_IMAGE_AZURITE` et `VHP_IMAGE_MAILPIT`, épinglées par
  empreinte `@sha256:` après le premier `pull` ;
- `VHP_PLATEFORME_VERSION`, `VHP_ABSENCES_VERSION`, `VHP_AUDIT_VERSION`, `VHP_DOCUMENT_VERSION`,
  `VHP_NOTIFICATION_VERSION`, `VHP_INTEGRATION_VERSION`, `VHP_PATIENT_VERSION` : la révision git de chaque dépôt.

**Mesure de fin de vague, toujours la même :**

```bash
mkdir -p ~/vhp/mesures
{ date -u; free -m; df -h /; docker stats --no-stream --format '{{.Name}}\t{{.MemUsage}}\t{{.CPUPerc}}'; } > ~/vhp/mesures/vague-N.txt
```

Le critère de passage : `available` ≥ 1 200 Mio, et aucun conteneur redémarré
(`docker ps --format '{{.Names}} {{.Status}}'`).

---

## Vague 0 — Arrêter les applications hors santé et mesurer (30 à 45 min)

**Préalable** : décisions D-02 et D-13 (voir le README).

> **Exécutée le 2026-12-12** avec vina-cms gardé (D-13 : non) : `variabiliser` ne touche plus `cms-backend`
> (6 amonts), `restart=no` ne vise que `vina_roundcube` et `vina_roundcube_postgres`, et `vina_cms_backend` comme
> `vina_cms_postgres` restent en marche. Liste exacte et commande de remise en marche : 07 § 1.

```bash
# hôte
mkdir -p ~/vhp/mesures ~/vhp/versions
{ date -u; free -m; docker stats --no-stream; } > ~/vhp/mesures/vague-0-avant.txt

# 1. AVANT tout arrêt : les amonts écrits en dur vers les conteneurs arrêtés passent par variable.
#    Sinon le prochain « nginx -s reload » échoue, et toutes les vagues suivantes avec lui.
bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh variabiliser      # attendu : « 9 amonts passés par variable »

# 2. (D-02) Que « always » ne les ramène pas au prochain redémarrage du démon :
docker update --restart=no vina_cms_backend vina_cms_postgres vina_roundcube vina_roundcube_postgres

# 3. Arrêt : applications d'abord, bases ensuite. docker stop seulement, jamais rm ni prune ; vina_nginx jamais.
docker stop assnat-web assnat-cms assnat-recherche assnat-base
docker stop contrat-frontend contrat-backend contrat-db
docker stop freelance-frontend freelance-backend freelance-clamav freelance-pg
docker stop vinafleet-web vinafleet-api vinafleet-tuiles vinafleet-prod-postgres
docker stop vina_roundcube vina_roundcube_postgres vina_cms_backend vina_cms_postgres

# 4. Mesure après 10 minutes de repos.
{ date -u; free -m; docker stats --no-stream; } > ~/vhp/mesures/vague-0-apres.txt
```

> La première fois, `~/vhp/courante` n'existe pas encore. On dépose d'abord le dossier (étape 1 de la vague 1), ou
> l'on copie seul `nginx/editer-prod-conf-en-place.sh` dans `~/vhp/outils/`.

**Contrôles de santé.**

- `free -m` : `available` ≈ 5,9 Gio, soit +2,8 Gio.
- Chacun de ces sites répond 200 : `curl -so /dev/null -w '%{http_code}\n' https://<nom>/` pour `telesoin`, `geps`,
  `pci`, `vinasign`, `id.vinasign`, `sante` et `vinaitsolution.com`.
- `https://api.vinaitsolution.com/` et `https://webmail.vinaitsolution.com/` répondent 502 : c'est attendu.
- `docker exec vina_nginx nginx -t` réussit.

**Retour arrière.**

```bash
docker start vina_cms_postgres vina_roundcube_postgres assnat-base contrat-db freelance-pg vinafleet-prod-postgres
docker start vina_cms_backend vina_roundcube assnat-recherche assnat-cms assnat-web contrat-backend contrat-frontend \
  freelance-clamav freelance-backend freelance-frontend vinafleet-tuiles vinafleet-api vinafleet-web
docker update --restart=always vina_cms_backend vina_cms_postgres vina_roundcube vina_roundcube_postgres
```

Les amonts variabilisés peuvent rester : c'est la forme des autres blocs. Pour revenir quand même au fichier
d'origine : `cat ~/vina-cms/nginx/prod.conf.avant-us-639-<horodatage> > ~/vina-cms/nginx/prod.conf`, puis
`docker exec vina_nginx nginx -t`, puis `nginx -s reload`.

---

## Vague 1 — Base, royaume, migration et plateforme-api (2 à 3 h)

**Préalables** : décisions D-01, D-03, D-04, D-05, D-07 et D-08. Aucun DNS n'est nécessaire : cette vague n'expose
rien.

### 1. Construire et expédier les images (poste local)

Les jars doivent venir d'un `verify` vert à la révision approuvée (D-08), étape par étape.

```bash
cd ~/project/vhp-plateforme && ./mvnw -B verify
V=$(git rev-parse --short=12 HEAD)
docker build --platform linux/amd64 -t vhp/plateforme-api:$V       -f plateforme-api/Dockerfile          plateforme-api
docker build --platform linux/amd64 -t vhp/plateforme-migration:$V -f plateforme-migration/Dockerfile    plateforme-migration
docker build --platform linux/amd64 -t vhp/portail-bff:$V          -f plateforme-bff/portail-bff.Dockerfile plateforme-bff
docker build --platform linux/amd64 -t vhp/console-bff:$V          -f plateforme-bff/console-bff.Dockerfile plateforme-bff

# Sans registre : flux compressé, rien n'est écrit sur le disque de l'hôte (D-07).
docker save vhp/plateforme-api:$V vhp/plateforme-migration:$V vhp/portail-bff:$V vhp/console-bff:$V \
  | gzip | ssh deploy@51.222.86.37 'gunzip | docker load'
```

### 2. Déposer les fichiers

```bash
# poste local
R=$(git -C ~/project/soins-virtuel rev-parse --short=12 HEAD)
rsync -a telesoin/deploiement/ovh/vhp/ deploy@51.222.86.37:vhp/versions/$R/
rsync -a ~/project/vhp-deploiement/sql/genere/local/ deploy@51.222.86.37:vhp/versions/$R/sql/genere/

# hôte
ln -sfn ~/vhp/versions/$R ~/vhp/courante
```

### 3. Secrets et images de tiers (hôte)

```bash
bash ~/vhp/courante/preparer-le-palier-vhp.sh            # une seule fois ; refuse si ~/vhp/secrets existe
docker pull mcr.microsoft.com/mssql/server:2022-latest   # puis épingler l'empreinte dans ~/vhp/.env
```

### 4. Démarrer, dans l'ordre (hôte)

```bash
$C up -d sql && $C ps sql                     # healthy en 1 à 2 min
$C up sql-init                                # au premier plan : « connexion … : mot de passe propre, active » ×2,
                                              # « désactivée » pour les autres
$C up plateforme-migration                    # au premier plan : « Liquibase command 'update' was executed successfully »
$C up -d plateforme-api
```

### 5. Identité (hôte)

La limite de 1 Gio est portée par la surcharge `telesoin/deploiement/ovh/keycloak/docker-compose.theme-telesoin.yml`,
appliquée par une recréation de Keycloak seul : un `docker update` ne suffit pas, le tas de la JVM étant calculé au
démarrage (`MaxRAMPercentage=65`). Sauvegarde de la base Keycloak d'abord.

```bash
d=~/sauvegardes/keycloak-vinasign/$(date -u +%Y%m%dT%H%M%SZ)-avant-us-639-limite; mkdir -p "$d"
docker exec vinasign-db sh -c 'pg_dump -U "$POSTGRES_USER" -d keycloak -Fc' > "$d/keycloak.dump"
cp ~/vhp/courante/keycloak/docker-compose.theme-telesoin.yml ~/projets/VinaSign/deploy/ovh/
# puis la commande de « monter-le-theme » (telesoin/deploiement/ovh/keycloak/importer-sur-l-hote.sh) : up -d --no-deps keycloak
bash ~/vhp/courante/keycloak/configurer-royaume-vhp.sh ~/vhp/courante
```

### Contrôles de santé

- `$C ps` : `vhp-sql` et `vhp-plateforme-api` sont `healthy` ; `sql-init` et `plateforme-migration` ont pour état
  `exited (0)`.
- Schémas présents :

  ```bash
  docker exec vhp-sql sh -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -S localhost -U sa -C -h -1 -Q "SELECT name FROM VHP.sys.schemas WHERE schema_id BETWEEN 5 AND 16000"'
  ```

- Émetteur du royaume :

  ```bash
  curl -s https://id.vinasign.vinaitsolution.com/realms/vhp/.well-known/openid-configuration \
    | python3 -c 'import json,sys; print(json.load(sys.stdin)["issuer"])'
  ```

  Attendu : `https://id.vinasign.vinaitsolution.com/realms/vhp`.
- Les royaumes `vinasign`, `telesoin-sq-cn` et `telesoin-sq-at` répondent toujours, et la connexion VinaSign
  fonctionne.
- Mesure de la vague 1 : SQL Server ≤ 2 304 Mio, plateforme-api ≤ 640 Mio, `available` ≥ 3,5 Gio.

### Retour arrière

```bash
$C stop plateforme-api sql                     # les données restent dans le volume vhp_donnees-sql
docker update --memory 768m --memory-swap 768m vinasign-keycloak
```

Pour le royaume : `docker exec vinasign-keycloak /opt/keycloak/bin/kcadm.sh delete realms/vhp --config
/tmp/kcadm-vhp.config`. Pour revenir à l'état d'avant, `pg_restore` de `~/sauvegardes/keycloak-vinasign/<…>-avant-vhp/
keycloak.dump`.

---

## Vague 2 — BFF du portail et de la console (1 h 30 à 2 h)

> **Exécutée le 2026-12-12, verte** : journal, essais et mesures dans 08. Écarts par rapport à ce qui suit :
> `configurer-royaume-vhp.sh` est rejoué d'abord (portées B-14, MFA B-06, portées intégrées, clé en JWKS, URI de
> redirection par hôte) ; `VHP_BFF_VERSION` et `VHP_IMAGE_REDIS` s'ajoutent à `~/vhp/.env` ; les BFF et plateforme-api
> portent `SERVER_FORWARD_HEADERS_STRATEGY=native` ; démarrer avec `--no-deps` (sinon `sql-init` et la migration se
> relancent) ; le tenant `cisss-demo` se crée par la console, puis `administrer rattacher` pose `vhp_locataire`.

**Préalables.**

- DNS créés par l'utilisateur (D-03) : `*.demo.sante.vinaitsolution.com A 51.222.86.37`. À défaut, quatre
  enregistrements explicites : `cisss-demo.demo.sante`, `vina-operateurs.demo.sante`, `console.demo.sante` et
  `plateforme-api.demo.sante`.
- B-03 accepté : le portail n'a pas encore de SPA.

```bash
# hôte
# 1. vina_nginx rejoint vhp_partage, avec le nom du relais TLS interne de plateforme-api.
docker network connect --alias plateforme-api.demo.sante.vinaitsolution.com vhp_partage vina_nginx

# 2. Défi ACME, puis certificat dans une lignée propre (jamais --expand sur la lignée partagée).
N="cisss-demo.demo.sante.vinaitsolution.com vina-operateurs.demo.sante.vinaitsolution.com console.demo.sante.vinaitsolution.com plateforme-api.demo.sante.vinaitsolution.com"
bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh noms-acme $N
docker exec vina_certbot certbot certonly --webroot -w /var/www/certbot --non-interactive \
  --cert-name demo.sante.vinaitsolution.com $(printf -- '-d %s ' $N)

# 3. Blocs 443 : portail (tuiles /sad/, /pci/ et /geps/ redirigées), console, relais interne.
bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh ajouter ~/vhp/courante/nginx/vhp-vague-2.conf

# 4. Services (--no-deps : sql-init et la migration ne doivent pas se relancer).
C="$C -f $HOME/vhp/courante/docker-compose.vague-2.yml"
$C up -d --no-deps redis portail-bff console-bff
```

### Contrôles de santé

- `$C ps` : les trois services sont `healthy`.
- Départ de connexion : `curl -sI https://cisss-demo.demo.sante.vinaitsolution.com/bff/connexion/demarrer/vhp` rend
  un 302 vers `https://id.vinasign.vinaitsolution.com/realms/vhp/protocol/openid-connect/auth`, avec `client_id=
  portail-bff`.
- `curl -s -o /dev/null -w '%{http_code}' https://console.demo.sante.vinaitsolution.com/bff/utilisateur` rend 401.
- Relais interne joint depuis le réseau Docker (401 sans jeton) :

  ```bash
  docker run --rm --network vhp_partage curlimages/curl -s -o /dev/null -w '%{http_code}' \
    https://plateforme-api.demo.sante.vinaitsolution.com/api/v1/service/locataires/actifs
  ```

- Le même nom, **depuis l'Internet**, rend 403 en IPv4 comme en IPv6 (`curl -4` et `curl -6` depuis le poste). Si
  l'IPv6 rend autre chose, retirer `plateforme-api.demo.sante` du DNS public (ADR-0241 § 5).
- Le BFF du portail obtient un jeton client credentials : son journal ne contient aucune `PlateformeIndisponible`.
- Le parcours de connexion manuel (`superadmin`) aboutit à l'inscription TOTP, puis à `/bff/utilisateur` (200).

### Retour arrière

```bash
$C stop portail-bff console-bff redis
cat ~/vina-cms/nginx/prod.conf.avant-us-639-<horodatage de l'étape 3> > ~/vina-cms/nginx/prod.conf \
  && docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload
docker network disconnect vhp_partage vina_nginx
```

Le certificat peut rester : sa lignée est propre et ne gêne aucun autre site.

---

## Vague 3 — Services partagés (3 à 4 h, en quatre sous-vagues)

Images, sur le poste local, pour chaque dépôt `vhp-<svc>` : `./mvnw -B verify`, puis
`docker build --platform linux/amd64 -t vhp/<svc>-api:$V -f <svc>-api/Dockerfile <svc>-api`, puis
`docker build --platform linux/amd64 -t vhp/<svc>-migration:$V -f <svc>-migration/Dockerfile <svc>-migration`, et
`docker save … | gzip | ssh … 'gunzip | docker load'`. Pour le document, aussi
`docker build --platform linux/amd64 -t vhp/document-antivirus:$V document-antivirus`.

```bash
# hôte
docker pull apache/kafka:4.1.1 && docker pull redis:7.4-alpine         # puis épinglage dans ~/vhp/.env
C="$C -f $HOME/vhp/courante/docker-compose.vague-3.yml"

# 3a — courtier, absences, notification ; plateforme-api est recréée avec VHP_EVENEMENTS_SOURCE
$C up -d kafka courriel absences-api notification-api plateforme-api
# 3b — audit
$C up -d audit-api
# 3c — documents (si la mémoire le permet : 1,1 Gio avec clamd)
$C up -d stockage antivirus document-api
# 3d — integration et patient (différés par défaut, 03 § 3)
$C up -d integration-api patient-api
```

`portail-bff` relaie déjà `/bff/api/v1/{notifications,absences,audit}` (vague 2) : ses routes cessent de rendre 502.

### Contrôles de santé

- `$C ps` : chaque `*-migration` a l'état `exited (0)`, et chaque `*-api` est `healthy`.
- Kafka : `docker exec vhp-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list` montre au
  moins `vhp-plateforme` après une écriture de plateforme-api.
- La boîte d'envoi se vide : `SELECT COUNT(*) FROM VHP.V_BOITE_ENVOI` (schéma VHP) décroît, avec la même commande
  `sqlcmd` qu'en vague 1.
- Mailpit reçoit les courriels de notification :
  `docker exec vhp-courriel wget -qO- localhost:8025/api/v1/messages | head -c 200`.
- Mesure de chaque sous-vague. On ne passe à la suivante que si `available` ≥ 1 200 Mio.

### Retour arrière, par sous-vague

- `$C stop <services de la sous-vague>`.
- Pour 3a, revenir à plateforme-api sans événements : `$C`, réduit à `-f vague-1 -f vague-2`, puis
  `up -d plateforme-api`.

---

## Vague 4 — Télésoin branché comme module SAD (1 h de configuration ; le code est une story à part)

**Préalables.**

- Story Télésoin livrée et déployée par la chaîne habituelle (`deploiement/pipeline/ovh.mjs`) : écarts G-1 à G-5 de
  l'ADR-0241.
- Vagues 1 et 2 vertes. Le royaume porte déjà `vhp-sad-web` et `vhp-sad-api`, et les secrets
  `TELESOIN_OIDC_DEMO_VHP` et `TELESOIN_VHP_CLIENT_SECRET` sont dans `~/telesoin/.env` (vague 1, étape 5).

```bash
# hôte : ovh.mjs empile ~/telesoin/surcharge.yml à chaque livraison; TELESOIN_VHP_RATTACHEMENTS, VHP_DOMAINE_TENANTS
# et VHP_EMETTEUR sont dans ~/telesoin/.env (identifiant du tenant lu dans VHP.V_LOCATAIRE)
cp ~/vhp/courante/docker-compose.vague-4-telesoin.yml ~/telesoin/surcharge.yml
cd && T="docker compose -p telesoin --project-directory telesoin/courante --env-file telesoin/.env --env-file telesoin/.env.livraison \
  -f telesoin/courante/docker-compose.yml -f telesoin/courante/deploiement/ovh/docker-compose.production.yml \
  -f telesoin/courante/deploiement/ovh/docker-compose.livraison.yml -f telesoin/surcharge.yml --profile auto-heberge"
$T up -d --no-build api
```

Ensuite, à l'écran d'exploitation de Télésoin, déclarer le fournisseur de l'établissement de démonstration :

- émetteur `https://id.vinasign.vinaitsolution.com/realms/vhp`, client `vhp-sad-web` ;
- secret `env:TELESOIN_OIDC_DEMO_VHP` ;
- `mfaExigeeDuFournisseur` levé : il faut que G-4, le parcours MFA avec `amr` du royaume `vhp`, soit fait.

Puis activer le module `SAD` pour le tenant `cisss-demo` (la console n'a pas d'écran, B-03), une fois le manifeste publié :

```bash
ssh deploy@<hôte> 'python3 - demo.sante.vinaitsolution.com <identifiant du tenant> SAD actif' \
  < telesoin/deploiement/ovh/vhp/keycloak/module-d-un-locataire.py
```

Enfin, donner l'entrée du module à la personne : sans `sad.module.acceder`, le portail ne l'offre pas. Les deux scripts
sont déposés côte à côte sur l'hôte (`~/vhp/outils/vague-4`) :

```bash
python3 ouvrir-un-module-a-la-personne.py https://cisss-demo.demo.sante.vinaitsolution.com SAD
```

### Contrôles de santé

- Le journal de `telesoin-api` indique que le manifeste SAD est publié ; plateforme-api répond 200 au
  `PUT /api/v1/service/modules/SAD/manifeste`.
- `GET /bff/api/v1/moi/modules`, connecté au portail en tant que `utilisateur`, contient la tuile `SAD` avec l'URL
  `/sad/`.
- `https://cisss-demo.demo.sante.vinaitsolution.com/sad/` rend un 302 vers `https://telesoin.vinaitsolution.com/`.
  La connexion par le fournisseur « VHP » aboutit sans nouvelle saisie de mot de passe : c'est le SSO.
- Module désactivé pour le tenant : Télésoin refuse l'accès, en refus par défaut.
- Les e2e Télésoin habituels restent verts : aucune régression.

### Retour arrière

- Retirer `~/telesoin/surcharge.yml`, puis `$T` sans elle et `up -d --no-build api`.
- Retirer le fournisseur VHP à l'écran d'exploitation.
- La tuile peut rester : la redirection est inoffensive.

---

## Vague 5 — Autres modules santé (GePS, PCI, Transport : 0 h ; VinaMedic : ½ à 1 jour)

**GePS, PCI et Transport santé** tournent déjà. Ils ne sont ni recréés ni touchés. Le portail les atteint par les
redirections `/geps/` et `/pci/` (vague 2). Leurs tuiles n'apparaissent dans `moi/modules` qu'une fois leur manifeste
publié (`vhp-geps-api`, `vhp-pci-api`) : ces modules ne parlent pas encore à la plateforme (B-08).

**VinaMedic.**

- **Préalables** : B-07 levé (palier OVH et profil de démonstration écrits dans le dépôt VinaMedic, royaume
  `vinamedic-demo` copié dans `keycloak/`), D-11, DNS `vinamedic.vinaitsolution.com A 51.222.86.37`, mémoire
  disponible (03 § 3).
- **Poste local** : `docker build --platform linux/amd64 -t vinamedic/api:$V backend`, puis
  `docker build --platform linux/amd64 --target production -t vinamedic/web:$V frontend`, puis
  `docker save | gzip | ssh … docker load`.
- **Hôte** :

  ```bash
  docker compose -p vinamedic --env-file ~/vinamedic/.env -f ~/vhp/courante/docker-compose.vague-5-vinamedic.yml up -d
  docker network connect vinamedic_partage vina_nginx
  bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh noms-acme vinamedic.vinaitsolution.com
  docker exec vina_certbot certbot certonly --webroot -w /var/www/certbot --non-interactive \
    --cert-name vinamedic.vinaitsolution.com -d vinamedic.vinaitsolution.com
  bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh ajouter ~/vhp/courante/nginx/vhp-vague-5.conf
  ```

- **Contrôles** :
  - `https://vinamedic.vinaitsolution.com/` répond 200 ;
  - `/oidc/realms/vinamedic-demo/.well-known/openid-configuration` répond 200 ;
  - mesure de la vague 5.
- **Retour arrière** : `docker compose -p vinamedic … stop`, retour de `prod.conf` par sa copie, puis
  `docker network disconnect vinamedic_partage vina_nginx`.

---

## Vague 6 — Bancs, passerelles et vitrine (2 à 3 h)

**Préalables** : D-06 (vitrine sur `sante.vinaitsolution.com`, Transport sur `transport.vinaitsolution.com`), puis
Transport santé reconfiguré dans `~/vina-sante` (`APP_DOMAIN`, `APP_CORS_ALLOWED_ORIGINS`, `APP_AUTH_COOKIE_*`) et
recréé. Le nom `transport.vinaitsolution.com` figure déjà au DNS et au certificat partagé.

- **Poste local**, une image par dépôt :
  - `docker build --platform linux/amd64 -t vina/index-patient:$V ~/project/vina-index-patient` ; de même pour
    `vina/poussee`, `vina/banc-hl7` et `vina/banc-objets` ;
  - `docker build … -t vhp/vitrine:$V ~/project/vhp-vitrine` ;
  - puis `docker save | gzip | ssh … docker load`.
- **Hôte** :

  ```bash
  B="docker compose -p vhp-bancs --env-file $HOME/vhp/.env -f $HOME/vhp/courante/docker-compose.vague-6-bancs.yml"
  $B up -d vitrine                         # les bancs ensuite, si la mémoire le permet (03 § 3, rang 1)
  # Vitrine sur sante.vinaitsolution.com : les deux amonts du bloc existant (lignes 324 et 335), en une ligne.
  bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh remplacer-amont \
    'proxy_pass http://vinasante-frontend:80;' 'set $vhp_vitrine vhp-vitrine:8080; proxy_pass http://$vhp_vitrine;'
  # Transport santé sur son propre nom (bloc par variable) :
  bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh ajouter ~/vhp/courante/nginx/vhp-vague-6.conf
  $B up -d base index-patient poussee banc-hl7
  $B run --rm banc-objets catalogue          # outil à la demande
  ```

- **Contrôles** :
  - `curl -s https://sante.vinaitsolution.com/ | grep -o '<title>[^<]*'` rend le titre de la vitrine ;
  - `https://transport.vinaitsolution.com/` rend « VINA Santé — Transport des usagers » ;
  - les sondes `$B ps` sont `healthy` ;
  - `notification-api` joint `vhp-poussee:8080` ;
  - mesure de la vague 6.
- **Retour arrière** :
  - `$B stop` ;
  - retour de `prod.conf` par sa copie, qui remet `vinasante-frontend` sur `sante.` ;
  - retour de la configuration de Transport santé.

---

## Contrôle de bout en bout — portail → module SAD

Après les vagues 1, 2 et 4 : voir `06-e2e-portail-vers-sad.md`. C'est le critère d'acceptation d'US-639.
