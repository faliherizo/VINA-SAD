# Microsoft Entra ID et facturation des usagers (court terme, long terme)

> Révisé le 2026-12-11 à partir du brouillon d'analyse et confronté au code et au bordereau de l'addenda no 3.
> Stories : **US-629** (Entra ID) et **US-630** (facturation des usagers), § 2 de
> [`05_stories_restantes.md`](03_roadmap_stories/05_stories_restantes.md).

## Partie A — Intégration de Microsoft Entra ID

### A.0 Ce que dit l'appel d'offres

**Aucun document de l'appel d'offres ni des addenda 1 à 3 ne nomme Entra ID.** Les textes parlent du « service
institutionnel de gestion des identités », sans désigner de produit. Le produit et le protocole restent une
question ouverte (QR-29).

| Source | Ce qui est exigé |
|---|---|
| Devis 18.1 | L'organisme contrôle l'authentification de ses utilisateurs par **son** service institutionnel de gestion des identités |
| Devis 18.12 | Une intégration fondée sur des **protocoles reconnus** dans l'industrie, avec la liste des mécanismes supportés |
| Devis 18.2 | Minimisation : l'identifiant institutionnel et les attributs strictement nécessaires seulement |
| Devis 18.4 | La solution **permet d'appliquer** les mécanismes d'authentification multifacteur **définis par l'organisme** |
| Devis 18.5 | Authentification multifacteur **imposée par la solution** aux comptes non gérés par le service institutionnel : administrateurs, surveillance, comptes privilégiés, accès distants |
| Devis 18.7 | La désactivation de l'identité institutionnelle ferme l'accès, sans intervention du fournisseur |
| Addenda 1, réponse 11 | La fédération doit être **possible**, mais elle n'est pas obligatoire à la création du tenant : le moment est fixé à l'implantation |
| Addenda 3, réponse 11 | L'intégration avec le service d'identité (8.4) peut être démontrée **de façon simulée** |
| Addenda 3, réponse 16 | Les partenaires ont des **comptes gérés dans la solution**, hors du service institutionnel, avec authentification multifacteur **obligatoire** (US-624) |
| Addenda 3, réponse 21 | Les établissements gèrent leurs appareils avec **Microsoft Intune** |

**Authentification multifacteur, oui, partout. Son porteur dépend du compte :**
- **Le personnel de l'établissement** est authentifié par le service de l'organisme, qui applique sa propre
  authentification multifacteur. La solution peut l'exiger en vérifiant `amr` (18.4).
- **Les comptes locaux, privilégiés ou d'administration** reçoivent un second facteur imposé par la solution
  (18.5, ADR-0025).
- **Les partenaires externes** ont un compte de la solution et un second facteur obligatoire (addenda 3, Q16).

**Entra ID est une présomption forte, pas une exigence.** Intune ne fonctionne qu'avec Entra ID, et la Régie
convoque ses réunions dans Teams. C'est pourquoi la solution reste fondée sur la norme OpenID Connect plutôt
que sur Entra ID. US-629 prépare Entra ID sans en dépendre ; le produit réel est confirmé à l'implantation.

### A.1 Principe

L'organisme authentifie ; Télésoin autorise.

- **Entra ID de l'organisme** répond à la question « qui est cette personne ? » : compte, mot de passe,
  authentification multifacteur, accès conditionnel, désactivation.
- **Télésoin** répond à la question « que peut-elle faire ? » : établissement, rôles, équipes, portée
  territoriale, permissions sur chaque dossier.

Une infirmière reconnue par Entra ID n'obtient donc aucun droit du seul fait de sa connexion.
Les rôles, le groupe et l'établissement **ne viennent jamais du jeton** (ADR-0025). Chaque
requête est ensuite autorisée par l'API, en refus par défaut.

### A.2 Ce qui existe déjà dans la solution

