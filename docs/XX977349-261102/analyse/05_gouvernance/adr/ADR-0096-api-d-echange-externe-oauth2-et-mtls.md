# ADR-0096 — L'API d'échange externe : serveur de ressources OAuth2, clients enregistrés, liaison au certificat

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **8.4** (échanges bidirectionnels avec les partenaires autorisés) et **19.2** (API sécurisées,
  authentifiées, autorisées, chiffrées, versionnées, supervisées et documentées, avec quotas et erreurs)
- **Dépendance externe** : E-05 — émetteur de jetons OAuth2 / mTLS de l'organisme (question QR-29)
- **S'appuie sur** : ADR-0047 (partenaires, portail, mandats), ADR-0089 (pièces déposées), ADR-0049 (versions,
  quotas, supervision), ADR-0090 (sécurité au niveau des lignes), ADR-0013 et ADR-0083 (journal et sa précision)
- **Migration** : Liquibase 137 — **Story** : US-447

## Contexte et problème

Les partenaires échangeaient avec l'établissement par le portail seulement, sous une session de personne. Le
critère 8.4 attend des échanges bidirectionnels avec les systèmes des partenaires, et le 19.2 des API authentifiées
et autorisées de système à système; les deux restaient partiels faute d'émetteur de jetons, que l'organisme n'a pas
désigné (QR-29). Trois questions : comment authentifier un système sans session ni témoin, comment savoir au nom de
quel établissement il agit sans jamais le lire dans la requête, et comment ne pas dupliquer les règles du portail
(partenaire de la personne, mandat en cours, consentement de l'usager, cloisonnement).

## Décision

**Une API versionnée, serveur de ressources OAuth2.** Les adresses `/api/externe/v1/**` sont servies par une chaîne
de sécurité propre (`ConfigurationApiExterne`, ordre 1), sans session ni témoin ni anti-rejeu (aucune créance
ambiante), qui n'admet qu'un **jeton porteur JWT** :

- signé par une clé publiée par l'**émetteur configuré** (`telesoin.api-externe.emetteur`, découverte OpenID ou
  `adresse-des-cles`), joint à la première vérification et non au démarrage;
- pour l'**audience** de la plateforme (`telesoin.api-externe.audience`), émetteur (`iss`) exact, `exp` et `iat`
  **présents** (le convertisseur de Spring déduirait `iat` : la plateforme refuse au lieu de compléter), tolérance
  d'horloge de 30 s, **durée de vie bornée** (`exp - iat` ≤ 15 min par défaut);
- sans émetteur ou sans audience configurés, **tout jeton est refusé** : l'API n'est ouverte à personne.

Le choix de l'émetteur est une configuration, jamais une condition du code : le bac à sable (Keycloak, royaume
`bac-a-sable/keycloak/telesoin-bac-a-sable-realm.json`) et l'émetteur de l'organisme se substituent l'un à l'autre
par `TELESOIN_API_EXTERNE_EMETTEUR`.

**Des clients enregistrés par l'établissement.** L'administration (permission `partenaires.clients-externes.gerer`,
écran `/clients-externes`) enregistre un **client** (`client_id` ou `azp` du jeton), le **compte de service** sous
lequel il agit et les **scopes accordés** (`telesoin.demandes.lire`, `telesoin.demandes.repondre`,
`telesoin.mandats.echanger`, `telesoin.services.declarer`, `telesoin.pieces.deposer`); elle le **révoque** une fois,
motif à l'appui. L'identifiant de client est **unique sur la plateforme** : un jeton ne désigne jamais qu'un
établissement, qui vient de l'enregistrement — jamais du jeton ni de la requête. Le compte de service est un compte
de l'établissement **au seul rôle partenaire**, rattaché à son partenaire par le répertoire (ADR-0047) : un client
n'emprunte jamais un compte d'intervenant ou d'administration. Tables `client_externe` et
`revocation_client_externe`, en ajout seul, cloisonnées (`telesoin_cloisonner`), effacées avec l'établissement.

**L'admission d'un jeton** (`AuthentifierLesClientsExternes`, appelée par `ConversionDuJetonExterne`) lit le client
sous le contournement nommé `authentification` (ADR-0090 : il précède l'établissement, comme l'ouverture d'une
session), puis refuse par défaut — client inconnu ou révoqué, jeton non lié alors que la liaison est exigée,
certificat différent, compte de service inexistant, désactivé, d'un autre établissement ou dont l'établissement est
fermé. L'authentification produite a pour titulaire le compte de service, sous la même forme qu'une personne
connectée (`UtilisateurTelesoin`) : contexte d'autorisation, résolution des permissions et **portée de la base**
s'en déduisent sans chemin propre à l'API externe. Ses autorités sont les seuls scopes **à la fois** demandés par le
jeton et accordés par l'établissement.

**mTLS en option (RFC 8705).** Si le jeton porte `cnf.x5t#S256`, il n'est admis qu'avec le certificat présenté dont
l'empreinte (SHA-256 du DER, base64url) est identique, comparée à temps constant; si l'établissement exige la
liaison pour ce client, un jeton non lié est refusé. Le certificat est lu de la connexion TLS terminée par le
serveur, ou — seulement si la configuration le nomme (`en-tete-du-certificat`) — de l'en-tête où le relais TLS le
transmet. **Condition de déploiement** : ce relais efface toute valeur de cet en-tête reçue du client.

