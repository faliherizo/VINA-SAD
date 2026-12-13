# 16. Fédération d'identité OIDC — Entra ID

> Établi le 2026-11-27 (ADR-0158, qui complète ADR-0025) à partir du **code réel** de la branche `lot-oidc-entra`, et
> non de l'intention. Les affirmations renvoient à une classe, une table ou un essai. Ce qui exige un vrai locataire
> Entra ID de l'organisme est marqué ⛔ : aucun essai n'a été fait contre Entra ID à cette date.
>
> **Complété par ADR-0249 (US-629, 2026-12-13)** : certificat du client (`private_key_jwt`), `tid` vérifié, groupes qui
> proposent un rôle, essai de connexion, VINA Annuaire simulé. Les sections ci-dessous décrivent l'état de l'ADR-0158.
>
> Documents liés : ADR-0025 (fournisseur par établissement), ADR-0007 (rôles dynamiques et permissions), ADR-0158
> (identité stable `iss` + `sub`), `05_securite_donnees_interoperabilite.md`, `15_hebergement_de_production_azure.md`,
> `docs/deploiement/04-azure-aks.md` (§ fédération), `docs/deploiement/01-ovh-vps.md` (démonstration).

| Critère du Devis | Section |
|---|---|
| 18.1 Contrôle de l'authentification par l'organisme | §§ 3, 4, 9 |
| 18.2 Minimisation des attributs | §§ 3.4, 6 |
| 18.4, 18.5 MFA | § 7.5 |
| 18.7 Désactivation sans intervention | § 7.2 |
| 18.12 Protocoles reconnus, mécanismes sécurisés | §§ 2, 4 |

---

## 0. Réponses courtes

| Question | Réponse d'après le code |
|---|---|
| Où sont les **tenants** ? | Dans Télésoin : un tenant = un **établissement** (`etablissement`, Liquibase 028; `locataire`), inscrit par le super-administrateur. Chaque établissement déclare **son** fournisseur (`federation_etablissement`, une ligne par établissement). Côté Entra : un **locataire** (`tid`) par organisme, une inscription d'application par établissement. |
| Où sont les **utilisateurs** ? | Les deux : l'**identité** (mot de passe, MFA, activation) chez Entra; le **compte** Télésoin (`compte_utilisateur`) ouvert par l'administration de l'établissement. Aucun compte n'est créé à la connexion. |
| Où sont les **rôles et permissions** ? | **Dans Télésoin seulement** : `compte_role`, rôles d'établissement (`role_etablissement`, `role_permission`, `role_version`) et attributions datées (`attribution_role`), permissions déclarées par les modules (ADR-0007). |
| Quelle source **fait foi pour les rôles** ? | **Télésoin.** `ValidationDuJetonDIdentite` ne lit ni `roles` ni `wids`, et `groups` seulement si l'établissement l'a demandé avec l'approbation de l'organisme, pour **proposer** un rôle à la première connexion — l'administration confirme (ADR-0249); `IdentiteAttestee` n'a aucun champ de rôle; la session reçoit `compte.roles()` (`OuvrirUneSession`). Un rôle d'application Entra n'accorde rien — prouvé par `FederationOidcTest.revendicationsIgnorees` et `FederationEntraSurKeycloakTest.connexionEtRoles` (jeton portant `Telesoin.SuperAdmin`, session `ROLE_TS_INTERVENANT`). |
| Stocke-t-on le **rôle** ? | Oui, celui de Télésoin (tables ci-dessus). Jamais celui du jeton. |
| Stocke-t-on les **infos utilisateur** ? | Le **nom affiché** saisi par l'administration (`compte_utilisateur.nom_affichage`) — jamais le `name`, l'`email` ni le `given_name` du jeton (la portée `openid` seule est demandée). |
| Stocke-t-on l'**identifiant unique de l'OIDC** ? | **Oui, depuis ADR-0158** : `liaison_institutionnelle (etablissement, emetteur, sujet, compte, liee_a)`, soit **`iss` + `sub`**. Avant ADR-0158, rien n'était stocké et chaque connexion reposait sur `preferred_username` (écart corrigé, § 11). Depuis ADR-0249, `tid` et `oid` sont conservés sur la liaison **comme attributs**, jamais comme identifiant (§ 6.2). |
| Le courriel sert-il de clé ? | **Non, jamais** (§ 6.3). |

## 1. Composants