| Recommandation | État | Preuve |
|---|---|---|
| OpenID Connect, flux du code d'autorisation | ✅ avec PKCE | `FederationOidc`, ADR-0025 |
| Liste blanche des tenants : n'accepter un tenant que s'il est déclaré | ✅ par construction | Un fournisseur par établissement (`ConfigurationDeFederation`). L'émetteur est **propre au tenant** : les autorités `common`, `organizations` et `consumers` sont refusées. Un jeton d'un autre tenant porte un autre `iss` et il est rejeté. |
| Validation de la signature, de `iss`, de `aud`, de la durée et du nonce | ✅ | `ValidationDuJetonDIdentite` : clés publiées et leur rotation, `aud` et `azp`, `exp`, `iat` et nonce |
| Identité stable | ✅ `iss` + `sub` | ADR-0158. Le brouillon recommandait `oid`. Sous Entra ID, le `sub` est propre à l'application et stable, et le couple `iss` + `sub` est le seul identifiant garanti par la norme. L'UPN et le courriel ne servent jamais à identifier quelqu'un. |
| Authentification multifacteur, gérée par l'organisme | ✅ exigible | `mfaExigeeDuFournisseur` refuse un jeton dont `amr` ne contient pas `mfa` |
| Minimisation des données reçues | ✅ | Seule la portée `openid` est demandée. Toute portée de plus exige la référence d'une approbation de l'organisme. |
| Secret conservé dans un coffre | ✅ | `ReferenceDeSecret`, `CoffreDeSecrets` (Azure Key Vault en production) |
| Session dans un témoin `HttpOnly` et `Secure`, côté serveur | ✅ | Session de l'API, aucun jeton dans le navigateur |
| Rôles et permissions administrés par l'organisme | ✅ | Rôles dynamiques par établissement, séparation des tâches (ADR-0007, ADR-0082) |
| Comptes locaux | ✅ exception inventoriée | Registre des comptes d'exception, second facteur imposé |

### A.3 Ce qui reste à faire — US-629

> **Réalisé le 2026-12-13 (ADR-0249, Liquibase 384/385)**, points 1 à 7 ci-dessous, à une réserve près :
> ⛔ l'essai sur un vrai locataire de l'organisme. La réserve du point 1 est levée : une personne affectée à deux
> établissements du même locataire a deux comptes Télésoin (identifiants uniques sur la plateforme); l'administration
> du second établissement prépare la liaison de son compte par l'`oid` de la personne, et la première connexion la
> confirme (ADR-0261, Liquibase 392/397). La personne garde un seul sujet, avec une affectation dans chacun. Guide
> d'adhésion : [`guide-d-adhesion-entra-id.md`](../../documentation-utilisateur/guide-d-adhesion-entra-id.md).

1. **Un tenant Entra pour plusieurs établissements.** Depuis la création de Santé Québec, plusieurs
   territoires peuvent relever d'un même tenant. Il faut vérifier, puis rendre possible, que
   plusieurs établissements Télésoin déclarent le même émetteur. Le compte est alors retrouvé
   par son sujet. Une personne qui travaille dans deux établissements garde un seul sujet et
   reçoit une affectation dans chacun.
2. **Authentification du client par certificat** (`private_key_jwt`), dont la clé est gardée dans
   Azure Key Vault. Elle remplace le secret partagé (`client_secret_post`), que Microsoft déconseille
   en production.
3. **Vérification explicite de `tid`.** C'est une défense en profondeur : l'émetteur v2.0 contient
   déjà le tenant. Le `tid` et l'`oid` sont aussi conservés à titre d'attributs, sans jamais servir
   à identifier, pour rapprocher les comptes lors d'un éventuel provisionnement.
4. **Correspondance optionnelle entre groupes Entra et rôles Télésoin**, à la première connexion
   seulement. Les groupes proposent un rôle ; l'administrateur de l'établissement le confirme. Cela
   rejoint US-627 (critère 18.8). Les rôles ne sont jamais recalculés à partir du jeton à chaque
   connexion.
