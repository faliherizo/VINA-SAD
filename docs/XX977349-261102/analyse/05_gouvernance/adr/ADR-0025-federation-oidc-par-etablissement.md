# ADR-0025 — Fédération OpenID Connect par établissement, comptes locaux limités, sessions encadrées

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : devis XX977349, grille « Conformité TI », section 18 « Identités et accès » —
  18.1 à 18.14 (tous obligatoires); `10_exigences_du_devis.md` lots logiciels 1 et 2
- **Remplace** : la fédération « unique, par propriétés » (`FederationOidc` d'origine,
  `telesoin.federation.*` sauf `retour`)
- **Question ouverte** : QR-29 (quel service institutionnel : Entra ID de Santé Québec, SAG, autre;
  OIDC ou SAML 2.0; SCIM disponible?)

## Contexte et problème

L'évaluation du devis (Partie B, section 18) a vérifié dans le code :

- l'adaptateur `FederationOidc` n'avait **jamais été éprouvé** contre un fournisseur; il **ne validait
  pas la signature** du jeton d'identité (charge utile décodée en Base64), n'avait **pas de PKCE**,
  demandait `openid profile email` alors qu'il n'utilisait que l'identifiant, et valait pour **toute
  la plateforme** (un seul fournisseur, déclaré par propriétés);
- la connexion par **mot de passe local** restait le mode normal, sans moyen de la limiter;
- désactiver une identité dans l'annuaire n'empêchait que la prochaine connexion fédérée : la session
  ouverte survivait, et le mot de passe local du même compte restait utilisable;
- le second facteur (TOTP) existait mais **n'était imposé à personne**;
- verrouillage figé dans le code (5 échecs, 15 min), aucune limitation de débit, inactivité = défaut
  du conteneur, aucune réauthentification pour les actions sensibles.

Le fournisseur de l'organisme n'est pas connu (QR-29). La solution doit donc reposer sur un
**standard** — OpenID Connect, flux du code d'autorisation avec PKCE — compatible avec Entra ID sans
dépendre d'un produit.

## Facteurs de décision

1. Chaque organisme contrôle l'authentification de **ses** utilisateurs (18.1) : un fournisseur par
   établissement, et un fournisseur ne peut attester que des comptes de son établissement.
2. Aucun jeton n'est cru sans **validation complète** (18.12) : signature (clefs publiées, rotation),
   émetteur, audience, échéance, nonce; PKCE contre l'interception du code.
3. **Minimisation** (18.2) : seul l'identifiant institutionnel circule par défaut.
4. Les comptes locaux deviennent l'**exception inventoriée** (18.3, 18.10), protégée par un second
   facteur imposé (18.5).