| Couche | Élément | Rôle |
|---|---|---|
| Domaine | `ConfigurationDeFederation` | un fournisseur par établissement : émetteur HTTPS (refus de `common`, `organizations`, `consumers`), client, `ReferenceDeSecret` (`env:NOM`), revendication de rattachement, portées (refusées sans approbation), MFA exigée, actif |
| Domaine | `DemandeDeFederation` | état, nonce, vérificateur PKCE (≥ 43 car.), 10 min de validité, comparaison d'état en temps constant |
| Domaine | `IdentiteAttestee`, `SujetInstitutionnel`, `LiaisonInstitutionnelle` | ce que le jeton atteste : revendication de rattachement, **sujet stable** (`iss` + `sub`), `auth_time`, MFA; et le lien sujet → compte |
| Application | `SeConnecterParFederation` | offres, départ, retour, réauthentification; liaison à la première connexion (ADR-0158) |
| Application | `ConfigurerLaFederation` | super-administrateur seulement, journalisé `ADMINISTRER_LA_FEDERATION` |
| Infrastructure | `FederationOidc`, `MetadonneesOidc`, `ValidationDuJetonDIdentite`, `GenerateurDEtatSecurise` | code d'autorisation + PKCE S256, découverte (émetteur confirmé), JWKS en cache 1 h avec relecture bornée, validation complète |
| Infrastructure | `DepotConfigurationsDeFederationJdbc`, `DepotLiaisonsInstitutionnellesJdbc` | tables `federation_etablissement` (072), `liaison_institutionnelle` (202) |
| Web | `FederationController` (`/api/session/federation`, `/depart`, `/retour`), `SessionController` (`/api/session`), `IdentitesDesEtablissementsController` (`/api/exploitation/etablissements/{code}/federation`) | adresses; le retour rend une redirection, jamais du JSON |
| Interface | écran de connexion (`connexion.ts`) ; Exploitation › Identités (`identites-etablissement.ts`) | boutons « Se connecter avec … »; saisie de la configuration |

## 2. Séquence : code d'autorisation + PKCE + state/nonce

```mermaid
sequenceDiagram
    autonumber
    actor P as Personne (navigateur)
    participant UI as Télésoin UI
    participant API as Télésoin API
    participant BD as PostgreSQL
    participant E as Entra ID (locataire de l'établissement)

    P->>UI: /connexion
    UI->>API: GET /api/session/federation
    API->>BD: federation_etablissement where active
    API-->>UI: [{etablissement, libelle}]
    P->>UI: « Se connecter avec <libellé> »
    UI->>API: GET /api/session/federation/depart?etablissement=SQ-CN
    API->>E: GET {iss}/.well-known/openid-configuration (cache 1 h; issuer déclaré == iss configuré)
    Note over API: état, nonce, vérificateur PKCE (aléa CSPRNG)<br/>retenus dans la session HTTP, 10 min
    API-->>UI: {adresse} (response_type=code, scope=openid, state, nonce,<br/>code_challenge=S256(vérificateur), redirect_uri)
    UI->>E: navigation de page entière vers /authorize
    P->>E: authentification (mot de passe, MFA, accès conditionnel — décidés par Entra)
    E-->>P: 302 redirect_uri?code&state
    P->>API: GET /api/session/federation/retour?code&state
    Note over API: demande retirée de la session (consommée, même en cas de refus)<br/>état comparé en temps constant, demande non échue
    API->>E: POST /token (code, code_verifier, client_id, client_secret, redirect_uri)
    E-->>API: id_token (+ access_token, ignoré)
    Note over API: alg asymétrique, signature JWKS, iss == émetteur, aud/azp,<br/>exp/iat/nbf ±60 s, nonce == demande, sub, revendication de rattachement, amr
    API->>BD: liaison_institutionnelle(etab, iss, sub) ?
    alt sujet déjà lié
        API->>BD: compte_utilisateur du lien (même établissement)
    else première connexion
        API->>BD: compte_utilisateur par preferred_username (même établissement)
        API->>BD: aucun AUTRE sujet lié à ce compte pour cet émetteur ?
        API->>BD: insert liaison_institutionnelle
    end
    API->>BD: compte actif, non verrouillé; établissement actif; journal OUVRIR_SESSION
    Note over API: session renouvelée (fixation), rôles = ceux du compte,<br/>échéance de revalidation institutionnelle
    API-->>P: 302 /connexion?federation=ok (ou refus, second-facteur)
    UI->>API: GET /api/session
    API-->>UI: identifiant, nomAffichage, rôles, permissions, etablissementFederation
```

