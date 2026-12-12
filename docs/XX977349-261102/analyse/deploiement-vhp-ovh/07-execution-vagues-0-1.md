# 07 — Exécution des vagues 0 et 1 (2026-12-12)

Exécutées le 2026-12-12 entre 14 h 47 et 15 h 04 UTC, sur `deploy@51.222.86.37`, avec l'accord donné le même jour.
Branche : `us-639-vagues-0-1`. Version déposée `~/vhp/versions/7fad344907d6`, puis `e75bf3e3e272` (même contenu du
palier, scripts de royaume corrigés compris), vers laquelle pointe `~/vhp/courante`.

Décisions appliquées : **vina-cms reste en marche** (`vina_cms_backend`, `vina_cms_postgres`, `vina_nginx`,
`vina_analytics`, `vina_rabbitmq`), SQL Server 2022 Express, royaume `vhp` dans `vinasign-keycloak` limité à 1 Gio,
images par `docker save | ssh docker load`. La vague 2 attend l'accord de l'utilisateur.

## 1. Vague 0

### Amonts nginx (B-13)

- Copies de `~/vina-cms/nginx/prod.conf` : `prod.conf.avant-us-639-vague-0-20261212T144724Z` (manuelle) et
  `prod.conf.avant-us-639-20261212T144748Z` (script).
- `editer-prod-conf-en-place.sh variabiliser` : **6 amonts** passés par variable (`roundcube:80`,
  `freelance-frontend:80`, `assnat-web:3000` ×3, `assnat-cms:80`). `cms-backend:8090` reste écrit en dur : vina-cms
  n'est pas arrêté. Même inode (1005060) ; empreintes de l'hôte et du conteneur identiques ; `nginx -t` réussi, puis
  rechargement.
- Toutes les adresses répondaient comme avant, sauf `edition-assnat` (500 intermittent). Cause **antérieure et
  étrangère** à la modification : la base `assnat-base` était en reprise après plantage (« the database system is in
  recovery mode »), et un appel direct au conteneur `assnat-cms`, sans nginx, rendait le même 500.

### Conteneurs arrêtés (17, `docker stop` seulement)

| Projet | Conteneurs | Redémarrage avant | Après |
|---|---|---|---|
| assnat | `assnat-web`, `assnat-cms`, `assnat-recherche`, `assnat-base` | unless-stopped | inchangé (ne revient pas après un stop) |
| contractuelle_contrat | `contrat-frontend`, `contrat-backend`, `contrat-db` | unless-stopped | inchangé |
| freelance-invoicing | `freelance-frontend`, `freelance-backend`, `freelance-clamav`, `freelance-pg` | unless-stopped | inchangé |
| vinafleet-demo, vinafleet-tuiles | `vinafleet-web`, `vinafleet-api`, `vinafleet-tuiles`, `vinafleet-prod-postgres` | unless-stopped | inchangé |
| vina-cms | `vina_roundcube`, `vina_roundcube_postgres` | **always** | **no** (`docker update --restart=no`) |

