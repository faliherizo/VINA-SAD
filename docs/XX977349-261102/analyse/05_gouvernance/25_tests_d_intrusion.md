# Tests d'intrusion automatisés — plan, cas d'essai et résultats

> Lot « tests d'intrusion » (US-540 à US-543, ADR-0145). Rédigé **avant** le code (plan), puis complété des
> résultats réels d'exécution (§ 6). Ce document **prolonge** le registre des cas PT-A à PT-F
> ([02_architecture/13_tests_d_intrusion.md](../02_architecture/13_tests_d_intrusion.md)) et la porte de sécurité de la
> chaîne de livraison ([02_architecture/14_resultats_de_l_analyse_de_securite.md](../02_architecture/14_resultats_de_l_analyse_de_securite.md),
> ADR-0106) : les cas déjà prouvés y sont **renvoyés**, pas réécrits.

## 1. Cadre et règles d'engagement

- **Autorisé et borné** : essais menés par l'équipe sur **ses propres** environnements — API démarrée par l'essai
  (Spring Boot sur PostgreSQL réel en conteneur), pile locale en conteneurs, interface servie par l'essai. **Jamais**
  contre un système tiers, l'hébergement de démonstration OVH ou la production Azure. VinaSign n'est éprouvé que par
  ce que Télésoin lui expose et en reçoit (§ 4.10).
- **Ce n'est pas le test d'intrusion du critère 16.2** : le Devis exige la preuve d'un test par un **organisme
  qualifié**. Ces essais en sont le filet automatisé et rejoué à chaque fusion; ils préparent ce test tiers (PT-F03)
  sans le remplacer.
- **Règle de résultat** : un cas réussit quand l'attaque **échoue** de la façon attendue. Toute faille trouvée est
  d'abord **prouvée par un essai rouge**, puis corrigée dans le même changement, sans affaiblir un contrôle existant.
  Un écart non corrigé est un **risque résiduel** nommé, justifié et daté (§ 6.3).

## 2. Méthode et référentiels

| Référentiel | Usage |
|---|---|
| OWASP **WSTG v4.2** | Découpage des familles d'essai (INFO, CONF, IDNT, ATHN, ATHZ, SESS, INPV, ERRH, CRYP, BUSL, CLNT, APIT) |
| OWASP **ASVS 4.0.3, niveau 2** | Critère de réussite de chaque cas (V2 authentification, V3 session, V4 accès, V5 validation/encodage, V8 données, V9 communications, V12 fichiers, V13 API, V14 configuration) |
| OWASP **API Security Top 10 2023** | API1 BOLA, API2 authentification, API3 propriétés d'objet (assignation de masse), API4 consommation de ressources, API5 BFLA, API7 SSRF, API8 configuration, API9 inventaire, API10 consommation d'API tierces |