Le motif d'un refus va au journal de sécurité (`telesoin.securite.authentification`) et à `journal_utilisation`; l'écran
ne reçoit que `federation=refus` (rien dans l'adresse ne dit pourquoi).

## 3. Côté Entra ID : ce qu'il doit y avoir

### 3.1 Inscription d'application : une par établissement, **locataire unique**

- **Une inscription par établissement** (ou par organisme si plusieurs établissements partagent un locataire : chaque
  établissement Télésoin référence alors la même inscription, avec son propre secret). Type de compte :
  **« Comptes dans cet annuaire organisationnel uniquement »** (single tenant).
- **Jamais multi-locataire** : Télésoin refuse comme émetteur `…/common/…`, `…/organizations/…` et `…/consumers/…`
  (`ConfigurationDeFederation`, ADR-0158), et la découverte de ces autorités déclare un émetteur à gabarit
  (`…/{tenantid}/v2.0`) que la comparaison exacte refuserait de toute façon. Un établissement ne peut donc pas accepter
  les comptes d'un autre locataire, et c'est voulu (18.1).
- **Émetteur à saisir dans Télésoin** : `https://login.microsoftonline.com/<tid>/v2.0` — exactement l'`issuer` du
  document `https://login.microsoftonline.com/<tid>/v2.0/.well-known/openid-configuration`. L'émetteur v1
  (`https://sts.windows.net/<tid>/`) n'est pas celui des jetons d'identité du point v2.0 : il serait refusé
  (`EMETTEUR_ERRONE` / `DECOUVERTE_INVALIDE`). Le réglage `accessTokenAcceptedVersion` du manifeste ne concerne que les
  jetons d'accès émis *pour* l'application; il est sans effet ici.

### 3.2 URI de redirection

- Plateforme **« Web »** (et non « Application monopage ») : l'échange du code se fait côté serveur, avec secret.
- URI **exacte**, celle de `TELESOIN_FEDERATION_RETOUR` :
  - production : `https://<hôte public>/api/session/federation/retour`;
  - démonstration OVH : `https://<hôte de démonstration>/api/session/federation/retour`;
  - poste de développement : `http://localhost:4310/api/session/federation/retour` (Entra admet `http://localhost`).
- Aucun canal de déconnexion frontal n'est à renseigner : Télésoin n'en expose pas (§ 7.3).

### 3.3 Secret ou certificat

- **Secret client** : seul mode pris en charge (`client_secret_post`, `FederationOidc`). Durée maximale conseillée :
  12 mois; le secret va au **Key Vault**, jamais dans Télésoin (§ 4.2). Rotation : créer le nouveau secret dans Entra,
  le déposer au Key Vault sous le même nom, redémarrer les pods de l'API (la variable d'environnement est lue au
  démarrage du processus), puis supprimer l'ancien secret dans Entra.
- **Certificat** (`private_key_jwt`) : **non pris en charge** — écart connu (ADR-0025), à ajouter si l'organisme
  refuse les secrets.

### 3.4 Revendications : ce qu'Entra émet, ce que Télésoin lit