5. **Écran « fournisseur d'identités » de l'établissement.** Il propose un préremplissage Entra ID :
   l'émetteur est construit à partir du Tenant ID, avec la découverte automatique et un essai de
   connexion. Il signale aussi l'expiration prochaine d'un certificat.
6. **Procédure d'adhésion et guide de l'administrateur de l'organisme** (§ A.4).
7. **Simulateur Entra** dans la doublure OIDC. Il émet des jetons v2.0 avec `tid`, `oid` et `amr`,
   ainsi qu'un mauvais tenant, pour les essais de bout en bout.

Restent hors du périmètre, sans changement par rapport à l'ADR-0025 : SAML 2.0, le provisionnement
SCIM et la déconnexion par canal arrière. La désactivation d'un compte dans Entra ID ferme déjà
l'accès à la prochaine validation.

### A.4 Mise en place, étape par étape

**1. Chez VINA IT Solution, dans son propre tenant.** Créer une inscription d'application par
environnement, par exemple `VINA-SAD-Production` et `VINA-SAD-Demo` :
- types de comptes : « Comptes dans n'importe quel annuaire organisationnel » ;
- adresse de retour : celle de l'API, déclarée à l'identique chez chaque fournisseur ;
- authentification par certificat, conservé dans Key Vault ;
- portée `openid` seulement, sans aucune permission Microsoft Graph.

**2. Chez l'organisme, par son administrateur Entra ID.**
1. Il accorde le consentement administrateur à l'application VINA. Microsoft crée alors
   l'application d'entreprise (*service principal*) dans le tenant de l'organisme.
2. Il exige l'affectation, et y affecte les groupes ou les personnes autorisés.
3. Il applique ses politiques d'authentification multifacteur et d'accès conditionnel.
4. Il transmet le Tenant ID et, au besoin, les domaines vérifiés.

**3. Dans Télésoin, par l'administrateur de la plateforme.** Il déclare le fournisseur de chaque
établissement : émetteur `https://login.microsoftonline.com/<tenant-id>/v2.0`, identifiant du client,
référence du secret ou du certificat, revendication d'identifiant, et authentification
multifacteur exigée.

**4. À chaque connexion.** L'API valide le jeton (§ A.2), retrouve le compte par son sujet, puis
applique l'établissement, les rôles et les permissions de Télésoin.

### A.5 Répartition des responsabilités

| Responsabilité | Organisme | VINA IT Solution |
|---|---|---|
| Compte professionnel, mot de passe, authentification multifacteur, désactivation | Responsable | — |
| Authentification unique | Fournit Entra ID | Intègre et valide les jetons |
| Tenant applicatif (établissement Télésoin) | Valide | Crée et configure |
| Rôles, équipes, unités et permissions | **Administre lui-même**, par ses administrateurs désignés | Fournit et contrôle le mécanisme |
| Isolation des données entre établissements | Vérifie | Responsable : cloisonnement en base, ADR-0001 |
| Journal d'audit | Consulte | Produit et protège : journal chaîné |

### A.6 Correspondance entre tenants

Un tenant Microsoft n'est pas un tenant applicatif. L'exemple ci-dessous est **illustratif** :
le découpage réel des tenants de Santé Québec reste à confirmer à l'implantation.

| Organisation | Tenant Entra ID | Établissement Télésoin |
|---|---|---|
| Santé Québec — Gaspésie | A | SAD-GASPESIE |
| Santé Québec — Bas-Saint-Laurent | A ou B | SAD-BSL |

### A.7 Démonstration sur OVH — le Keycloak de VinaSign (US-631, ADR-0235)

L'addenda 3 (réponse 11) admet une intégration **simulée**. La démonstration
`https://telesoin.vinaitsolution.com` la montre avec un fournisseur OpenID Connect réel, sans Entra ID : le Keycloak
26.3 que VinaSign fait déjà tourner sur le même hôte. Il est publié à `https://id.vinasign.vinaitsolution.com`.
Aucun second Keycloak n'a été démarré, faute de mémoire sur l'hôte.

