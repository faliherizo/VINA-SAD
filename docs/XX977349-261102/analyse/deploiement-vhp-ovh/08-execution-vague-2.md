# 08 — Exécution de la vague 2 (2026-12-12)

Exécutée le 2026-12-12 entre 15 h 10 et 15 h 40 UTC, sur `deploy@51.222.86.37`, avec l'accord donné le même jour
(déploiement VHP autorisé, générique `*.demo.sante.vinaitsolution.com A 51.222.86.37` créé par l'utilisateur).
Branche : `us-639-vague-2`. Version déposée `~/vhp/versions/9a62214166c0` (fichiers de la branche à son dernier état,
`sql/genere` recopié de la version précédente, à l'identique), vers laquelle pointe `~/vhp/courante`.

**Résultat : vague verte.** Portées de service (B-14) et MFA (B-06) levées ; certificat propre ; Redis, portail-bff et
console-bff sains ; parcours de connexion réel abouti sur la console et sur le portail du tenant `cisss-demo`, créé
par la console. Aucun site hors plan n'a changé d'état.

## 1. Statut des sites (sonde externe, `curl https://<nom>/`)

Relevé avant (15 h 12), après le défi ACME, après l'ajout des blocs nginx, puis à la fin (15 h 39) : **identique à
chaque fois**, et identique à l'état laissé par la vague 0.

| Code | Noms |
|---|---|
| 200 | `vinaitsolution.com`, `www.`, `api.`, `geps.`, `pci.`, `sante.`, `signer.vinasign.`, `telesoin.`, `vinasign.` ; découvertes des royaumes `vinasign`, `telesoin-sq-cn` et `vhp` |
| 302 | `admin.`, `clincom.geps.`, `urgence-sante.geps.`, `urgence-sante-demo.geps.` |
| 401 | `courriel.vinasign.` |
| 404 | `id.vinasign.` (racine fermée, attendu) |
| 502 | `bibliotheque-assnat.`, `contrat.`, `demo-assnat.`, `edition-assnat.`, `fleet.`, `nexus.`, `webmail.` (arrêtés en vague 0) |
| sans DNS | `auth.` et les noms d'essai sous `*.contrat`, `*.fleet`, `*.pci`, `*.vinasign` |

Nouveaux noms : `cisss-demo.demo.sante` 302 (vers la connexion), `console.demo.sante` 302, `vina-operateurs.demo.sante`
404 (aucun tenant de ce nom : la garde du BFF ne sert rien), `plateforme-api.demo.sante` 403 depuis l'Internet.

## 2. B-14 : portées de service

`PorteesService` (`vhp-plateforme/plateforme-contrat`, lu sans modification) déclare sept portées ; `plateforme-client`
en **demande d'office cinq** (`resolution`, `activations`, `acces`, `sel`, `manifeste`) à chaque jeton. Mesuré avant
correction : Keycloak refuse alors le jeton entier (`invalid_scope`) si une seule n'est pas attribuée au client.

Correction, dans `vhp-realm-ovh.json` et `configurer-royaume-vhp.sh` (par le nouveau `administrer-royaume-vhp.py`) :

- sept portées de client `vhp.plateforme.*` (`include.in.token.scope=true`), attribuées en **facultatives** à chaque
  client de service ; chacune porte un **rôle de portée** `vhp-portee-<nom>` ;
- une portée qui a un rôle de portée n'entre dans le jeton que si le compte de service a ce rôle : chaque client peut
  donc demander les cinq sans les obtenir. Moindre privilège :

| Compte de service | Portées obtenues |
|---|---|
| `vhp-portail-bff` | `resolution` |
| `vhp-absences-api`, `vhp-audit-api`, `vhp-document-api`, `vhp-sad-api` | `resolution`, `acces`, `activations`, `manifeste` |
| `vhp-notification-api`, `vhp-integration-api`, `vhp-patient-api` (ils chiffrent) | les mêmes, plus `sel` |
| aucun | `parametres`, `referentiels` (aucun module ne les lit encore) |

- `partialImport` recrée les clients, et leurs comptes de service avec eux : les rôles se reposent à chaque passage.
  Le script est rejoué cinq fois pendant la vague ; au second passage, rien n'est recréé (idempotent).

**Essais** (jeton client credentials demandant les cinq portées, comme `plateforme-client`) :

| Appelant | Portées du jeton | `locataires/actifs` | `locataires/resolution` | `locataires/{id}/sel` |
|---|---|---:|---:|---:|
| `vhp-portail-bff` | `vhp.plateforme.resolution` | **200** | 200 | **403** |
| `vhp-absences-api` | `activations manifeste acces resolution` | 200 | — | — |
| `vhp-notification-api` | `sel activations manifeste acces resolution` | 200 | 200 | **200** |

Appels faits par le relais TLS interne `plateforme-api.demo.sante.vinaitsolution.com` depuis `vhp_partage` ; sans
jeton 401, hors `/api/v1/service/` 404. Le journal de portail-bff ne contient aucune `PlateformeIndisponible`.

## 3. Écarts du royaume trouvés et corrigés pendant la vague

Ils empêchaient toute connexion d'utilisateur depuis la vague 1 (seuls des jetons de service avaient été essayés) :

| Écart | Preuve | Correction |
|---|---|---|
| **Portées intégrées absentes** : un royaume importé avec une liste `clientScopes` ne reçoit pas `basic`, `profile`, `email`, `roles`, `acr`, `web-origins`, `organization`… | `invalid_scope` « openid profile email » au départ de la connexion | les onze portées OIDC intégrées de Keycloak 26.3, recopiées d'un royaume `telesoin-*` (lecture seule), ajoutées au fichier ; `basic`, `acr` et `web-origins` ajoutées aux deux BFF |
| **Aucune revendication VHP** : `vhp-securite` lit `vhp_locataire`, `vhp_utilisateur`, `vhp_roles` et `amr` (`RevendicationsVhp.PAR_DEFAUT`) ; aucun royaume, même de développement, ne les émet | `grep` des dépôts VHP : seuls des essais les fabriquent | portée `vhp-revendications` (attribut `vhp_locataire`, identifiant Keycloak, rôles du royaume, `oidc-amr-mapper`), par défaut sur `portail-bff` et `console-bff` ; attribut `vhp_locataire` déclaré au profil utilisateur, modifiable par l'administrateur seul |
| **kid de la clé `private_key_jwt`** : le BFF signe avec kid = empreinte RFC 7638 (`CleClientJwt`) ; une clé versée en « Public Key PEM » reçoit de Keycloak un autre kid | `CODE_TO_TOKEN_ERROR … client_credentials_setup_required`, « Requested kid: _EkUf… Available kids: bAWh… » | clé posée en JWKS du client (`use.jwks.string`), kid calculé comme le BFF ; plus d'envoi multipart (V-05 remplacé) |
| **Joker dans l'hôte de l'URI de redirection** (`https://*.demo.sante…/bff/connexion/rappel`) : Keycloak ne l'accepte qu'en fin de chemin | « Paramètre invalide : redirect_uri » | une URI par hôte de tenant (`cisss-demo`, `vina-operateurs`) ; un nouveau tenant demande la sienne, avec son nom au certificat |
| **Noms des comptes** « Admin (DEV) » : le profil utilisateur refuse les parenthèses et bloque la connexion | « La valeur contient des caractères invalides » | noms réalignés à chaque passage (`administrer comptes`) |
| **{baseUrl} en http** derrière `vina_nginx` | `redirect_uri=http://console…` | `SERVER_FORWARD_HEADERS_STRATEGY=native` sur les deux BFF |
| **403 tenant-discordant** sur `/bff/api/**` : le BFF relaie avec `X-Forwarded-Host`, que plateforme-api ignorait | `/bff/api/v1/moi/contexte` → 403 | même réglage sur plateforme-api (vague 1), recréée seule (`--no-deps`) |

## 4. B-06 : parcours MFA

Parcours `navigateur-vhp`, copie à l'identique du parcours `navigateur-telesoin` d'US-631 (alias renommés) : cookie,
sinon mot de passe (`amr=pwd`) → second facteur exigé (TOTP ou WebAuthn s'il est inscrit, sinon inscription TOTP
imposée, `amr=otp`/`hwk`) → `allow-access-authenticator` qui ajoute `amr=mfa`. Choisi comme `browserFlow` du royaume ;
politique TOTP et actions requises reprises du même royaume. Créé par l'API d'administration s'il manque
(`partialImport` ignore les parcours) ; laissé tel quel s'il existe.

Preuve : la console a accepté `POST /api/v1/plateforme/locataires` (201). Cette chaîne exige `vhp-superadmin` **et**
une valeur MFA dans `amr` (`OperateurPlateforme.depuis`).

## 5. Certificat

| | |
|---|---|
| Lignée | `demo.sante.vinaitsolution.com` (propre ; la lignée partagée n'est pas touchée, aucun `--expand`) |
| Noms | `cisss-demo`, `console`, `plateforme-api`, `vina-operateurs` `.demo.sante.vinaitsolution.com` |
| Émetteur, clé | Let's Encrypt YE2, ECDSA ; série `642ba6e3d173b7cf5783a277f234474193a` |
| Validité | du 2026-12-12 14:20:29 au 2027-03-12 14:20:28 UTC |
| Empreinte SHA-256 | `A1:7C:89:96:FD:A3:20:16:2C:DF:7D:E2:4A:A2:B9:CD:8C:76:1C:3A:22:04:42:86:63:AD:13:88:01:1A:D8:A7` |
| Défi | HTTP-01 par webroot (`noms-acme` d'abord : noms ajoutés au bloc 80, même inode, `nginx -t`, rechargement) |
| Renouvellement | couvert : `vina_certbot` tourne `certbot renew` toutes les 12 h (toutes les lignées, `authenticator = webroot`), et le cron mensuel de `deploy` renouvelle puis recharge nginx. `certbot renew --dry-run --cert-name demo.sante…` : succès |

Le générique `*.demo.sante` de nginx sert ce certificat : un tenant d'un autre nom aurait une erreur TLS tant que son
nom n'est pas ajouté à la lignée (`certbot certonly --cert-name demo.sante… -d … --expand` sur **cette** lignée).

## 6. nginx

- `docker network connect --alias plateforme-api.demo.sante.vinaitsolution.com vhp_partage vina_nginx`.
- `editer-prod-conf-en-place.sh ajouter vhp-vague-2.conf` : même inode (1005060), empreintes hôte et conteneur
  identiques, `nginx -t` réussi, rechargement (jamais de redémarrage). Copies de retour :
  `prod.conf.avant-us-639-20261212T151852Z` (avant `noms-acme`) et `prod.conf.avant-us-639-20261212T152414Z` (avant
  les blocs 443).

## 7. Images et services

| Élément | Référence |
|---|---|
| `vhp/portail-bff:9a1d2832eeb9` | locale `sha256:1cdc03b7ccea…`, chargée sur l'hôte `sha256:7d60990278fd752dc83f27ec906b6427294dfbdc04e07ebea6837cae63fb7a47` |
| `vhp/console-bff:9a1d2832eeb9` | locale `sha256:f80234b536b7…`, chargée sur l'hôte `sha256:9c8f6d0d06163da0554ccbfc5f8bc2d4d4ee63972cb42f567239622ea6072b8b` |
| Redis | `redis@sha256:7f7d30b7fdd09467bac58198a1f166dd69789d348d4fe859cccb20e0cf287fbe` (`redis:7.4-alpine`), épinglé dans `~/vhp/.env` |

**Empreinte.** Comme en vague 1 (dépôt sans commit) : 12 premiers caractères du SHA-256 du SHA-256 de
`plateforme-bff-0.1.0-SNAPSHOT-exec.jar` (`c9780a03…5cc9af4`, du 2026-12-07 ; aucune source plus récente ; failsafe :
17 essais sans erreur). Les BFF ont donc leur propre variable, `VHP_BFF_VERSION`, distincte de
`VHP_PLATEFORME_VERSION`. Expédiées par `docker save | gzip | ssh 'gunzip | docker load'`.

**Secrets.** Ceux de la vague 1 suffisent (aucun nouveau) : `redis.env` et `spring.data.redis.password` des deux BFF
identiques, tous en 0600 ; la clé privée de chaque BFF correspond à la clé publique déposée en vague 1 (comparaison
d'empreintes, rien affiché).

**Contrôles de santé.**

| Contrôle | Résultat |
|---|---|
| `vhp-redis`, `vhp-portail-bff`, `vhp-console-bff` | `healthy` ; BFF démarrés en 18 s |
| Départ de connexion de la console | 302 vers `…/realms/vhp/protocol/openid-connect/auth`, `client_id=console-bff`, PKCE S256, `redirect_uri=https://console…/bff/connexion/rappel` |
| `console…/bff/utilisateur` sans session | 401 |
| Relais interne depuis `vhp_partage` | 401 sans jeton ; 200 avec jeton ; 404 hors `/api/v1/service/` |
| Même nom depuis l'Internet (V-01) | 403 ; aucun AAAA publié |
| `RestartCount` | 0 partout |

**Note.** Le premier `up -d --no-recreate redis portail-bff console-bff` a **relancé** `sql-init` et
`plateforme-migration` (dépendances `service_completed_successfully`) : sans effet (mots de passe identiques,
« Database is up to date, no changesets to execute »), mais il faut `--no-deps` pour les passages suivants.

## 8. Parcours de connexion réel

Navigateur simulé (urllib, sur l'hôte : mots de passe jamais sortis), sur les vraies adresses publiques :

| Compte | Parcours | Résultat |
|---|---|---|
| `superadmin` (console) | départ → mot de passe → **inscription TOTP** imposée → retour → session | `/bff/utilisateur` 200, `locataire: null` ; `GET /bff/api/v1/plateforme/locataires` 200 ; `POST` 201 : tenant **`cisss-demo`** `01a26ae3-1c92-7de9-b2dd-9ecad9311fa9` (SAAS, CA-QC, America/Toronto, hôte `cisss-demo.demo.sante.vinaitsolution.com`, administrateur local `admin-tenant`) |
| `admin-tenant` (portail `cisss-demo`) | départ → mot de passe → inscription TOTP → retour | `/bff/utilisateur` 200 avec le tenant ; `/bff/api/v1/moi/contexte` 200 (permissions d'administrateur local) ; `/bff/api/v1/moi/modules` 200 (tuile `VHP`) ; approbation de l'adhésion d'`utilisateur` : 204 |
| `utilisateur` (portail `cisss-demo`) | idem | contexte 200 (adhésion approuvée, aucune permission), modules `[]` |
| tous | racine `/` après connexion | **404** : le portail n'a pas encore sa SPA de hub (B-03) |

Comptes : `admin-tenant` et `utilisateur` portent `vhp_locataire` (posé par `administrer rattacher`, depuis
`~/vhp/keycloak/locataire-demo.env`). Mots de passe et secrets TOTP (base32, pour l'application d'authentification)
dans **`~/vhp/keycloak/comptes-de-demonstration.env`** (0600) : `VHP_DEMO_MOT_DE_PASSE`, `VHP_TOTP_SUPERADMIN`,
`VHP_TOTP_ADMIN_TENANT`, `VHP_TOTP_UTILISATEUR` (la dernière ligne d'une clé l'emporte).

## 9. Mesures (`~/vhp/mesures/vague-2-avant.txt`, `vague-2.txt`)

| | Avant (15 h 14) | Après (15 h 39) |
|---|---:|---:|
| `available` (Mio) | 4 346 | **3 796** (−550 ; 656 attendus) |
| Échange utilisé | 2 721 / 4 095 | 2 719 / 4 095 |
| `vhp-redis` | — | 4 / 64 |
| `vhp-portail-bff` | — | 229 / 512 |
| `vhp-console-bff` | — | 224 / 512 |
| `vhp-plateforme-api` (recréée) | 238 / 640 | 206 / 640 |
| `vhp-sql` | — | 762 / 2 304 |
| `vinasign-keycloak` | 541 / 1 024 | 573 / 1 024 |
| Disque `/` | 83 % | 84 % (17 Go libres) |

**Reste pour la suite**, réserve de 1 200 déduite : 3 796 − 1 200 = **2 596 Mio**. Attendus : vague 4 (40), 3a
(1 205), 3b (370), vitrine (8), soit 1 623 ; il reste **≈ 973 Mio**, ou **≈ 30 Mio** si SQL Server remplit tout son
tampon (+ ≈ 940). Les quatre tiennent, sans marge au pire : mesurer après 3a avant d'engager 3b.

## 10. Retour arrière (non exécuté : la vague est verte)

```bash
C="docker compose --env-file $HOME/vhp/.env --project-directory $HOME/vhp/courante -f $HOME/vhp/courante/docker-compose.vague-1.yml -f $HOME/vhp/courante/docker-compose.vague-2.yml"
$C stop portail-bff console-bff redis
cat ~/vina-cms/nginx/prod.conf.avant-us-639-20261212T151852Z > ~/vina-cms/nginx/prod.conf \
  && docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload
docker network disconnect vhp_partage vina_nginx
# Royaume : pg_restore de la sauvegarde ~/sauvegardes/keycloak-vinasign/20261212T15*-avant-vhp la plus ancienne du jour
```

Le certificat peut rester. Le tenant `cisss-demo` reste en base (fermeture par la console si besoin).

## 11. Ce que demande la story « hub du portail » (B-03)

Le portail **est** `portail-bff` (profil `portail` de `vhp-plateforme`) : il est déployé et sert l'hôte de chaque
tenant, la connexion et le relais `/bff/api/**`. Ce qui manque est la **SPA du hub** (VHP-082 : accueil et tuiles,
accès en attente, choix du tenant, profil, aide ; `docs/03-architecture-logicielle/05-frontend-design-system.md` de
VHP) :

1. la construire dans `~/project/vhp-front`, sur `@vhp/ds`, `@vhp/entete` et `@vhp/acces` (la `demo/` actuelle tourne
   sur `serveur-fictif.ts`) ;
2. **aligner le contrat BFF ↔ `@vhp/acces`** : la bibliothèque attend `/bff/session` sous le préfixe `/portail/bff/…`,
   alors que le BFF sert `/bff/utilisateur` à la racine, et `/api/v1/moi/contexte` n'a pas la forme qu'elle lit ;
3. copier le build dans `static/index.html` de l'image (le BFF n'active `ControleurSpa`, avec son nonce CSP, que si
   cette ressource existe), nouvelle empreinte `VHP_BFF_VERSION` ;
4. essais : axe-core et largeurs de référence sur chaque état (accueil, accès en attente, erreur), fr-CA, puis l'e2e
   portail → SAD de 06.

La console a le même manque (aucune SPA de console) : ses écrans s'utilisent aujourd'hui par `/bff/api/**`.