| Revendication (jeton d'identité v2.0) | Émise par Entra | Lue par Télésoin | Usage |
|---|---|---|---|
| `iss` | toujours | **oui** | égalité exacte avec l'émetteur configuré; moitié de l'identité stable |
| `sub` | toujours — **par application** (une même personne a un `sub` différent dans deux inscriptions) | **oui** | autre moitié de l'identité stable (`liaison_institutionnelle.sujet`) |
| `aud`, `azp` | toujours | **oui** | doit être l'identifiant d'application configuré |
| `exp`, `iat`, `nbf` | toujours | **oui** | ±60 s |
| `nonce` | si demandé (Télésoin le demande toujours) | **oui** | égalité avec la demande |
| `preferred_username` | toujours en v2.0 (l'UPN, ou l'adresse de connexion d'un invité) — **modifiable** | **oui**, à la première connexion seulement | retrouver le compte Télésoin à lier |
| `auth_time` | si `max_age` ou `prompt=login` | oui, s'il est là | fraîcheur de la réauthentification (18.9) |
| `amr` | voir § 7.5 (⛔ à vérifier sur le locataire) | oui, seulement si « MFA exigée » | MFA attestée |
| `oid` | toujours (portée `openid`) | **non** | immuable dans le locataire; voir § 6.2 |
| `tid` | toujours | **non** (porté par `iss`) | le locataire est fixé par l'émetteur à locataire unique |
| `ver` | `2.0` | non | — |
| `email`, `name` | seulement avec les portées `email`/`profile` | **non** | jamais demandées par défaut (18.2); une portée de plus exige la référence d'approbation de l'organisme |
| `roles` (rôles d'application) | si l'utilisateur ou son groupe a un rôle d'application affecté | **non** | ignorés (§ 5) |
| `groups`, `wids` | si configurés dans « Configuration du jeton » | **non** | ne pas les configurer (dépassement à 200 groupes, minimisation) |

Rien n'est à ajouter dans « Configuration du jeton » ni dans « Revendications facultatives ». Les permissions d'API
se limitent à **`openid`** (délégation); « User.Read », ajoutée d'office par le portail, peut être retirée : Télésoin
n'appelle pas Microsoft Graph.

### 3.5 Rôles d'application vs groupes

Télésoin **n'en lit aucun**. S'ils servent, c'est **côté Entra**, pour décider *qui peut se connecter* :

- **Application d'entreprise › Propriétés › « Affectation requise ? » = Oui**, puis affecter les utilisateurs ou
  groupes du personnel autorisé. C'est le contrôle d'entrée recommandé : un stagiaire ou un compte de service non
  affecté est refusé par Entra (`AADSTS50105`) avant d'atteindre Télésoin. Télésoin le refuse de toute façon s'il n'a
  pas de compte (`SeConnecterParFederation` : « aucun compte de l'établissement pour cette identité »).
- Les habilitations (intervenant, pilotage, administration…) se donnent **dans Télésoin**, par l'administration de
  l'établissement (ADR-0007). Les rôles d'application Entra ne leur correspondent pas, et une correspondance
  automatique n'est **pas** implantée (choix d'ADR-0007, option 4 écartée; § 11).

### 3.6 Consentement administrateur

La seule permission (`openid`) se consent pour le locataire : **« Accorder un consentement d'administrateur pour
<locataire> »**. Sans lui, chaque personne verrait une demande de consentement à sa première connexion, ou serait
bloquée si le consentement des utilisateurs est désactivé (cas courant dans le réseau).

### 3.7 Comptes invités (B2B)

Un invité s'authentifie chez son propre fournisseur, mais le jeton est émis par **le locataire de l'établissement**
(même `iss`, `tid` du locataire hôte, `sub`/`oid` propres au locataire hôte) et `preferred_username` porte son adresse
de connexion d'origine. Télésoin le traite comme les autres : il n'entre que si l'administration lui a ouvert un compte
dont l'identifiant est cette adresse (en minuscules), et le lien se fait ensuite sur `sub`. Pour refuser les invités :
« Affectation requise » sans les affecter, ou une stratégie d'accès conditionnel. ⛔ Le comportement exact de
`preferred_username` pour un invité est à vérifier sur le locataire de l'organisme.

## 4. Côté Télésoin : par établissement

### 4.1 Écran Exploitation › Identités (super-administrateur seulement)

| Champ | Valeur pour Entra ID | Contrôle |
|---|---|---|
| Libellé | « Entra ID du CIUSSS … » (affiché sur le bouton) | 1 à 80 caractères |
| Émetteur | `https://login.microsoftonline.com/<tid>/v2.0` | absolu, HTTPS (HTTP seulement sur la boucle locale), ni requête ni fragment, pas d'autorité multi-locataire |
| Identifiant de client | l'« ID d'application (client) » | obligatoire, ≤ 255 |
| Référence du secret | `env:OIDC_<CODE>` | forme `env:[A-Z0-9_]+` (domaine et contrainte `ck_federation_reference_secret`) — **jamais** le secret |
| Revendication de l'identifiant | `preferred_username` (défaut) | nom simple; ne sert qu'à la **première** connexion (ADR-0158) |
| Portées en plus d'`openid` | vide | une portée exige la référence de l'approbation de l'organisme (18.2) |
| Exiger la MFA du fournisseur | non par défaut — voir § 7.5 | si oui, tout jeton sans `amr` contenant `mfa` est refusé |
| Offrir ce fournisseur | oui | bouton à l'écran de connexion |

`PUT /api/exploitation/etablissements/{code}/federation` (OpenAPI inchangée), journalisé `ADMINISTRER_LA_FEDERATION`
dans le journal de l'établissement visé.

### 4.2 Secret au coffre

La base ne porte que `env:NOM`. L'API lit la variable (`CoffreParVariablesDEnvironnement`); en production, elle vient
du **Key Vault** par le pilote Secrets Store CSI (`docs/deploiement/04-azure-aks.md`, § fédération); en démonstration
OVH, du fichier `.env` du serveur (`docs/deploiement/01-ovh-vps.md`). L'écran dit seulement « secret fourni au
processus : oui/non ».

### 4.3 Paramètres de session (par établissement, datés)

`sessionInactiviteMinutes` (5–480, défaut 30), `reauthentificationApresMinutes` (1–60, défaut 15),
`revalidationInstitutionnelleMinutes` (15–720, défaut 240), `connexionInstitutionnelleObligatoire` (défaut faux).

## 5. Où vivent tenants, utilisateurs, rôles, permissions — et qui fait foi

| Objet | Lieu | Géré par | Source qui fait foi |
|---|---|---|---|
| Locataire Entra | Entra ID (`tid`) | DSI de l'organisme | Entra |
| Établissement (tenant Télésoin) | `etablissement`, `locataire` | super-administrateur (exploitation) | Télésoin |
| Fournisseur de l'établissement | `federation_etablissement` | super-administrateur | Télésoin |
| Identité (authentification, mot de passe, MFA, activation) | Entra ID | DSI de l'organisme | **Entra** |
| Compte d'accès (identifiant de connexion, nom affiché, activation locale, verrouillage) | `compte_utilisateur` | administration de l'établissement | **Télésoin** |
| Lien identité ↔ compte | `liaison_institutionnelle` | automatique, à la première connexion | **Télésoin**, à partir de `iss` + `sub` d'Entra |
| Rôles du compte | `compte_role`; rôles d'établissement `role_etablissement`/`role_permission`/`role_version`; attributions datées `attribution_role` (+ mouvements) | administration de l'établissement (ADR-0007) | **Télésoin, exclusivement** |
| Permissions | déclarées par les modules (`CatalogueDesPermissions`), composées en rôles | éditeur (modules) + établissement (rôles) | Télésoin |
| Rôles d'application / groupes Entra | Entra | DSI | **ignorés** par Télésoin (servent seulement à l'« affectation requise ») |

Règle, constatée dans le code : **Entra dit *qui* est la personne; Télésoin dit *ce qu'elle peut faire*.** Un compte
désactivé dans Télésoin reste fermé même si Entra l'authentifie; une identité désactivée dans Entra ne peut plus
revalider sa session (§ 7.2).

## 6. Ce qui est stocké, et ce qui ne l'est jamais

### 6.1 Stocké

| Table | Colonnes liées à l'identité | Origine |
|---|---|---|
| `federation_etablissement` | émetteur, identifiant de client, **référence** du secret, revendication, portées, approbation, MFA exigée, actif, auteur | saisie d'exploitation |
| `liaison_institutionnelle` (202) | établissement, **émetteur (`iss`)**, **sujet (`sub`)**, compte, `liee_a`, `retiree_par`/`retiree_le` | première connexion; index uniques partiels : un sujet → un compte, un compte → un sujet par émetteur; table cloisonnée (RLS, ADR-0090) |
| `compte_utilisateur`, `compte_role`, `attribution_role` | identifiant de connexion (= UPN en minuscules pour le personnel fédéré), nom affiché, rôles | administration de l'établissement |
| `journal_utilisation` | `OUVRIR_SESSION` réussi/refusé, compte (ou « fournisseur-d-identites »), motif technique | chaque tentative |
| Session HTTP (magasin de sessions, ADR-0049) | le temps de l'aller-retour : état, nonce, vérificateur PKCE (≤ 10 min, retirés au retour); ensuite : compte, établissement, rôles du compte, cadre de session | — |

### 6.2 Pourquoi `iss` + `sub`, et non `tid` + `oid`

- `iss` + `sub` est la **seule** paire que la spécification garantit stable et unique (OpenID Connect Core 1.0,
  § 5.7), pour **tout** fournisseur : Entra ID, Keycloak, SAG ou autre (QR-29). Pour Entra à locataire unique, `iss`
  contient déjà le `tid` : `iss` + `sub` ≡ `tid` + (personne, application).
- `oid` est propre à Microsoft. Il a l'avantage d'être le même d'une application à l'autre du locataire, alors que le
  `sub` d'Entra est **propre à l'inscription d'application** : **changer d'inscription d'application change tous les
  `sub`**. Conséquence à connaître : si un établissement remplace son inscription, il faut dissocier ses liaisons
  (§ 9.4) — sans quoi la règle « un compte, un sujet par émetteur » refuse les nouveaux `sub` comme une réattribution.
- La paire est comparée **telle quelle** (casse comprise); seul l'identifiant de rattachement est mis en minuscules.

### 6.3 Pourquoi le courriel (et l'UPN) ne servent jamais de clé

Un courriel ou un UPN se **renomme** (mariage, correction) et se **réattribue** (départ, homonyme, recyclage d'adresses
par la DSI). Avant ADR-0158, le compte d'une infirmière partie, avec son accès aux dossiers de santé, passait à quiconque
recevait son ancien UPN. Microsoft le dit aussi : `preferred_username` et `email` ne doivent pas servir à autoriser.
Désormais l'UPN ne sert qu'une fois, pour **trouver** le compte que l'administration a ouvert; un UPN réattribué à une
autre personne arrive avec un autre `sub` et il est refusé (« revendication de rattachement réattribuée »).

### 6.4 Jamais stocké

- **Aucun jeton** : ni `id_token`, ni `access_token` (reçu et jeté), ni jeton d'actualisation (`offline_access` jamais
  demandé). Ni en base, ni en session, ni au journal.
- **Aucun mot de passe Entra** (il n'est saisi que chez Microsoft) ni secret client (seulement `env:NOM`).
- **Aucun attribut du jeton** hors `iss`/`sub` : ni courriel, ni nom, ni `oid`, ni `tid`, ni rôles, ni groupes.

## 7. Cycle de vie

### 7.1 Provisionnement

- **Juste-à-temps : non.** Aucune connexion ne crée de compte (`SeConnecterParFederation`; essai
  `deuxLocataires`/FK-06 : `stagiaire.cn` refusé, aucun compte créé).
- **Invitation : non** au sens Télésoin; l'administration **ouvre** le compte (Administration › Comptes,
  `POST /api/administration/comptes`) avec l'UPN pour identifiant et les rôles voulus. Le mot de passe initial exigé
  par l'écran ne sert pas si la connexion institutionnelle est obligatoire (le mot de passe local est alors refusé au
  personnel, sauf accès local autorisé).