| Établissement | Émetteur déclaré dans Télésoin | Secret du client |
|---|---|---|
| SQ-CN | `https://id.vinasign.vinaitsolution.com/realms/telesoin-sq-cn` | `env:TELESOIN_OIDC_DEMO_SQ_CN` |
| SQ-AT | `https://id.vinasign.vinaitsolution.com/realms/telesoin-sq-at` | `env:TELESOIN_OIDC_DEMO_SQ_AT` |

Chaque royaume tient lieu du locataire de l'organisme, avec ce qu'un établissement exigerait de son propre fournisseur :
- **client `telesoin`** : confidentiel, code d'autorisation seul, **PKCE S256 exigé**, adresse de retour exacte, portée
  `openid` seule ; le jeton ne porte que `sub`, `preferred_username` et `amr` (18.2);
- **second facteur exigé** : code TOTP, inscrit à la première connexion puis demandé à chaque connexion, ou clé de
  sécurité WebAuthn. `amr` vaut `pwd`, `otp`, `mfa` et vient des étapes réellement franchies. Télésoin déclare ces
  fournisseurs avec `mfaExigeeDuFournisseur` : un jeton sans `mfa` est refusé (18.4);
- **sécurité** : protection contre la force brute, politique de mots de passe, sessions courtes (18.14),
  événements de connexion et d'administration conservés 90 jours (18.13), HTTPS exigé;
- **désactivation** : un compte désactivé dans le royaume ne peut plus s'authentifier, donc plus se connecter à
  Télésoin (18.7);
- **thème VINA** en français et en anglais, conforme à la WCAG 2.2 AA (cas `connexion-federee-ovh.cas.md`).

Comptes de démonstration : `inf.tremblay`, `inf.cote` et `dr.gagnon` sont rattachés aux comptes Télésoin du même nom
à leur première connexion (`preferred_username`). `stagiaire.cn` n'a pas de compte Télésoin et il est refusé.
`inf.tremblay` du royaume SQ-AT est une autre personne et il est refusé. Le mot de passe et la graine TOTP sont tirés
sur l'hôte et n'en sortent pas. Le compte local reste ouvert aux autres comptes de la démonstration.

Ce n'est **pas** Entra ID : en production, l'établissement déclare son propre fournisseur (§ A.4). La mise en place
et sa reprise sont décrites dans `docs/deploiement/01-ovh-vps.md` § 12.3.

État au 2026-12-12 : royaumes importés et thème monté sur OVH; la route du relais nginx central vers les
royaumes `telesoin-*`, puis la déclaration des fournisseurs dans Télésoin, restent à faire (§ 12.3).

## Partie B — Facturation des usagers, court terme et long terme

### B.1 Ce que dit le bordereau (addenda no 3)

- Le soumissionnaire choisit **un** modèle : des licences **utilisateurs**, par catégorie (items 5 à 10),
  **ou** des licences **usagers** (items 11 et 12).
- **Item 11 :** droits d'utilisation **par usager en long terme**, hébergement, maintenance et soutien
  inclus. Volumes de l'an 1 : 3 715 pour le lot 1 (Gaspésie) et 7 150 pour le lot 2 (Bas-Saint-Laurent),
  puis une hausse annuelle.
- **Item 12 :** droits d'utilisation **par usager en court terme**, pour un suivi d'une semaine à
  trois mois. Volumes de l'an 1 : 1 412 pour le lot 1 et 4 170 pour le lot 2.
- Le prix est un **coût unitaire annuel**, augmenté de 3 % à partir de l'an 4. Les volumes sont
  indicatifs, et l'organisme peut les modifier.
- **Tous les frais doivent être inclus** dans les prix du bordereau, et aucune ligne n'est prévue
  pour une licence de base. Le brouillon proposait une « licence de base » distincte : ce n'est pas
  possible. Le coût fixe de la plateforme est réparti dans les prix unitaires des items 11 et 12.

