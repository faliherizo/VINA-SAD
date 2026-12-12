# 05 — Bloquants ⛔ et points à vérifier

Chaque élément ci-dessous a été **vérifié**, et la preuve est indiquée. Rien n'est supposé. « Externe » signifie que
la levée dépend d'une action hors de ce dépôt : DNS, hébergeur, autre produit ou décision.

## Bloquants

| # | Bloquant | Preuve | Externe ? | Levée proposée | Vague |
|---|---|---|---|---|---|
| B-01 | **Mémoire insuffisante pour tout déployer.** Besoin ≈ 8,3 Gio, contre ≈ 4,7 Gio utilisables après la vague 0. | `free -m` : 3 112 disponibles, échange 4 083/4 095 ; somme des besoins dans 03 § 2 | ⛔ oui (hébergeur ou décision) | D-01 : VPS ≥ 16 Gio, un second VPS, ou report classé (03 § 3) | 3c, 3d, 5, 6 |
| B-02 | **`*.demo.sante` présent le 2026-12-12** (A 51.222.86.37 au serveur faisant autorité) ; reste `vinamedic`. — **DNS absents** : aucun nom sous `sante.vinaitsolution.com` hormis l'apex, pas de générique, pas de `vinamedic`. | `dig +short` (02 § 5) | ⛔ oui (zone OVH, utilisateur) | Créer `*.demo.sante.vinaitsolution.com A 51.222.86.37` ou quatre noms explicites, plus `vinamedic.vinaitsolution.com A 51.222.86.37` | 2, 5 |
| B-03 | **Pas de SPA du portail.** `vhp-front` ne livre que des bibliothèques et une `demo/` sur `serveur-fictif.ts`. Le BFF renvoie vers `index.html` (`plateforme-bff`, ligne 34 du contrôleur SPA) sans aucune ressource statique. | `ls vhp-front/packages vhp-front/demo` ; `plateforme-bff/src/main/resources` sans `static/` | ⛔ oui (dépôts `vhp-front` et `vhp-plateforme`) | Story « portail minimal » : la `demo/` branchée sur `@vhp/acces` réel et servie par le BFF. D'ici là, e2e par `/bff/**` (06) | 2, e2e |
| B-04 | **`plateforme-client` inutilisable dans Télésoin.** Il est compilé en `release 25` et dépend de Spring Boot 4.1 ; `telesoin-api` tourne en Java 21 et Spring Boot 3.5.16. | `vhp-plateforme/pom.xml` (`maven.compiler.release` 25) ; `telesoin-api/Dockerfile` (`temurin-21`) | non (ce dépôt) | Adaptateur HTTP Télésoin du contrat `/api/v1/service/**` (ADR-0241 § 7, G-1) | 4 |
| B-05 | **Télésoin ne sait rien de VHP** : ni manifeste SAD, ni correspondance tenant ↔ établissement, ni lecture des activations. | Aucune occurrence de `plateforme-client`, `vhp.plateforme` ni `modules.json` VHP dans `telesoin/` | non (ce dépôt) | Story Télésoin, écarts G-1 à G-5 | 4 |
| B-06 | **MFA et `amr` absents du royaume `vhp`.** Télésoin refuse un jeton sans `mfa` (ADR-0235) et la console l'exige (VHP-ADR-022). Le royaume de développement n'a ni parcours ni mappeur AMR. | `vhp-deploiement/dev/keycloak/vhp-realm.json` : aucun `browserFlow`, aucun `authenticationFlows` | non | Reprendre le parcours `navigateur-telesoin` des royaumes `telesoin-sq-*` dans `vhp-realm-ovh.json` | 1 ou 2 |
| B-07 | **VinaMedic n'a pas de palier OVH** : un seul compose de développement (profil `local`, secrets publics), ni nom ni certificat ; Keycloak 26.8.2 avec `/oidc`. | `ls ~/project/VinaMedic` ; `docker-compose.yml`, lignes 54 à 80 | ⛔ oui (dépôt VinaMedic) | Écrire le palier dans le dépôt VinaMedic, à partir de l'ébauche `docker-compose.vague-5-vinamedic.yml` | 5 |
| B-08 | **PCI, GePS et VinaMedic ne parlent pas à la plateforme.** Aucun manifeste publié, donc aucune tuile dans `moi/modules`. PCI a son propre Keycloak et GePS son propre JWT : pas de SSO avec le portail. | Aucun `plateforme-client` dans `vina-si-pinf`, `urgences-sante` ni `VinaMedic` | ⛔ oui (autres produits) | Phase A : redirections `/pci/` et `/geps/` (vague 2). Intégration réelle : une story par produit | 5 |
| B-09 | **Pas de droit de publication dans un registre.** Le jeton `gh` n'a pas `write:packages` ; `~/.docker/config.json` de l'hôte n'a pas d'entrée `ghcr.io`. | `gh auth status` ; `grep ghcr ~/.docker/config.json` (vide) | non (contourné) | `docker save \| gzip \| ssh … docker load` (D-07). Sinon, `gh auth refresh -s write:packages` par l'utilisateur | 1 à 6 |
| B-10 | **`sante.vinaitsolution.com` est pris par Transport santé**, et non par la vitrine comme le supposait la demande. | Titre servi : « VINA Santé — Transport des usagers » ; `proxy_pass http://vinasante-frontend:80` (prod.conf, lignes 324 et 335) | ⛔ décision | D-06 : vitrine sur `sante.`, Transport sur `transport.` (déjà au DNS et au certificat) | 6 |
| B-11 | **Levé le 2026-12-12** pour `vina_roundcube` et `vina_roundcube_postgres` (`restart=no`) ; sans objet pour vina-cms, gardé. — **Les conteneurs « always » reviennent après un redémarrage** (`vina_cms_backend`, `vina_cms_postgres`, `vina_roundcube`, `vina_roundcube_postgres`). Un `docker stop` seul ne tient pas au prochain redémarrage de l'hôte. | `docker inspect … RestartPolicy` | ⛔ décision | D-02 : `docker update --restart=no` (réversible) | 0 |
| B-12 | **Sans objet** : vina-cms est gardé (décision du 2026-12-12). — **Arrêter `vina_cms_backend` coupe l'API et l'administration du site de l'entreprise** (`vinaitsolution.com/api`, `admin.`, `api.`). | `prod.conf`, lignes 39, 114 et 154 | ⛔ décision | D-13 : confirmer, ou garder ce seul conteneur (530 Mio et 329 échangés) | 0 |
| B-14 | **Aucune portée de service `vhp.plateforme.*` dans le royaume `vhp`** (ni dans celui de développement). plateforme-api exige par `@ReserveService` `vhp.plateforme.resolution`, `.activations`, `.acces`, `.sel`, `.manifeste`, `.parametres` ou `.referentiels` (`PorteesService`) ; un jeton client credentials valide de `vhp-portail-bff` ou `vhp-absences-api` est refusé. | 2026-12-12 : `GET /api/v1/service/locataires/actifs` → 403 « portée de service manquante : vhp.plateforme.resolution » | non (ce dépôt et `vhp-deploiement`) | Ajouter au royaume une portée de client par valeur de `PorteesService`, puis l'attribuer à chaque client de service selon son besoin (moindre privilège : `resolution` au portail, `manifeste` et `activations` aux modules, `sel` aux seuls services qui chiffrent) | 2, 3, 4 |
| B-13 | **Levé le 2026-12-12 (vague 0).** **Amonts nginx écrits en dur vers les conteneurs arrêtés.** Le premier rechargement échouerait, et un redémarrage de `vina_nginx` couperait tous les sites. | `grep -n "proxy_pass http://[a-z]" prod.conf` (02 § 3) | non | `editer-prod-conf-en-place.sh variabiliser`, **avant** tout arrêt, vérifié sur une copie locale (9 amonts) | 0 |