- **SCIM : non** (ADR-0025). Entra sait provisionner par SCIM 2.0; il faudrait un point `/scim/v2/Users` (création,
  `active=false` ⇒ désactivation). À décider avec QR-29.

### 7.2 Désactivation, départ

- Désactivation **dans Entra** : la session Télésoin vit au plus `revalidationInstitutionnelleMinutes`; à l'échéance,
  l'interface repasse chez Entra, qui refuse; le mot de passe local est refusé si la connexion institutionnelle est
  obligatoire (`ReglesDAuthentificationSurPostgresTest.desactivationPropagee`). Délai **borné, non immédiat** sans SCIM
  ni déconnexion par canal arrière.
- Désactivation **dans Télésoin** (`/api/administration/comptes/{id}/desactivation`) : effective à la requête suivante
  (`FiltreSessionEnVigueur`), quelle que soit la porte.
- **Départ** : désactiver dans Entra *et* dans Télésoin. La liaison reste (traçabilité, FONC-T02); si l'UPN est
  réattribué, la nouvelle personne est refusée (§ 6.3) jusqu'à ce qu'un compte lui soit ouvert sous un autre
  identifiant.

### 7.3 Déconnexion

`DELETE /api/session` (« Se déconnecter » de Mon compte) ferme la session **Télésoin** et la journalise. Télésoin
n'appelle **pas** le point `end_session_endpoint` d'Entra et n'expose pas de déconnexion frontale ni par canal arrière :
la session **Entra** du navigateur survit, et un nouveau clic « Se connecter avec … » peut aboutir sans ressaisie
(authentification unique). Écart restant (§ 11).