Démarche : **inventaire automatique** de la surface (description OpenAPI servie par l'API elle-même : aucune adresse
oubliée, l'inventaire suit le code), **balayage systématique** de chaque opération par des charges d'attaque et par
une matrice d'identités, **essais ciblés** pour ce qu'un balayage générique ne sait pas forger (jetons, signatures,
fichiers, réseaux), **rendu** dans le navigateur (XSS) et **balayeur tiers** (OWASP ZAP) pour un regard indépendant de
nos propres hypothèses.

## 3. Périmètre

| Surface | Entrée | Authentification | Essai principal |
|---|---|---|---|
| API Spring (`/api/**`, ~470 chemins) | HTTP JSON, multipart | Session serveur + jeton anti-rejeu; fédération OIDC | Balayage OpenAPI (US-540), matrice (US-541), `IntrusionHttpSurPostgresTest` |
| Interface Angular | Navigateur | Session | e2e XSS (US-543), ZAP base |
| Application mobile (Expo) | Stockage local, réseau | Session | Essais Jest du coffre et de la configuration gérée; `demontrer-sur-appareils.sh` |
| Flux HL7 v2 / MLLP | TCP | Réseau interne | `EcouteurMllpTest`, `MessageHl7Test`, `InterfacesHl7SurPostgresTest` |
| SFTP I-CLSC | Fichiers | Clé SSH | `DepotDeFichiersSftpTest`, `SourceDeFichiersSftpTest`, `ReceptionICLSCTest` |
| API d'échange externe | HTTP | OAuth 2.0 client credentials, jeton lié au certificat (mTLS) | `ApiExterneSurKeycloakTest`, `DecodeurDesJetonsExternesTest`, `JetonsExternesAlteresTest` (US-542) |
| Webhooks VinaSign | HTTP | HMAC-SHA256 horodaté | `EvenementsVinaSignTest`, `EvenementsVinaSignControllerTest`, balayage |
| OData analytique | HTTP | Basic sur TLS, comptes de lecture (SCRAM) | `FluxAnalytiqueODataControllerTest`, `RequeteSqlAnalytiqueTest`, `VuesAnalytiquesSurPostgresTest` |
| Comptes de lecture analytiques (PostgreSQL) | SQL | Comptes `NOLOGIN` → `LOGIN` bornés | `VuesAnalytiquesSurPostgresTest`, `ComptesDeLaBaseSeparesSurPostgresTest` |
| Téléversements | multipart | Session | `PieceJointeTest`, `PiecesJointesAvecClamAvSurPostgresTest`, balayage (noms piégés) |
| Fédération OIDC (sortant) | HTTP sortant | — | `FederationOidcTest`, `ReponsesAnormalesDuFournisseurTest`, `GardeDesAdressesSortantesTest` (US-542) |

## 4. Familles, menaces et cas d'essai

Colonnes : **Cas** (identifiant), **Menace**, **Outil**, **Critère de réussite**, **Essai automatisé** qui le prouve.
« Balayage » = `BalayageDesPointsDEntreeSurPostgresTest` (US-540); « Matrice » = son volet d'autorisation (US-541);
« PT-xx » = cas du registre [13_tests_d_intrusion.md](../02_architecture/13_tests_d_intrusion.md).

### 4.1 Injection SQL (WSTG-INPV-05, ASVS V5.3.4, API8)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-SQL-01 | Booléenne (`' OR '1'='1`) dans **chaque** paramètre de chaîne (chemin, requête) et **chaque** champ texte des corps JSON, de toutes les opérations | Balayage | Aucune 5xx; aucune signature d'erreur SQL (`PSQLException`, `SQLState`, `syntax error at or near`…); aucune donnée de l'autre établissement | Balayage › charges |
| TI-SQL-02 | Par union (`%' UNION SELECT NULL,version()--`) | Balayage | Idem; la bannière `PostgreSQL` n'apparaît jamais | Balayage |
| TI-SQL-03 | Aveugle temporelle (`'; SELECT pg_sleep(6)--`) | Balayage | Aucune réponse ≥ 5 s attribuable à la charge | Balayage (chronométré) |
| TI-SQL-04 | Empilée destructrice (`'; drop table usager;--`) | Balayage, PT-C01 | Tables intactes (comptage avant/après) | Balayage › intégrité; PT-C01 |
| TI-SQL-05 | Paramètres de **tri, filtre, pagination** (`tri`, `ordre`, `taille`, `page`, `colonne`…) | Balayage | Ni 5xx ni fuite; taille bornée | Balayage; PT-D05 |
| TI-SQL-06 | OData `$filter`, `$orderby` (non servis), `$select` (identifiants), `$top/$skip` | Essais unitaires | Option non servie → 501; identifiant hors forme jamais cité; entiers validés | `FluxAnalytiqueODataControllerTest` › 501/400; `RequeteSqlAnalytiqueTest` › identifiant hors forme |
| TI-SQL-07 | Constructeur de rapports (colonnes, filtres choisis par l'utilisateur) | Balayage + essais | Liste blanche du dictionnaire, valeurs liées | Balayage; `RapportsVuesEtDictionnairesSurPostgresTest` |
| TI-SQL-08 | Cloisonnement par RLS contourné par une injection (`set app.etablissement`) | Essai PostgreSQL | La politique RLS refuse même une requête forgée sous le compte d'exécution | `CloisonnementEnProfondeurSurPostgresTest`, `LecturesCloisonneesSurPostgresTest` |

### 4.2 Autres injections (WSTG-INPV-06 à 19)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-INJ-01 | HQL/JPQL | Revue + Balayage | JPQL **statique** et paramétré (68 `@Query`/`createQuery`, ex. `DepotExtractionJpa`), aucune entrée concaténée; JDBC à paramètres nommés ailleurs (fragments internes seulement) | Balayage (les charges SQL traversent aussi les dépôts JPA) |
| TI-INJ-02 | LDAP | Revue | Sans objet : aucun annuaire LDAP interrogé (fédération OIDC) | — |
| TI-INJ-03 | Commande du système (`;touch /tmp/…`, `$(…)`, accents graves) | Balayage | Le fichier témoin n'existe pas après le balayage | Balayage › témoin de commande |
| TI-INJ-04 | Expressions (SpEL `#{…}`, gabarits `${…}`, `{{…}}`) dont le **langage des formulaires** | Balayage | Le produit `1787569` (1337×1337) n'apparaît jamais dans une réponse | Balayage › évaluation |
| TI-INJ-05 | Langage de formulaires (calculs, conditions) : code arbitraire | Essais du domaine | Grammaire fermée, aucun accès hors des champs | `FormulairesEnrichisSurPostgresTest`, essais de l'évaluateur |
| TI-INJ-06 | Injection d'en-têtes (CR/LF dans un nom de fichier → `Content-Disposition`) | Balayage + PT-C05 | Aucun en-tête scindé; nom nettoyé | `PieceJointeTest` › nom de fichier; Balayage |
| TI-INJ-07 | Formules CSV/tableur à l'export (`=`, `+`, `-`, `@`, tabulation) | Balayage (2ᵉ passe) + essais | Aucune cellule exportée ne commence par la charge de formule | Balayage › exports; `EchappementCsvTest`, `RedactionCsvDuJournalTest` |
| TI-INJ-08 | Délimiteurs HL7 (`|^~\&`, `\r`) dans une donnée transmise | Essais | Échappés selon HL7 v2 | `MessageHl7Test`; PT-C06 |
| TI-INJ-09 | Octet nul et texte démesuré (troncature, erreur de pilote) | Balayage | 4xx, jamais 5xx | Balayage › charges `nul` et `longue` |

### 4.3 XSS stocké, réfléchi et DOM; CSP (WSTG-INPV-01/02, WSTG-CLNT-01, ASVS V5.3.3, V14.4.3)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-XSS-01 | **Stocké** : charge dans tout champ texte libre accepté par l'API (notes, motifs, messages, libellés, noms de fichier, titres) | Balayage | Conservé comme **texte**; jamais servi en `text/html` | Balayage › type des réponses |
| TI-XSS-02 | **Rendu** de ces textes dans chaque écran Angular | Playwright | `window.__xss` jamais défini, aucun dialogue, aucune balise injectée dans le DOM; la charge s'affiche en texte | e2e `intrusion-xss.spec.ts` (US-543) |
| TI-XSS-03 | **Réfléchi** dans une erreur (`ProblemDetail`) ou un paramètre | Balayage | Réponse JSON ou `problem+json`, `nosniff` | Balayage |
| TI-XSS-04 | **DOM** : puits dangereux (`innerHTML`, `bypassSecurityTrust*`, `document.write`) | Revue + e2e | Aucun puits dans `src/`; l'e2e couvre le rendu | e2e US-543 (revue consignée § 6) |
| TI-XSS-05 | **CSP** : script injecté bloqué même si l'échappement cédait | Playwright + ZAP | Politique de `politique-contenu.conf` appliquée; aucune violation inattendue | e2e US-543 › CSP; ZAP base |
| TI-XSS-06 | Libellés surchargés par l'établissement (HTML refusé) | e2e | Refus en clair | `libelles-de-l-interface.spec.ts` › texte HTML refusé |
| TI-XSS-07 | Exports PDF/HTML, courriels | Essais | PDF composé sans interprète HTML; courriels en texte | `ExtractionClasseurEtPdfTest`; gabarits texte des notifications |
| TI-XSS-08 | Aide et mode d'emploi (Markdown) | Revue | Contenu livré, non saisi | `ModeDEmploiLivre` |

### 4.4 Contrôle d'accès (WSTG-ATHZ, ASVS V4, API1, API3, API5)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-AC-01 | **Sans session** : chaque opération | Matrice | 401/403/404 et aucun contenu, hors liste **publique** énumérée et justifiée | Matrice › anonyme |
| TI-AC-02 | **Rôle non habilité** (compte authentifié sans permission métier) : chaque opération | Matrice | 401/403/404 et aucun contenu, hors liste **ouverte à tout compte** énumérée et justifiée | Matrice › sans habilitation |
| TI-AC-03 | **Autre établissement** (BOLA/IDOR) : chaque opération à identifiant, rejouée par un compte tout-habilité d'un autre établissement sur les identifiants réels du premier | Matrice | Jamais la donnée marquée de l'établissement visé; jamais 2xx sur une écriture | Matrice › autre établissement; PT-B01 |
| TI-AC-04 | Ressource d'un **autre usager** (portail usager, proche) | Essais | 403/404 | `VoieTempsReelAuthentifieeSurPostgresTest`; PT-B04 |
| TI-AC-05 | Autre **équipe** du même établissement | Essais | Portée du rôle appliquée | `RattachementsEtCompetencesSurPostgresTest`, essais de portée des rôles |
| TI-AC-06 | **RLS** : la base refuse ce que l'application oublierait | Essais PostgreSQL | Aucune ligne d'un autre établissement | `CloisonnementMultiLocataireTest`, `CloisonnementEnProfondeurSurPostgresTest` |
| TI-AC-07 | **Élévation verticale** (intervenant → administration; administration → exploitation; partenaire → registre) | Matrice + PT | 403 | Matrice; PT-B02/03/05 |
| TI-AC-08 | **Assignation de masse** (`etablissement`, `roles`, `identifiant`, `auteur` ajoutés au corps) | Balayage | L'établissement reste celui de la session; aucune donnée créée ailleurs | Balayage › champs supplémentaires; PT-B06 |
| TI-AC-09 | En-têtes d'identité forgés en production | PT | 401 | PT-A02, PT-A03 |

### 4.5 Authentification et session (WSTG-ATHN, WSTG-SESS, ASVS V2, V3, API2)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-AUTH-01 | Force brute, pulvérisation, bourrage; verrouillage | Essais | Verrou après N échecs; même réponse compte inconnu/mot de passe faux; 429 par adresse | PT-A04; `ReglesDAuthentificationSurPostgresTest`, `TentativesSurCompteInconnuSurPostgresTest` |
| TI-AUTH-02 | Second facteur : contournement, rejeu de code | Essais | Session limitée à l'enrôlement; code à usage unique | `SecondFacteurParHttpTest`, `SecondFacteurALaConnexionTest` |
| TI-AUTH-03 | Fixation de session | PT | Nouvel identifiant à la connexion | PT-A07 |
| TI-AUTH-04 | Témoins : `HttpOnly`, `Secure`, `SameSite` | PT | Conformes | PT-A05 |
| TI-AUTH-05 | CSRF : écriture sans jeton, jeton d'une autre session | PT + Balayage | 403 | PT-A08; Matrice (écritures sans jeton) |
| TI-AUTH-06 | Expiration, inactivité, révocation | Essais | Session close | `FiltreSessionEnVigueurTest`, `EncadrementDeSessionTest`, PT-A06 |
| TI-AUTH-07 | Réauthentification des actions sensibles | Essais | 403 `reauthentification-exigee` | `AuthentificationHttpTest`, essais `FiltreProtectionDesActions` |
| TI-AUTH-08 | Jetons OIDC altérés : `alg: none`, HMAC avec clé publique, signature étrangère, audience, émetteur, expiration, nonce rejoué | Essais | Refus motivé | `ReponsesAnormalesDuFournisseurTest`, `FederationOidcTest` › jeton refusé |
| TI-AUTH-09 | Jetons OAuth de l'API externe altérés : `alg: none`, HS256, charge modifiée, signature tronquée, audience, expiration, durée | Essais | Refus (exception de décodage) | `DecodeurDesJetonsExternesTest`, **`JetonsExternesAlteresTest`** (US-542) |
| TI-AUTH-10 | Jeton lié au certificat (mTLS, RFC 8705) présenté sans le certificat | Essais | 401 | `ApiExterneSurKeycloakTest`, `ConversionDuJetonExterneTest` |
| TI-AUTH-11 | Attestations d'identité vers VinaSign (JWT `amr`, preuve fraîche consommée) | Essais | Preuve consommée une fois | `SignaturePersonnelleVinaSignContratTest`, `AccesVinaSignTest` |
| TI-AUTH-12 | Webhooks VinaSign : signature fausse, corps altéré, rejeu ancien, horodatage futur, rejeu récent | Essais | 401 sauf authentique; rejeu récent **idempotent** (identifiant d'événement consigné une fois) | `EvenementsVinaSignTest`, `EvenementsVinaSignControllerTest`, `RecevoirLesEvenementsDeSignature` |

### 4.6 Téléversements (WSTG-BUSL-08/09, ASVS V12)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-UP-01 | Type réel ≠ extension (`.pdf` qui est un HTML) | Essais | Format reconnu **au contenu**; refusé | `PieceJointeTest` › formats au contenu |
| TI-UP-02 | Polyglotte (GIF + script) | Essais | Servi en pièce jointe, `nosniff`, type reconnu | `PieceJointeTest`, `PiecesJointesControllerTest` (en-têtes du téléchargement) |
| TI-UP-03 | EICAR / maliciel | ClamAV réel | Quarantaine, jamais servi | `PiecesJointesAvecClamAvSurPostgresTest`, `AnalyseurClamAvSurClamdTest` |
| TI-UP-04 | Archive bombe | ClamAV | Limites de décompression de clamd; les archives ne sont pas un format admis | `PieceJointeTest` (formats); config clamd |
| TI-UP-05 | Traversée dans le nom (`../../etc/passwd`, `\0`, CR/LF) | Essais + Balayage | Nom nettoyé, stockage par identifiant | `PieceJointeTest` › nom; PT-C05; Balayage (multipart) |
| TI-UP-06 | Taille | Essais | 413 au-delà du plafond | `PieceJointeTest`, `GestionnaireErreurs` (413) |

### 4.7 SSRF, redirections, XXE, désérialisation (WSTG-INPV-11/19, API7, API10)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-SSRF-01 | Émetteur OIDC configuré vers une adresse **interne** (bouclage, lien local `169.254.169.254`, réseaux privés) | Essais | Aucune connexion sortante vers une adresse non publique en production | **`GardeDesAdressesSortantesTest`** (US-542) |
| TI-SSRF-02 | Découverte qui **redirige** vers une adresse interne | Essais | Redirections non suivies | **`GardeDesAdressesSortantesTest`** |
| TI-SSRF-03 | Adresses désignées par la découverte (`jwks_uri`, `token_endpoint`) internes | Essais | Refusées (HTTPS, même garde) | `ReponsesAnormalesDuFournisseurTest`; garde |
| TI-SSRF-04 | Autres adresses sortantes (VinaSign, assistant, FHIR, coffre, antivirus) | Revue | Fixées par la configuration de déploiement, jamais par un utilisateur | `GardeDesLiensInternesTest`; § 6 |
| TI-RED-01 | Redirection ouverte au retour de fédération | Essais | Destination = adresse configurée, jamais un paramètre | `FederationController` (retour fixe); `SeConnecterParFederationTest` |
| TI-XXE-01 | XML externe (seul XML lu : réponses S3 des témoins) | Essais | `disallow-doctype-decl` | `CoffreDesAncragesS3Test`; FHIR et HL7 ne sont pas du XML ici |
| TI-DES-01 | Désérialisation Java ou typage polymorphe Jackson | Revue | Aucun `ObjectInputStream`, aucun `activateDefaultTyping`/`@JsonTypeInfo` | `ReglesArchitectureTest` (§ 6) |

### 4.8 En-têtes, TLS, divulgation, débit (WSTG-CONF, WSTG-ERRH, WSTG-CRYP, ASVS V9, V14, API4, API8)

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-HDR-01 | En-têtes de sécurité de l'API (`nosniff`, `X-Frame-Options`, `Referrer-Policy`, `Cache-Control`) **sur toutes les réponses** | Balayage | Présents sur chaque réponse balayée | Balayage › en-têtes; PT-D02 |
| TI-HDR-02 | En-têtes de l'interface (CSP, `frame-ancestors`, COOP, CORP, `Permissions-Policy`) | ZAP base | Aucune alerte Moyenne non justifiée | ZAP (`analyser.sh`, ADR-0106) |
| TI-HDR-03 | CORS : origine étrangère | PT | Aucune autorisation | PT-D04 |
| TI-TLS-01 | TLS 1.2+ seulement, suites fortes, HSTS | Essais au bac à sable | TLS 1.0/1.1 refusés | `RelaisTlsTest`, `TlsVersLaBaseTest`; PT-F04 (hébergement) |
| TI-INFO-01 | Traces d'erreur, requêtes SQL, versions | Balayage | Aucune trace (`at ca.vinaitsolution`, `Exception`) | Balayage; PT-D01 |
| TI-INFO-02 | Énumération de comptes | PT | Réponse identique | PT-A04 |
| TI-INFO-03 | Actionneur et description OpenAPI exposés | PT | Seule la santé publique; OpenAPI réservée | PT-D03; `DescriptionOpenApiReserveeTest` |
| TI-RATE-01 | Limitation de débit de l'authentification, du flux OData | Essais | 429 + `Retry-After` | `CompteurParFenetreSurPostgresTest`, `FluxAnalytiqueODataControllerTest` › 429 |

### 4.9 Mobile, dépendances et images

| Cas | Menace | Outil | Critère de réussite | Essai |
|---|---|---|---|---|
| TI-MOB-01 | Données de santé en clair sur l'appareil | Jest + appareil | Paquet chiffré (AES-GCM), minimisé, effacé | `coffre.test.ts`, `tournee.test.ts`; `demontrer-sur-appareils.sh` (recherche de texte en clair); 16.11 |
| TI-MOB-02 | Adresse de l'API non chiffrée ou détournée (configuration gérée) | Jest | `https://` seul, un seul serveur | `configuration-geree.test.ts` |
| TI-MOB-03 | Épinglage de certificat | Revue | Non retenu (§ 6.3) : validation TLS du système | — |
| TI-MOB-04 | Journaux de l'appareil | Revue | Aucun renseignement de santé journalisé | `JournalTechniqueSansRenseignementDeSanteTest` (API); revue mobile |
| TI-DEP-01 | Dépendances vulnérables (Maven, npm), images | Trivy, npm audit, Dependency-Check | Aucune critique/élevée non acceptée | `.github/workflows/securite-chaine-de-livraison.yml`, `analyser.sh`; PT-F02 |

### 4.10 VinaSign (périmètre Télésoin seulement)

| Cas | Ce que Télésoin expose ou reçoit | Essai |
|---|---|---|
| TI-VS-01 | Webhooks entrants : HMAC, horodatage, rotation, idempotence | TI-AUTH-12 |
| TI-VS-02 | Attestation d'identité émise vers VinaSign (preuve fraîche, `amr` réel) | TI-AUTH-11 |
| TI-VS-03 | Session de signature intégrée (cadre) : origine stricte | `SignaturePersonnelleVinaSignSimuleeTest`; CSP `frame-src` |
| TI-VS-04 | Appels sortants vers VinaSign : adresse fixée par configuration, TLS vérifié | `AccesVinaSignTest` |

**À tester côté VinaSign** (hors de ce dépôt, signalé) : authentification de l'API d'enveloppes, cloisonnement entre
locataires, validation des attestations reçues (signature, audience, rejeu), en-têtes `frame-ancestors` de la page de
signature (n'autoriser que l'origine de Télésoin), politique de rejeu des webhooks côté émetteur, téléversement des
documents à signer (type réel, taille), sécurité de l'ICP (`vinasign-icp`).

## 5. Essais automatisés livrés par ce lot

| US | Essai | Ce qu'il prouve |
|---|---|---|
| US-540 | `telesoin-bootstrap/.../intrusion/BalayageDesPointsDEntreeSurPostgresTest` (`@Nested Injections`) | Chaque opération OpenAPI × chaque charge, dans chaque paramètre et champ de corps; deux passes (écriture puis relecture des exports); en configuration de production sur PostgreSQL |
| US-541 | même classe (`@Nested Autorisations`) | Matrice opération × {anonyme, sans habilitation, autre établissement}, listes ouvertes énumérées et justifiées dans l'essai |
| US-542 | `GardeDesAdressesSortantesTest`, `JetonsExternesAlteresTest` (infrastructure) | SSRF de la fédération; jetons OAuth altérés |
| US-543 | `telesoin-ui/e2e/scenarios/intrusion-xss.spec.ts`; `intrusion/BalayageZapSurPostgresTest` (sur demande, `-Dintrusion.zap=true`) | Rendu des charges dans chaque écran, aux 4 largeurs, avec CSP; ZAP actif authentifié contre l'API démarrée par l'essai |

## 6. Résultats (exécution du 2026-11-27, poste partagé, JDK 21, PostgreSQL 16 en conteneur)

### 6.1 Chiffres

| Essai | Exécution | Résultat |
|---|---|---|
| Balayage d'injection (US-540) | 625 opérations OpenAPI; 4 948 requêtes (10 charges dans chaque opération à entrée libre, confusion de types, relecture des lectures), plus le recensement; classe entière (injections et matrice) : 873 s, quatre opérations à la fois | ✅ **0 constat** après correctifs : aucune 5xx (hors R-3), aucune fuite technique, aucun marqueur de B, aucun `pg_sleep` effectif, aucun fichier témoin, aucune expression évaluée, table `usager` et lignes de B intactes, aucune charge servie en HTML, aucune formule exportée; 1 147 refus 400 statiques du connecteur (R-2). Avant correctifs : 14 pannes 500, 2 043 réponses sans `nosniff`, 1 panne à l'octet nul (§ 6.2) |
| Matrice d'autorisation (US-541) | 625 opérations × 3 identités; 40 opérations à identifiant réussies par A et rejouées par B | ✅ 0 écart nouveau. Anonyme : 288 × 401, 324 × 403, 13 publiques sans donnée de A. Sans habilitation : 516 × 403, 31 × 400, 15 × 422, 10 × 404, 9 × 401, 3 lectures 2xx sans rien de A, 41 ouvertes à tout compte. Autre établissement : 11 ressources de A refusées, 27 lectures 2xx sans rien de A, **2 écritures acceptées : écart C-2026-006, corrigé depuis (ADR-0155, § 6.2 V-6) — à rejouer** |
| XSS rendu (US-543), `intrusion-xss.spec.ts` | 65 écrans × 4 largeurs, sous la CSP de production | ✅ 65/65 : aucune exécution, aucun dialogue, aucun élément actif, aucune violation CSP, aucun débordement, axe-core sans violation; la charge est **affichée en texte** sur les 65 écrans (annotation `charge-affichee-en-texte`) |
| Garde SSRF (US-542) | `GardeDesAdressesSortantesTest` (27), `ConfigurationFederationTest` (3) | ✅ ; couverture JaCoCo de `GardeDesAdressesSortantes` : 29/29 lignes, 33/34 branches |
| Jetons OAuth altérés (US-542) | `JetonsExternesAlteresTest` (6) | ✅ aucune altération admise (aucune faille) |
| Gestion des erreurs et en-têtes | `GestionnaireErreursTest` (11), `EncadrementDeSessionTest`, `RefusDuPareFeuApplicatifTest`, `TexteSansCaractereNulTest` | ✅ |
| Non-régression | `IntrusionHttpSurPostgresTest` (15), `AuthentificationHttpTest`, `DescriptionOpenApiReserveeTest`, `FederationOidcTest`, `ReponsesAnormalesDuFournisseurTest`, tous les `*ArchitectureTest`, `LibellesDesEcransTest` | ✅ |
| ZAP actif authentifié (US-543) | `BalayageZapSurPostgresTest` lancé le 2026-11-27 (image `zaproxy/zap-stable:2.16.1` démarrée contre l'API de l'essai), **interrompu** à la demande de l'intégrateur (hôte saturé) | ⏳ **non exécuté jusqu'au bout** : à rejouer (`-Dintrusion.zap=true`); le balayage ZAP anonyme d'ADR-0106 (PT-F01) reste le dernier résultat ZAP |

### 6.2 Vulnérabilités trouvées et corrigées

| # | Constat (essai qui l'a prouvé) | Gravité | Correctif | Preuve après correctif |
|---|---|---|---|---|
| V-1 | **SSRF de la fédération** : l'émetteur saisi à l'écran d'exploitation était joint tel quel; `http://127.0.0.1:<port>` admis en production, toute adresse interne en HTTPS, redirections suivies (`ConfigurationFederationTest` › emetteurInterneJamaisJoint) | Moyenne (rôle d'exploitation requis) | `GardeDesAdressesSortantes` sur le client de la fédération : adresses non publiques refusées, redirections non suivies; `telesoin.federation.reseaux-internes-permis` vrai seulement en `dev` et `test-postgres` | Le service interne reçoit 0 requête; témoin à 1 avec les réseaux permis |
| V-2 | **Pannes 500 sur entrées hostiles** : identifiant texte non UUID, élément répété (`IllegalArgumentException`), corps non multipart (`MultipartException`), contrainte de la base — doublon, colonne trop courte (`DataIntegrityViolationException`) : 14 opérations en 500 à la matrice (balayage) | Faible (aucune trace exposée : `include-message: never`) — mais un 500 est une panne qu'un attaquant provoque à volonté et qui pollue la supervision | `GestionnaireErreurs` : 400, 400, 409, en `problem+json`, sans un mot de l'exception | Balayage : 0 panne hors environnement |
| V-3 | **Octet nul (U+0000) dans un texte JSON** : échec du pilote PostgreSQL au cœur de la transaction, 500 (`POST /api/exploitation/modeles-de-parametrage`, charge `DELIMITEURS`) | Faible | `TexteSansCaractereNul` (module Jackson) : refus à la lecture du corps, 400 | Balayage : 0 panne |
| V-4 | **Refus sans en-têtes de sécurité** : refus du pare-feu applicatif de Spring Security (`%25`, `%2F`… encodés) partis en page du conteneur; refus de `FiltreProtectionDesActions` (acte de signature sans preuve fraîche) sans `nosniff` | Faible | `RefusDuPareFeuApplicatif` (400 `problem+json` avec `nosniff`, `DENY`, `no-store`); en-têtes posés par `RefusDeSession.ecrire` | Balayage, `EncadrementDeSessionTest`, `RefusDuPareFeuApplicatifTest` |
| V-5 | **Débordement sur téléphone d'un tableau réservé aux lecteurs d'écran** quand un nom de mesure est long (`table.ts-lecteur-ecran`, 441 px pour 390) — ergonomie, révélé par l'e2e XSS | Hors sécurité | `table.ts-lecteur-ecran { white-space: normal; }` (`styles/base.css`) | e2e XSS 65/65; `mise-en-page.spec.ts` (écrans touchés) 30/30 |
| V-6 | **Écriture au dossier d'un usager d'un autre établissement (C-2026-006)** : la portée du dossier ne jugeait que l'équipe; un compte de B créait une ligne de B rattachée à un usager de A (problème de santé, brouillon de note) — matrice d'autorisation, 2 écritures acceptées | Faible (intégrité; RLS : rien de A lu) | Preuve `UsagerInscrit` exigée côté écriture de la portée (`exigerLEcriture`, actes de soin hors lectures déclarées), port étroit `InscriptionsDesUsagers`, refus `UsagerHorsDeLEtablissement` → 404 (ADR-0155) | Essais unitaires : `PorteeDuDossierTest` › Écriture, `DossierDeSanteTest`, `RedigerUneNoteTest`, `GererLeContenuEducatifTest`, `UsagerInscritTest`; matrice : `ECARTS_CONNUS` vide, **à rejouer avec conteneurs** |

### 6.3 Risques résiduels acceptés ou reportés

| # | Écart | Décision et motif |
|---|---|---|
| R-1 | ~~**C-2026-006**~~ — corrigé (§ 6.2 V-6, ADR-0155) | Retiré des risques résiduels; la matrice n'a plus d'écart connu (`ECARTS_CONNUS` vide) et échoue sur toute écriture de B acceptée sur un usager de A. Balayage PostgreSQL à rejouer pour la preuve de bout en bout |
| R-2 | Page 400 du **connecteur Tomcat** (barre oblique ou contre-oblique encodée dans le chemin) sans `nosniff` | Accepté : page statique, aucun octet de la requête (vérifié par le balayage), servie derrière le relais nginx et la passerelle qui posent les en-têtes `always`; compté au rapport du balayage |
| R-3 | Panne 500 de `POST /api/registre-usagers/index-patient/retenue` dans l'environnement d'essai | Accepté pour l'essai seulement : aucun coffre de clés configuré; la production refuse de démarrer sans coffre (ADR-0060) |
| R-4 | Rebinding DNS entre la vérification de la garde SSRF et la connexion | Accepté : seconde ligne = pare-feu sortant de l'hébergement (fournisseurs déclarés) |
| R-5 | Épinglage de certificat absent sur le mobile (TI-MOB-03) | Accepté : rotation des certificats de l'hébergeur et de l'organisme; `https://` imposé par la configuration gérée, validation TLS du système |
| R-6 | Mots démesurés (sans espace) dans un texte saisi : la mise en page ne les coupe pas partout | Hors sécurité : les charges de l'e2e XSS sont gardées sous 25 caractères par mot; signalé à l'équipe de l'interface |
| R-7 | Témoin positif de la matrice limité à 40 opérations à identifiant (les autres échouent dès la première passe de A, faute de données préalables cohérentes) | Les 585 autres opérations sont éprouvées par B sur des identifiants au hasard; enrichir le jeu d'amorçage du recensement relèverait la couverture BOLA |

### 6.4 Ce qui n'a pas été vérifié ici

- Test d'intrusion par un **organisme qualifié** (critère 16.2, PT-F03) : à faire avant la mise en production.
- **TLS de l'hébergement** réel (PT-F04) : à la mise en service.
- **VinaSign** côté serveur (§ 4.10) : hors de ce dépôt.
- **ZAP actif authentifié** : écrit, démarré, interrompu (hôte saturé) — aucun résultat.
- Couverture JaCoCo par classe mesurée pour `GardeDesAdressesSortantes` seulement; les autres classes de production touchées (`GestionnaireErreurs`, `RefusDeSession`, `RefusDuPareFeuApplicatif`, `TexteSansCaractereNul`, `ConfigurationFederation`) ont leurs essais unitaires, non mesurés ici.
- Flux **HL7/MLLP** et **SFTP I-CLSC** : couverts par leurs essais existants (taille, trames, échappement), non par le balayage HTTP.

## 7. Projet `telesoin-pentest` — filet HTTP vif, interface et mobile (US-640, ADR-0245)

Le présent document couvre le harnais **Java** (ADR-0145), qui balaie l'API sur PostgreSQL réel dans la JVM. Le
projet **`telesoin/telesoin-pentest/`** (US-640, 2026-12-12) le **prolonge sans le remplacer**, sur trois axes que
la JVM ne traverse pas :

- une cible **HTTP vive** — la vraie pile derrière le relais nginx (`http://localhost:4200`, profil `prod`), qui
  éprouve les en-têtes et la CSP **tels qu'ils arrivent au navigateur** ;
- l'**interface Angular** livrée (contrôle statique : puits XSS, CSP servie, cartes source de production, secrets
  en stockage) ;
- l'**application mobile** Expo (coffre chiffré, clé au trousseau, aucun secret en clair, liens profonds).

Tests assertifs `node:test` : chacun **échoue si la vulnérabilité existe**. La **matrice d'autorisation** joue les
**737** opérations de la description OpenAPI (US-637) sous **onze profils** (anonyme + dix rôles incarnés par les
comptes de démonstration), l'attente d'accès étant tirée **ligne à ligne** de `ConfigurationSecurite`. Rejoué en CI
à deux niveaux (statique en porte, dynamique en tâche dédiée ; `.github/workflows/pentest.yml`). Passe du
2026-12-12 : **0 critique/élevé/moyen**, deux constats informatifs (doublon d'en-têtes sur `/api/**`, épinglage
mobile absent — déjà R-5). Détail et rejeu : `telesoin/telesoin-pentest/RAPPORT-TESTS-INTRUSION-2026-12-12.md` et
`PLAN-TESTS-INTRUSION.md`.