### B.2 Règle de décompte proposée

Elle sera énoncée dans la note de prix du dépôt, puis appliquée par le code.

- **Usager facturable :** un usager inscrit qui a, pendant le mois, au moins un jour de suivi actif
  dans un épisode de soins à domicile.
- **Type de suivi :**
  - **court terme** si l'épisode est déclaré pour une durée de 7 jours à 3 mois ;
  - **long terme** sinon.
  - Un suivi court terme qui dépasse 3 mois devient long terme à partir du mois suivant, et ce
    changement est tracé.
- **Doublons :** un usager compte **une seule fois par mois**, même s'il a plusieurs épisodes.
  Lorsqu'il a été suivi en court terme et en long terme le même mois, il compte en long terme.
- **Montant :** nombre d'usagers par type × (coût unitaire annuel ÷ 12), avec le prix de l'année du
  contrat en cours.
- **Contrôle :** l'écart cumulé par rapport au volume annuel du bordereau est suivi, et une alerte se
  déclenche à un seuil réglable, sur le même modèle que le plafond de `ContratDeLicence`.

### B.3 Ce qui existe déjà

- `ContratDeLicence` porte, pour chaque établissement : le lot, la période, les options, un plafond de
  licences et un seuil d'alerte. `CompteurDeLicences` en suit la consommation.
- `ConsulterLesLicences` décompte les **intervenants** actifs, ce qui correspond au modèle de
  licences utilisateurs.
- Le module « facturation » existant rapproche les **factures des prestataires** externes
  (ADR-0067). Il ne s'agit pas de notre propre facturation.

### B.4 Ce qui reste à faire — US-630

> **État (2026-12-13) : réalisé**, branche `us-630-facturation-ct-lt`, ADR-0250. Les six points ci-dessous sont
> livrés : grille de prix versionnée (écran « Facturation des usagers (exploitation) »), type de suivi CT/LT sur
> l'épisode (dossier de l'usager), relevé mensuel, clôture figée par empreinte SHA-256, avoirs en ajout seul,
> exports CSV/PDF/JSON, détail sous pseudonyme réservé à l'établissement (« Facturation des usagers »). Reste
> externe ⛔ : les coûts unitaires du bordereau signé, à saisir dans la grille; aucun prix n'est fixé par le code.

1. **Modèle de licence du contrat**, `UTILISATEURS` ou `USAGERS`, avec la grille de prix par année
   pour les items 5 à 12, saisie dans l'espace de l'administrateur de la plateforme.
2. **Type de suivi** court terme ou long terme sur l'épisode, déduit de sa durée prévue et
   modifiable avec un motif. Ce changement est journalisé.
3. **Relevé mensuel** par établissement :
   - usagers actifs au début du mois, nouveaux usagers, suivis terminés, usagers actifs à la fin
     du mois ;
   - usagers facturables en court terme et en long terme ;
   - montant du mois ;
   - cumul annuel comparé au volume du bordereau.
4. **Clôture du mois.** Une fois clos, le relevé est figé, horodaté et signé par empreinte. Une
   correction ultérieure se fait par avoir, jamais en réécrivant le relevé. Le relevé s'exporte
   en CSV, PDF et JSON.
5. **Contrôle par l'organisme.** Le détail est consultable par l'administrateur de l'établissement,
   sous des **identifiants pseudonymisés**. L'administrateur de la plateforme VINA ne voit que des
   totaux, jamais l'identité d'un usager (minimisation, loi 5).
6. **Tableau de bord de l'administrateur de la plateforme**, tous établissements confondus :
   facturation du mois, tendance et écart au volume prévu.

Les montants du brouillon (76 000 $ par mois, par exemple) étaient illustratifs. Ils n'ont pas
été repris : les prix sont ceux qui seront déposés au bordereau.