### 7.4 Durée de session

Inactivité (défaut 30 min), revalidation institutionnelle (défaut 4 h), preuve fraîche pour les actions sensibles
(défaut 15 min, `prompt=login` + `max_age=0` chez Entra, même compte exigé, `auth_time` antérieur refusé); plafond du
conteneur 8 h. La durée de la session Entra elle-même relève de l'accès conditionnel de l'organisme.

### 7.5 MFA

- La MFA est **portée par Entra** (accès conditionnel / paramètres de sécurité par défaut de l'organisme).
- Télésoin **vérifie `amr`** (contient `mfa`) **seulement** si « Exiger la MFA du fournisseur » est coché; alors un
  jeton sans cette mention est refusé (`MFA_NON_ATTESTEE`), et l'attestation dispense du second facteur local. `acr`
  n'est **pas** vérifié.
- ⛔ À vérifier sur le locataire : les jetons d'identité **v2.0** d'Entra ne portent pas toujours `amr` (la
  revendication est documentée pour les jetons v1). Si l'essai réel (§ 9.5) montre qu'il manque, ne **pas** cocher
  « Exiger la MFA du fournisseur » : imposer la MFA par l'accès conditionnel d'Entra, et laisser Télésoin exiger son
  second facteur local des comptes privilégiés (ADR-0025, 18.5).

## 8. Bac à sable : Keycloak « à la forme d'Entra ID » — ce n'est PAS Entra ID

`telesoin/bac-a-sable/docker-compose.yml`, service **`entra-simule`** (`quay.io/keycloak/keycloak:26.8.2`, port 8181),
royaumes importés `telesoin/bac-a-sable/keycloak-entra/entra-simule-sq-cn-realm.json` et `…-sq-at-realm.json` : deux
royaumes = deux locataires, un émetteur distinct par établissement de démonstration
(`http://localhost:8181/realms/entra-simule-sq-cn`, `…-sq-at`). Client `telesoin` confidentiel, code d'autorisation
seulement, **PKCE S256 exigé**, URI de retour exactes. Mappeurs : `oid` (attribut), `tid` (constante du royaume),
`ver=2.0`, `preferred_username`, `email`, `name`, `roles` (rôles de client `Telesoin.*`, pour prouver qu'ils sont
ignorés). Comptes **fictifs**, mot de passe `Bac-a-sable-2026!`; secrets `bac-a-sable-secret-entra-*-non-confidentiel`.

| Comptes | Royaume | Sert à prouver |
|---|---|---|
| `inf.tremblay` (rôle `Telesoin.Administration`) | sq-cn | e2e : connexion, nom et rôles du compte Télésoin, rôle Entra ignoré |
| `stagiaire.cn` | sq-cn | refus sans compte, aucun provisionnement |
| `inf.tremblay` (autre personne) | sq-at | même UPN dans l'autre locataire : refusé |
| `essai.cn.intervenante` (rôles `Telesoin.SuperAdmin`, `Telesoin.Administration`), `essai.cn.renommee`, `essai.at.intervenant`, `essai.cn.intervenante` (homonyme dans sq-at) | les deux | essai d'intégration Java |

**Ce qui diffère d'Entra ID** :

| Point | Entra ID | Keycloak du bac à sable |
|---|---|---|
| Émetteur | `https://login.microsoftonline.com/<tid>/v2.0`, HTTPS | `http://localhost:8181/realms/<royaume>` (HTTP admis seulement sur la boucle locale) |
| `sub` | opaque, **propre à l'application** | identifiant de l'utilisateur dans le royaume (le même pour tous les clients du royaume) |
| `oid`, `tid`, `ver` | natifs | constantes ou attributs posés par mappeur |
| `amr` | voir § 7.5 | absent (non simulé) |
| Clefs | rotation périodique par Microsoft, plusieurs `kid` | une clef RS256 par royaume, sans rotation |
| Affectation requise, accès conditionnel, MFA, invités B2B, consentement administrateur, `AADSTS*` | oui | non simulés |
| Page de connexion | Microsoft (`loginfmt`, `passwd`, « Rester connecté ? ») | thème Keycloak (`#username`, `#password`, `#kc-login`) |

## 9. Mise en place pour un établissement, pas à pas

### 9.1 Portail Entra (DSI de l'organisme) ⛔

1. **Entra ID › Inscriptions d'applications › Nouvelle inscription** : nom « Télésoin — <établissement> »; comptes
   « dans cet annuaire organisationnel uniquement »; URI de redirection **Web** :
   `https://<hôte>/api/session/federation/retour`.
2. Noter **ID d'application (client)** et **ID de l'annuaire (locataire)** = `tid`.
3. **Certificats et secrets › Nouveau secret client** (12 mois); copier la **valeur** une seule fois, la remettre à
   l'exploitation par le canal convenu (jamais par courriel).
4. **Autorisations d'API** : garder `openid` (retirer `User.Read` si l'organisme le veut), **Accorder un consentement
   d'administrateur**.