## Dépendances Azure : vérifiées, non bloquantes sur OVH

| Dépendance | Où | Sur OVH |
|---|---|---|
| `azure-identity` | images `*-migration` (portée runtime), POM des API | Inutilisée : authentification SQL (`LIQUIBASE_COMMAND_USERNAME`/`PASSWORD`, `SPRING_DATASOURCE_USERNAME`/`PASSWORD`) |
| `azure-storage-blob` | `document-api` | Azurite avec clé partagée : `ConfigurationDocument.java`, lignes 59 à 62, l'accepte |
| Event Hubs | `vhp-evenements` | Protocole Kafka natif (`kafka-clients`) : Kafka 4.1 en clair sur réseau interne |
| Key Vault (CSI) | Helm `keyVault.objets` | Configtree sur `/mnt/secrets` : mêmes noms de fichiers |
| Application Insights (`appinsights-connexion`) | Flux `plateforme.yaml` | Aucune dépendance de code trouvée (`grep` dans `vhp-socle` et `vhp-plateforme`) : fichier non fourni |
| Entra (identité de charge de travail) | Helm, Flux | Sans objet |

## Points à vérifier pendant les vagues (non bloquants a priori)

| # | Point | Où le vérifier |
|---|---|---|
| V-01 | L'adresse source d'un client IPv6 externe ne doit pas paraître interne au relais `plateforme-api.demo.sante` : attendu 403 avec `curl -6` | vague 2 |
| V-02 | `VHP_PATIENT_INTEGRATION_URL` et `VHP_NOTIFICATION_POUSSEE_URL` en `http://` interne : si leurs clients exigent HTTPS comme `plateforme-client`, passer par le relais TLS (alias de `vina_nginx`) | vagues 3 et 6 |
| V-03 | **Vérifié le 2026-12-12** : 757 Mio après sql-init et la migration de la plateforme. — `MSSQL_MEMORY_LIMIT_MB=2048` sous une limite de 2 304 Mio : SQL Server démarre et reste sous la limite pendant `sql-init` et les migrations | vague 1 |
| V-04 | **Vérifié le 2026-12-12** : import accepté par Keycloak 26.3. Les mappeurs d'audience ont dû perdre `included.client.audience` (07 § 2). — Royaume dérivé du développement, importé dans Keycloak 26.3 (organisations, portée `organization`) | vague 1 |
| V-05 | **Vérifié le 2026-12-12** : `kcadm` ne sait pas envoyer le formulaire multipart ; le script passe par l'API d'administration depuis l'hôte, et Keycloak 26.3 accepte « Public Key PEM ». — L'envoi de la clé publique PEM du BFF (`upload-certificate`, `keystoreFormat="Public Key PEM"`) est accepté par Keycloak 26.3 ; sinon, la poser à la console d'administration | vague 1 |
| V-06 | `telesoin-clamav-1` et `freelance-clamav` sont `unhealthy`, de même que `vinasante-frontend` et `assnat-cms` : c'est antérieur à US-639, à signaler sans le corriger ici | — |
| V-07 | La limite de `vinasign-keycloak` portée à 1 024 Mio par `docker update` se perd si VinaSign recrée le conteneur : à reporter dans son compose (dépôt VinaSign) | vague 1 |
| V-08 | Après une recréation par le compose `vina-cms`, `vina_nginx` perd ses `docker network connect`, comme aujourd'hui pour PCI et Télésoin | toutes |