**Pour tout remettre en marche** (bases d'abord) :

```bash
docker update --restart=always vina_roundcube vina_roundcube_postgres
docker start vina_roundcube_postgres assnat-base contrat-db freelance-pg vinafleet-prod-postgres
docker start vina_roundcube assnat-recherche assnat-cms assnat-web contrat-backend contrat-frontend \
  freelance-clamav freelance-backend freelance-frontend vinafleet-tuiles vinafleet-api vinafleet-web
```

Les amonts variabilisés peuvent rester : un site arrêté rend 502 sur ses seuls noms, et `nginx -t` réussit.

### Mesures (`~/vhp/mesures/vague-0-avant.txt`, `vague-0-apres.txt`)

| | Avant (14 h 47) | Après (14 h 50) | Écart |
|---|---:|---:|---:|
| `available` (Mio) | 3 090 | 5 148 | **+2 058** |
| Échange utilisé (Mio) | 4 075 / 4 095 | 2 613 / 4 095 | −1 462 |
| Disque `/` | 77 Go, 80 % | 77 Go, 80 % | — |

## 2. Vague 1

### Ce qui est déployé

| Élément | Référence |
|---|---|
| SQL Server 2022 **Express** (`MSSQL_PID=Express`, confirmé au journal) | `mcr.microsoft.com/mssql/server@sha256:aa8b3d8c1fcfbc2613c30c9f47df4cdb83cca7d1af3793809be23d9268dc8aff` |
| `vhp/plateforme-api:687171cd1873` | image locale `sha256:49cd7ca4e9db…`, chargée sur l'hôte `sha256:e8592c4113bada8e3e84c2addc5ed2e8e30caa79659dab2196d8120941b3ce0f` |
| `vhp/plateforme-migration:687171cd1873` | image locale `sha256:ca0371b47ce9…`, chargée sur l'hôte `sha256:c8b56a2899fb571a0c42dfbcea049e94418f8060cabd97aa19da83f0061507ce` |
| Royaume `vhp` | `keycloak/vhp-realm-ovh.json` de la branche, dans `vinasign-keycloak` (Keycloak 26.3) |

**Révision des sources.** `~/project/vhp-plateforme` et `~/project/vhp-deploiement` sont des dépôts git **sans
aucun commit ni distant** : il n'y a pas de SHA de commit à consigner. L'étiquette `687171cd1873` est l'empreinte
des artefacts : les 12 premiers caractères du SHA-256 de (SHA-256 de `plateforme-api-0.1.0-SNAPSHOT-exec.jar`
`c16b988a…dc58762`, puis SHA-256 de l'arborescence `plateforme-migration/target/migration` `8f8e9d7a…dd08ff81`).
Le jar date du 2026-12-07 ; aucune source n'est plus récente ; ses rapports surefire et failsafe donnent 137 essais
sans erreur ni échec. Les scripts SQL viennent de `vhp-deploiement/sql/genere/local`.

### Écarts corrigés dans ce dépôt pendant la vague

| Écart | Correction |
|---|---|
| `LIQUIBASE_COMMAND_CHANGELOG_FILE: db.changelog-master.yaml` : le fichier est à `db/changelog/` sous `LIQUIBASE_SEARCH_PATH` | chemin corrigé dans les vagues 1 et 3 |
| `application.yaml` de plateforme-api n'importe pas de configtree : `spring.datasource.password` n'aurait pas été lu | `SPRING_CONFIG_IMPORT: optional:configtree:/mnt/secrets/` (vague 1) |
| V-05 : `kcadm` n'envoie que du JSON, alors qu'`upload-certificate` attend un formulaire multipart ; de plus, `docker cp` laissait le PEM en 0600 à l'uid de l'hôte, illisible pour Keycloak et impossible à effacer de `/tmp` | envoi multipart depuis l'hôte vers l'adresse du conteneur sur son réseau Docker (jamais par nginx) |
| Mappeurs d'audience avec `included.client.audience` : Keycloak le préfère à `included.custom.audience`, et le jeton portait `aud=plateforme-api` au lieu de `vhp-plateforme` (refus 401 « audience attendue : vhp-plateforme ») | `included.client.audience` retiré des 6 portées ; `partialImport` ignorant les portées, le script réaligne leurs mappeurs |

### Keycloak de VinaSign

1. Sauvegarde complète avant toute modification :
   `~/sauvegardes/keycloak-vinasign/20261212T145510Z-avant-us-639-limite/keycloak.dump` (pg_dump `-Fc`), avec la
   surcharge et l'`inspect` d'avant. Le script du royaume en refait une à chaque passage (`…-avant-vhp`).
2. Limite portée à **1 Gio, sans échange**, dans la surcharge `docker-compose.theme-telesoin.yml`
   (`telesoin/deploiement/ovh/keycloak/`, déposée dans `~/projets/VinaSign/deploy/ovh/`). Conteneur **recréé une
   fois** par cette surcharge (`up -d --no-deps --no-build keycloak`), prêt en 30 s : `Memory=MemorySwap=1073741824`.
3. Vérifications après : découverte `vinasign`, `telesoin-sq-cn` et `telesoin-sq-at` à 200 ; portail VinaSign 200 ;
   page de connexion du client `vinasign-portail` (PKCE) à 200 avec son formulaire ; `master` et `/admin` à 404.
4. Royaume `vhp` créé ; secrets des 8 comptes de service posés ; clés publiques de `portail-bff` et `console-bff`
   posées (`jwt.credential.public.key`) ; comptes `superadmin`, `admin-tenant`, `utilisateur` avec un mot de passe
   tiré sur l'hôte (`~/vhp/keycloak/comptes-de-demonstration.env`, 0600).
5. `~/telesoin/.env` : **deux clés ajoutées** (`TELESOIN_OIDC_DEMO_VHP`, `TELESOIN_VHP_CLIENT_SECRET`), aucune autre
   modifiée ; copie préalable dans `~/sauvegardes/telesoin.env.avant-us-639-*`. Aucun conteneur Télésoin touché.

**Limite connue.** Le `deployer.sh` de VinaSign compose avec `-f docker-compose.yml` seul : son prochain
déploiement recréerait Keycloak sans la surcharge, donc à 768 Mio et sans le thème Télésoin (V-07, ADR-0235).

### nginx

`location ~ ^/(realms/(vinasign|vhp|telesoin-[a-z0-9-]+)|resources)/` (mode `remplacer`, copie
`prod.conf.avant-us-639-20261212T150023Z`). Résultat : `realms/vhp/.well-known/openid-configuration` 200, émetteur
`https://id.vinasign.vinaitsolution.com/realms/vhp` ; `realms/master/…`, `realms/vhpx/…`, `/admin/` et
`/admin/master/console/` à 404.

### Contrôles de santé

| Contrôle | Résultat |
|---|---|
| `vhp-sql` | healthy en 30 s ; « Express Edition (64-bit) » |
| `vhp-sql-init` | exit 0 ; 14 connexions actives avec leur mot de passe propre, 14 désactivées (modules non déployés) |
| `vhp-plateforme-migration` | exit 0 ; 22 changesets, « Update has been successful » |
| Schémas | `VHP`, `IDENTITE`, `ABSENCES`, `AUDIT`, `DOCUMENT`, `NOTIFICATION`, `PATIENT`, `INTEGRATION`, `PCI`, `GEPS`, `SAD`, `SIGN`, `SIGN_CONFIANCE`, `BRAN`, `MED`, `RAPPORT` |
| `vhp-plateforme-api` | healthy ; `/actuator/health` `{"status":"UP"}` ; pool Hikari connecté en `VHP_APP_VHP` ; démarrage en 14,5 s |
| API sans jeton | `GET /api/v1/service/locataires/actifs` → 401 |
| API avec un jeton client credentials du royaume `vhp` | jeton validé (émetteur, signature, audience `vhp-plateforme`) → **403** « portée de service manquante : vhp.plateforme.resolution » : voir B-14 |
| Découverte du royaume `vhp` | 200 |

### Mesures (`~/vhp/mesures/vague-1.txt`, 15 h 04)

| | Mio |
|---|---:|
| `available` | **4 337** (critère ≥ 3,5 Gio : tenu) |
| Échange utilisé | 2 721 / 4 095 |
| `vhp-sql` | 757 / 2 304 |
| `vhp-plateforme-api` | 236 / 640 |
| `vinasign-keycloak` | 538 / 1 024 (512 avant) |
| Disque `/` | 80 Go, **83 %** (+3 Go : image SQL Server, couches JVM et Liquibase, volume) |

Aucun conteneur redémarré de lui-même (`RestartCount` à 0 partout).

### Retour arrière de la vague 1 (non exécuté : la vague est verte)

```bash
C="docker compose --env-file $HOME/vhp/.env --project-directory $HOME/vhp/courante -f $HOME/vhp/courante/docker-compose.vague-1.yml"
$C stop plateforme-api sql                                  # les données restent dans vhp_donnees-sql
cat ~/vina-cms/nginx/prod.conf.avant-us-639-20261212T150023Z > ~/vina-cms/nginx/prod.conf \
  && docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload
docker exec vinasign-keycloak /opt/keycloak/bin/kcadm.sh delete realms/vhp --config /tmp/kcadm-vhp.config
# Limite de Keycloak : reposer la surcharge d'avant, puis recréer keycloak seul (même commande que monter-le-theme)
cp ~/sauvegardes/keycloak-vinasign/20261212T145510Z-avant-us-639-limite/docker-compose.theme-telesoin.yml.avant \
   ~/projets/VinaSign/deploy/ovh/docker-compose.theme-telesoin.yml
```

## 3. Ce qu'il faut pour la vague 2

- **DNS : déjà en place.** `*.demo.sante.vinaitsolution.com A 51.222.86.37` répond sur le serveur faisant autorité
  (`dns200.anycast.me`, TTL 3 600) : `cisss-demo.demo.sante`, `x.demo.sante` et `a.b.demo.sante` résolvent. Aucun
  AAAA : le contrôle IPv6 V-01 est sans objet tant qu'aucun AAAA n'est ajouté. Rien à créer, sauf si l'utilisateur
  préfère des noms explicites.
- **Certificat** : une lignée propre `demo.sante.vinaitsolution.com` par HTTP-01 (le générique ne s'obtient que par
  DNS-01, non démontré sur cet hôte) :

  ```bash
  N="cisss-demo.demo.sante.vinaitsolution.com vina-operateurs.demo.sante.vinaitsolution.com console.demo.sante.vinaitsolution.com plateforme-api.demo.sante.vinaitsolution.com"
  bash ~/vhp/courante/nginx/editer-prod-conf-en-place.sh noms-acme $N
  docker exec vina_certbot certbot certonly --webroot -w /var/www/certbot --non-interactive \
    --cert-name demo.sante.vinaitsolution.com $(printf -- '-d %s ' $N)
  ```

  Jamais `--expand` sur la lignée partagée `vinaitsolution.com`.
- **B-14 à lever avant** que portail-bff puisse résoudre un tenant (voir 05).
- Mémoire : 4 337 Mio disponibles ; la vague 2 en attend 656, le cumul 2 + 3a + 3b + 4 + vitrine 2 279, alors que
  SQL Server peut encore prendre ≈ 950 Mio en remplissant son tampon (voir 03 § 1 bis).