5. **Configuration du jeton** : rien. **Rôles d'application** : facultatif, sans effet sur les habilitations Télésoin.
6. **Applications d'entreprise › Télésoin — <établissement> › Propriétés** : « Affectation requise ? » = **Oui**;
   **Utilisateurs et groupes** : affecter le personnel autorisé.
7. **Accès conditionnel** : MFA pour l'application (recommandé).

### 9.2 Exploitation Télésoin

1. Déposer le secret au **Key Vault** sous `telesoin-oidc-<code>` et l'exposer à l'API comme
   `OIDC_<CODE>` (`docs/deploiement/04-azure-aks.md`, § fédération); redéployer l'API.
2. Vérifier `TELESOIN_FEDERATION_RETOUR` = l'URI inscrite à l'étape 9.1.1, **à l'identique**.
3. **Exploitation › Identités › <établissement>** : libellé, émetteur `https://login.microsoftonline.com/<tid>/v2.0`,
   client, `env:OIDC_<CODE>`, revendication `preferred_username`, portées vides, MFA du fournisseur selon
   § 7.5, « Offrir » coché; enregistrer. L'écran doit afficher « secret fourni au processus : oui ».

### 9.3 Administration de l'établissement

1. Pour chaque membre du personnel : **Administration › Comptes › Créer**, identifiant = son **UPN** (minuscules),
   nom affiché, rôles Télésoin.
2. Facultatif : paramètre `connexionInstitutionnelleObligatoire` = vrai (le mot de passe local est alors refusé au
   personnel), et les accès locaux d'urgence (Exploitation › Identités › Accès locaux autorisés).
3. Recette : une personne affectée se connecte (le compte est lié), une personne non affectée est refusée par Entra,
   une personne affectée sans compte Télésoin est refusée par Télésoin.

### 9.4 Dissocier des liaisons (changement d'inscription d'application, erreur de rattachement)

Aucun écran ne le fait encore (écart, § 11). Procédure d'exploitation, journalisée au registre des changements :

```sql
-- sous le propriétaire du schéma; la ligne ne s'efface pas, elle se date et se signe
update liaison_institutionnelle set retiree_par = '<compte d''exploitation>', retiree_le = now() at time zone 'utc'
 where etablissement = '<CODE>' and retiree_le is null [and compte = '<identifiant>'];
```

À la connexion suivante, la personne est reliée par sa revendication de rattachement.

### 9.5 Locataire de développement gratuit et essai réel (facultatif)

1. Créer un locataire de développement : programme **Microsoft 365 Developer** (bac à sable E5 gratuit, si
   l'admissibilité le permet) ou un **locataire Entra ID gratuit** depuis un abonnement Azure gratuit (portail Azure ›
   Microsoft Entra ID › Gérer les locataires › Créer). ⛔ Compte de l'organisme ou de l'utilisateur.
2. Y créer un utilisateur d'essai **sans MFA interactive** (exclu de l'accès conditionnel, ou paramètres de sécurité par
   défaut désactivés **dans ce locataire de développement seulement**).
3. Inscrire l'application (§ 9.1) avec l'URI `http://localhost:4310/api/session/federation/retour`.
4. Démarrer l'API sur le poste (profil `dev`) avec `TELESOIN_FEDERATION_RETOUR=http://localhost:4310/api/session/federation/retour`
   et `TELESOIN_ESSAI_ENTRA_SECRET=<secret>` dans son environnement.
5. Lancer, avec les cinq variables (jamais versionnées) :