**Aucune logique dupliquée.** `ApiExterneDesPartenairesController` est une façade versionnée : chaque adresse exige
son scope, puis passe aux points d'entrée du portail (`PortailPartenaireController`, `ServicesDeclaresController`,
`PiecesDeposeesController`), donc aux mêmes cas d'utilisation (ADR-0047, ADR-0089) et aux mêmes refus.

| Adresse | Scope |
|---|---|
| `GET /api/externe/v1/portail`, `GET …/services-declares`, `GET …/pieces-deposees` | `telesoin.demandes.lire` |
| `POST …/orientations/{orientation}/reponse`, `POST …/orientations/{orientation}/commentaires` | `telesoin.demandes.repondre` |
| `POST …/mandats/{mandat}/messages` | `telesoin.mandats.echanger` |
| `POST …/mandats/{mandat}/services-declares` | `telesoin.services.declarer` |
| `POST …/mandats/{mandat}/pieces-deposees` (multipart, en quarantaine) | `telesoin.pieces.deposer` |

Le scope est exigé **deux fois** : par la table de la chaîne (le refus dit `insufficient_scope`, RFC 6750) et par
l'annotation de chaque point d'entrée; une adresse absente de la table est refusée à tous.

**Refus rédigés, quota, journal, documentation.** 401 (`WWW-Authenticate: Bearer`, `invalid_token` pour un jeton
refusé) et 403 (`insufficient_scope`) en `ProblemDetail`, sans jamais dire quel contrôle a échoué ni pour quel client;
le motif codé (`JetonRefuse.Motif`) va au journal technique seulement. Le **quota** de l'API (ADR-0049) s'applique,
compté par compte de service. Chaque appel admis est **journalisé** (`APPELER_L_API_EXTERNE`, précision « client,
méthode, adresse → statut », réussi sous 400), en plus de l'acte métier qu'il déclenche; un appel non authentifié
n'a ni auteur ni établissement et reste au journal technique. La description OpenAPI documente le schéma
`jetonOAuth2` exigé par toute la façade.

**Règles vérifiées.** `ApiExterneArchitectureTest` : chaque point d'entrée externe exige un scope du domaine et
chaque scope ouvre au moins une adresse; la façade ne dépend ni des dépôts, ni du cloisonnement, ni de l'identité de
la requête; les adresses externes vivent sous `/api/externe/v<n>` et nulle part ailleurs. Le contrôle des adresses
orphelines (`verifier-adresses.mjs`) classe ce préfixe comme API externe, appelée par des systèmes et non par un
écran.

## Options écartées

- **Réutiliser la chaîne des sessions** avec un filtre de jeton en plus : la chaîne porte l'anti-rejeu, les témoins
  et les en-têtes d'identité de développement; un jeton y côtoierait une créance ambiante. Deux chaînes, deux
  modèles de menace.
- **Lire l'établissement dans le jeton** (revendication propre à l'émetteur) : l'établissement dépendrait de la
  configuration d'un tiers et d'une revendication qu'aucune norme ne fixe; l'enregistrement par l'établissement fait
  foi et se révoque sans l'émetteur.
- **Introspection du jeton à chaque appel** (RFC 7662) : un aller-retour vers l'émetteur par requête, et un émetteur
  indisponible bloquerait tout; la vérification locale de signature et la révocation locale suffisent, la durée de
  vie courte borne le reste.
- **Un émetteur propre à la plateforme** (Spring Authorization Server) : la plateforme se ferait autorité de ses
  propres jetons, ce que la question QR-29 réserve à l'organisme; le bac à sable Keycloak tient ce rôle en essai.
- **Dupliquer les cas d'utilisation du portail** pour l'API : deux chemins vers les mêmes données, et le premier
  oubli de consentement ou de mandat dans l'un d'eux; la façade délègue.
- **Un compte quelconque comme compte de service** : un client porterait les droits d'un intervenant; le seul rôle
  partenaire est exigé à l'enregistrement.

## Conséquences

- Positives : les systèmes des partenaires échangent avec la plateforme sans session, sous des scopes accordés et
  révocables par l'établissement, avec les règles du portail, le cloisonnement, le quota et le journal; brancher
  l'émetteur de l'organisme est une configuration (`ClientExterneTest`, `ClientsExternesApplicationTest`,
  `ClientsExternesEnMemoireTest` et `ClientsExternesSurPostgresTest` — contrat du port —,
  `DecodeurDesJetonsExternesTest`, `ConversionDuJetonExterneTest`, `CertificatDuClientTest`,
  `RefusEtJournalDeLApiExterneTest`, `ApiExterneDesPartenairesControllerTest`, `ClientsExternesControllerTest`,
  `ApiExterneSurKeycloakTest` contre Keycloak et PostgreSQL réels, `ApiExterneArchitectureTest`,
  `DestructionSurPostgresTest`, BDD US-447, Karma `clients-externes.spec.ts`, e2e `clients-externes.spec.ts`).
- Négatives : l'émetteur n'est éprouvé que sur le bac à sable (Keycloak 26.3) et sur un émetteur d'essai; tant que
  l'organisme n'a pas désigné le sien (QR-29), l'API refuse tout en production. La liaison au certificat est éprouvée
  par l'émetteur d'essai, non par Keycloak derrière TLS mutuel. La sécurité de l'en-tête du certificat repose sur le
  relais TLS (condition de déploiement). Un jeton reste valide chez l'émetteur jusqu'à son échéance : seule la
  révocation locale le refuse avant. Un appel non authentifié n'est pas au journal d'utilisation.