5. La désactivation dans l'annuaire **ferme l'accès sans intervention** (18.7).
6. Aucun secret en clair, ni dans le dépôt ni dans la base (18.10, 18.11).
7. Hexagonal : le domaine ne connaît ni HTTP, ni JOSE; l'horloge et l'aléa sont injectés.

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. OIDC « maison » sur nimbus-jose-jwt (retenue)** | Bibliothèque déjà présente, aucune dépendance nouvelle (mode hors ligne); fournisseur par établissement **en base**, administré à chaud; contrôle exact de chaque vérification et de l'horloge (essais déterministes) | Code de validation à maintenir (≈ 150 lignes, couvertes par des essais contre un fournisseur simulé réel) |
| B. `spring-boot-starter-oauth2-client` | Flux standard éprouvé | Dépendance absente du dépôt Maven hors ligne; `ClientRegistrationRepository` pensé pour une configuration de démarrage, non pour un fournisseur par locataire modifiable à chaud; s'insère dans la chaîne de sécurité et en déplacerait la session |
| C. `oauth2-oidc-sdk` (Nimbus) | Validateur d'ID token complet | Dépendance nouvelle; horloge non injectable simplement |
| D. SAML 2.0 | Courant dans le réseau | Hors périmètre de ce lot (QR-29); OIDC couvre Entra ID |
| E. Garder un fournisseur unique par propriétés | Simple | Contraire à 18.1 (contrôle par l'organisme), redémarrage à chaque changement |

## Décision

### Fédération (18.1, 18.2, 18.12)

- **Domaine** (`domain/identite`) : `ConfigurationDeFederation` (un par établissement : émetteur
  HTTPS, client, `ReferenceDeSecret`, revendication de l'identifiant, portées supplémentaires
  **refusées sans référence d'approbation de l'organisme**, MFA exigée du fournisseur, actif),
  `DemandeDeFederation` (état, nonce, vérificateur PKCE ≥ 43 car., invite, 10 min de validité,
  comparaison d'état en temps constant), `IdentiteAttestee` (identifiant, `auth_time`, MFA),
  `AttestationRefusee` (motif typé, pour le journal seulement), ports `ProtocoleDeFederation`,
  `DepotConfigurationsDeFederation`, `CoffreDeSecrets`.
- **Application** : `SeConnecterParFederation` — offres (un bouton par établissement actif), départ,
  retour, réauthentification. Aucun compte n'est créé; le compte doit appartenir **à
  l'établissement du fournisseur**; un compte désactivé ou verrouillé reste fermé; les rôles
  viennent du compte, jamais du jeton. `ConfigurerLaFederation` (exploitation seulement, journalisé
  `ADMINISTRER_LA_FEDERATION` et versé à l'établissement visé).
- **Infrastructure** : `FederationOidc` (code d'autorisation, `code_challenge_method=S256`,
  `client_secret_post` + `code_verifier`), `MetadonneesOidc` (découverte — l'émetteur déclaré doit
  être celui configuré —, adresses HTTPS seulement hors boucle locale, JWKS en cache **1 h**, relecture
  sur clef inconnue **au plus toutes les 30 s** : rotation sans amplification),
  `ValidationDuJetonDIdentite` (algorithmes asymétriques seulement — ni `none` ni HMAC —, signature,
  `iss`, `aud` + `azp` si audience multiple, `exp`/`iat`/`nbf` à ±60 s, `nonce`, revendication de
  l'identifiant, `amr` contient `mfa`). Horloge injectée partout.
- **Minimisation** : portée `openid` seule par défaut; seule la revendication configurée est lue.
  Entra ID : `preferred_username` (UPN) ou `oid` selon la correspondance avec l'identifiant de
  connexion des comptes.
- **Persistance** : Liquibase **072** — `federation_etablissement` (contrainte : la référence de
  secret commence par `env:`; portées supplémentaires ⇒ approbation non nulle).

### Secrets (18.10, 18.11)

Le secret du client n'est **jamais** saisi, conservé ni rendu : la base ne porte que
`env:NOM_DE_VARIABLE` (forme fermée, un secret collé est refusé), l'orchestrateur l'injecte depuis
le coffre de l'exploitant (Key Vault / Kubernetes Secret), `CoffreParVariablesDEnvironnement` le
lit. L'écran d'exploitation dit seulement si le secret est **fourni au processus**. Un coffre
interrogé directement serait une autre implantation du port `CoffreDeSecrets`.

### Comptes locaux limités, second facteur imposé (18.1, 18.3, 18.5, 18.6, 18.10)

- Paramètre daté par établissement (module `identite`) `connexionInstitutionnelleObligatoire` :
  activé, le mot de passe local est refusé au **personnel de l'établissement** (intervenant,
  inscription, pilotage, parc, extraction, administration) — après un mot de passe juste
  seulement, pour ne pas révéler l'existence du compte. L'usager, le proche aidant, le personnel de
  milieu de vie (hors annuaire) et le super-administrateur (exploitant) n'y sont pas soumis.
- Exception : **accès local autorisé** (`AccesLocalAutorise`, Liquibase 072 `acces_local_autorise`) —
  motif fermé (URGENCE, EXPLOITATION, CONTINUITE), justification écrite, auteur, **revue au plus
  dans l'année**; échu, il ne dispense plus de rien. Tenu par l'exploitation, journalisé
  `ADMINISTRER_LES_ACCES_LOCAUX`.
- Second facteur **imposé** aux comptes `ROLE_TS_ADMINISTRATION`, `ROLE_TS_SUPER_ADMIN` et aux accès
  locaux autorisés. Sans facteur actif, la session ouverte ne sert qu'à l'enrôler
  (`FiltreProtectionDesActions` refuse tout le reste, code `second-facteur-a-enroler`; écran
  `/second-facteur-requis`). Un compte privilégié ne peut pas retirer lui-même son facteur. Une
  MFA **attestée par le fournisseur** (`amr` = `mfa`) exigée par l'établissement en tient lieu (18.4).
- Le profil `dev`/`test-postgres` lève l'imposition (`telesoin.securite.second-facteur-impose=false`)
  pour les comptes de démonstration; **le profil `prod` refuse de démarrer** ainsi.

### Sessions : désactivation propagée, inactivité, réauthentification (18.7, 18.9, 18.14)

- À l'ouverture, `EtablirLaSessionHttp` inscrit dans la session son **cadre** : inactivité,
  fenêtre de réauthentification, instant de la dernière preuve d'identité, et pour une session
  institutionnelle l'**échéance de revalidation** (`revalidationInstitutionnelleMinutes`, 15 min à
  12 h, défaut 4 h) et l'établissement du fournisseur.
- `FiltreDureeDeSession` : inactivité dépassée ⇒ 401 `inactivite`; échéance institutionnelle
  atteinte ⇒ 401 `revalidation` + établissement. L'interface repart d'elle-même chez le fournisseur :
  s'il tient sa propre session, le retour est immédiat; **s'il a désactivé l'identité, il refuse, et
  l'accès est fermé sans intervention** (18.7). Le mot de passe local du même compte est refusé tant
  que la connexion institutionnelle est obligatoire. Les requêtes d'arrière-plan
  (`X-Telesoin-Arriere-Plan`) ne comptent pas comme activité.
- `FiltreProtectionDesActions` + `ActionsSensibles` : toute **modification** sous
  `/api/administration/**` et `/api/exploitation/**` (console d'administration, destructions, fin de
  contrat, fournisseur d'identités) et toute **sortie de données** (export de l'établissement,
  paquet de fin de contrat, journal, extractions, rapports CSV) exigent une preuve d'identité de
  moins de `reauthentificationApresMinutes` (1 à 60 min, défaut 15) ⇒ sinon 403
  `reauthentification-exigee`. Réauthentification : `POST /api/session/reauthentification` (mot de
  passe + code TOTP s'il est actif, échecs comptés au verrouillage) ou, pour une session
  institutionnelle, `GET /api/session/federation/depart?invite=reauthentification` (`prompt=login`,
  `max_age=0`, même compte exigé, `auth_time` antérieur à la demande refusé). L'interface ouvre la
  boîte « Confirmez votre identité » et **rejoue l'action**.
- Verrouillage par établissement : `verrouillageApresEchecs` (3 à 10, défaut 5),
  `verrouillageDureeMinutes` (5 à 1440, défaut 15); `sessionInactiviteMinutes` (5 à 480, défaut 30).
  Le délai du conteneur passe à 8 h, borne haute.
- **Limitation de débit** (`FreinDesTentatives`) sur `POST /api/session`, la seconde étape, la
  réauthentification et les adresses de fédération : par **adresse** (30 / 5 min) contre la
  pulvérisation et le bourrage, par **identifiant** (10 / 15 min) contre la force brute; 429 +
  `Retry-After`. Seuils de plateforme (avant l'authentification, l'établissement n'est pas connu).
- **Journal** (18.13) : chaque ouverture, refus (motif technique au journal de sécurité
  `telesoin.securite.authentification`, jamais à l'écran) et réauthentification devient une entrée
  `OUVRIR_SESSION` de l'établissement; les refus nourrissent la détection des refus répétés.

> **Complété par ADR-0249 (US-629, 2026-12-13).** Pour Microsoft Entra ID : authentification du client par certificat
> (`private_key_jwt`) au choix de l'établissement, `tid` vérifié et `tid`/`oid` conservés sur la liaison, groupes qui
> proposent un rôle à la première connexion seulement. Les rôles ne viennent toujours jamais du jeton : une
> proposition n'attribue rien tant que l'administration ne l'a pas confirmée.

## Conséquences

### Positives

- Le protocole est **éprouvé** contre un fournisseur simulé réel (serveur HTTP, découverte, JWKS,
  jetons RS256, PKCE vérifié) : `FederationOidcTest` (signature étrangère, émetteur, audience,
  `azp`, expiré, prématuré, nonce rejoué, code rejoué, PKCE faux, rotation et relecture bornée,
  découverte substituée), `ReponsesAnormalesDuFournisseurTest` (HS256, clef symétrique ou d'une autre
  famille, documents illisibles), et de bout en bout sur PostgreSQL réel
  (`ReglesDAuthentificationSurPostgresTest`).
- Configuration par établissement à chaud, sans redémarrage; secret jamais en base.
- Toutes les durées et seuils sont des **paramètres datés** (DYN-05), sans code.

### Négatives et limites connues (à faire valider)

- **Aucun essai contre un fournisseur réel de l'organisme** (Entra ID / SAG) : il demande un
  locataire et l'inscription de l'adresse de retour (`TELESOIN_FEDERATION_RETOUR`). Le protocole est
  standard et le simulateur se comporte comme Keycloak/Entra; l'essai réel reste une étape de
  recette (QR-29).
- **Désactivation : délai borné, non immédiat.** Sans SCIM ni déconnexion par canal arrière, une
  identité désactivée dans l'annuaire garde sa session jusqu'à la prochaine revalidation (au plus le
  délai fixé, 15 min au plus court). Il faudrait, pour l'immédiateté : **SCIM 2.0** (`PATCH
  /Users/{id}` `active=false` ⇒ `CompteUtilisateur.desactiver()`, que `FiltreSessionEnVigueur`
  applique déjà à la requête suivante) ou l'**OIDC Back-Channel Logout** (jeton `logout_token` signé,
  `sid`/`sub` ⇒ invalidation des sessions correspondantes, ce qui demande un registre des sessions
  par compte). Entra ID offre le provisionnement SCIM; à décider avec QR-29.
- **SAML 2.0 non pris en charge** (QR-29); l'authentification du client par certificat
  (`private_key_jwt`) non plus — à ajouter si l'organisme refuse le secret.
- **Correspondance d'identité** : la revendication configurée est rapprochée de l'identifiant de
  connexion du compte. Si l'organisme impose `oid` (immuable), les comptes devront porter cet
  identifiant (ou une colonne d'identifiant institutionnel dédiée, non faite). **Repris par ADR-0158** : le couple
  `iss` + `sub` est lié au compte à la première connexion (Liquibase 202) et fait foi ensuite; la revendication
  configurée ne sert plus qu'au premier rattachement.
- **Limitation de débit en mémoire de l'instance** : derrière N instances, la limite effective est
  multipliée par N au pire; le verrouillage par compte (en base) reste commun. Un compteur partagé
  (Redis, table) est une autre implantation du port `CompteurDeTentatives`.
- **Choix d'établissement à l'écran** : la liste des fournisseurs actifs est publique (libellés
  seulement). Une découverte par domaine (« saisissez votre courriel ») éviterait de l'exposer.
- **Seconde approbation (18.10)** des accès d'urgence : relève de la procédure PAM, non du logiciel.
- **Mobile** (application de l'usager, Expo) : la connexion institutionnelle n'y est **pas** offerte.
  Les usagers et proches n'ont pas d'identité institutionnelle (ils ne sont pas soumis à la
  connexion obligatoire); `expo-auth-session` et `expo-web-browser` ne sont pas dans les
  dépendances et le dépôt npm est hors ligne. Pour un usage du personnel sur mobile, il faudrait :
  ajouter `expo-auth-session` + `expo-web-browser`, déclarer un schéma d'URL (`telesoin://`) et une
  adresse de retour applicative chez le fournisseur, un point `/api/session/federation/retour-mobile`
  qui échange le code côté serveur (le PKCE restant au serveur, comme pour le navigateur) puis rend la
  main à l'application avec le témoin de session — à concevoir.
- La détection « verrouillage de compte » (`SourceDesSignauxJpa`) date toujours le début du verrou
  avec la durée par défaut; un établissement qui l'allonge voit l'occurrence décalée d'autant.

## Vérification

- `mvn -o clean verify` (porte JaCoCo agrégée et par classe).
- Domaine : `FederationDomaineTest`, `PolitiqueDAuthentificationTest`, `CompteUtilisateurTest`.
- Application : `SeConnecterParFederationTest`, `ConnexionLocaleLimiteeTest`,
  `AdministrationDesIdentitesTest`.
- Infrastructure : `FederationOidcTest`, `ReponsesAnormalesDuFournisseurTest`,
  `EncadrementDeSessionTest`, `JournalDesAuthentificationsAuJournalTest`.
- Bout en bout serveur, PostgreSQL réel : `ReglesDAuthentificationSurPostgresTest`.
- Interface : `encadrement-de-session.spec.ts`, `connexion.spec.ts`,
  `dialogue-reauthentification.spec.ts`, `identites-etablissement.spec.ts`,
  `second-facteur-requis.spec.ts`; Playwright `connexion-federee.spec.ts`,
  `identites-et-acces.spec.ts` (axe-core dans chaque état), `mise-en-page.spec.ts`.