```bash
cd telesoin/telesoin-ui
TELESOIN_ESSAI_ENTRA_TENANT=<tid> TELESOIN_ESSAI_ENTRA_CLIENT=<client> TELESOIN_ESSAI_ENTRA_SECRET=<secret> \
TELESOIN_ESSAI_ENTRA_UTILISATEUR=<upn> TELESOIN_ESSAI_ENTRA_MOT_DE_PASSE=<mot de passe> \
  npx playwright test --project=chrome connexion-entra-reelle
```

L'essai déclare le fournisseur pour SQ-CN, ouvre le compte Télésoin de l'UPN, se connecte par la page de Microsoft et
vérifie la session (identifiant, rôles Télésoin, établissement), axe-core compris; il désactive le fournisseur à la fin.

## 10. Vérification

| Niveau | Essai | Prouve |
|---|---|---|
| Domaine | `FederationDomaineTest` | sujet comparé tel quel, bornes; liaison; autorités multi-locataires refusées |
| Application | `SeConnecterParFederationTest` (classe `IdentiteStable`) | liaison à la première connexion; UPN renommé suivi; UPN réattribué refusé; liaison orpheline refusée; aucune liaison pour un compte refusé |
| Infrastructure | `FederationOidcTest` (simulateur RS256 réel) | `iss`+`sub` attestés; `sub` absent refusé; `roles`, `groups`, `email`, `tid`, `oid` ignorés; signature, émetteur, audience, `azp`, dates, nonce rejoué, PKCE, code rejoué, rotation |
| Intégration (Testcontainers) | `FederationEntraSurKeycloakTest` (Keycloak 26.8.2 + PostgreSQL 16) | forme Entra v2.0 du jeton; connexion et rattachement au bon établissement; rôle Entra ignoré; liaison stockée sans jeton ni courriel; déconnexion; compte d'un locataire refusé dans l'autre; aucun provisionnement; état falsifié, retour rejoué, code croisé refusés |
| Intégration | `ReglesDAuthentificationSurPostgresTest` | parcours complet sur simulateur, désactivation propagée, MFA attestée |
| e2e (Playwright) | `connexion-federee-keycloak.spec.ts` (`E2E_FEDERATION_KEYCLOAK=1`), cas `connexion-federee-keycloak.cas.md` | bouton, page Keycloak, retour connecté avec nom et rôles, refus non rattaché, autre locataire, déconnexion, axe-core à chaque état et aux quatre largeurs |
| e2e Entra réel | `connexion-entra-reelle.spec.ts` (variables `TELESOIN_ESSAI_ENTRA_*`) | ⛔ locataire réel |

## 11. Écarts relevés

| Écart | État |
|---|---|
| Identité rapprochée **à chaque connexion** par `preferred_username` (UPN modifiable et réattribuable) : prise de compte par réattribution d'UPN | **Corrigé** (ADR-0158, Liquibase 202) : `iss`+`sub` lié à la première connexion, fait foi ensuite |
| Émetteur multi-locataire (`common`/`organizations`/`consumers`) acceptable à la saisie, refusé seulement à la découverte | **Corrigé** : refus explicite du domaine à l'enregistrement |
| `tid` non vérifié pour un émetteur multi-locataire | **Sans objet** : multi-locataire refusé; pour un locataire unique, `iss` porte le `tid` et l'égalité exacte suffit |
| Nonce non vérifié | **Non constaté** : vérifié (`ValidationDuJetonDIdentite`, `FederationOidcTest.nonceRejoue`) |
| Émetteur v1/v2 mal comparé | **Non constaté** : égalité exacte découverte ↔ configuration ↔ `iss` (barre finale seule tolérée à la découverte); un émetteur v1 est refusé |
| État rejouable | **Non constaté** : demande consommée au retour, comparaison en temps constant |
| Déconnexion limitée à Télésoin (pas d'`end_session_endpoint`, pas de canal arrière) | **Reste** — à faire : redirection vers `end_session_endpoint` avec `id_token_hint` exigerait de garder l'`id_token`; `logout_hint`/`client_id` suffisent chez Entra |
| Dissociation des liaisons sans écran | **Reste** — procédure SQL § 9.4; écran d'exploitation à ajouter |
| Changement d'inscription d'application = nouveaux `sub` | **Reste** — documenté (§ 6.2, § 9.4) |
| `amr` possiblement absent des jetons v2.0 d'Entra | **⛔ à vérifier** sur un locataire réel (§ 7.5) |
| Authentification du client par certificat (`private_key_jwt`) | **Reste** (ADR-0025) |
| SCIM, déconnexion par canal arrière (désactivation immédiate) | **Reste** (ADR-0025, QR-29) |
| Correspondance rôles d'application Entra → rôles Télésoin | **Non retenue** (ADR-0007, option 4) |
| Deux premières connexions simultanées du même sujet | la seconde échoue sur l'index unique (erreur serveur, sans liaison en double); rare, à adoucir si observé |
