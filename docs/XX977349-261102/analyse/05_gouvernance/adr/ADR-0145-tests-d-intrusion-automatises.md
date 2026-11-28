# ADR-0145 — Tests d'intrusion automatisés : balayage piloté par l'OpenAPI, matrice d'autorisation, XSS rendu, ZAP authentifié, garde SSRF

- **Statut** : Accepté
- **Date** : 2026-11-27
- **Exigences** : Devis **16.2** (filet automatisé, le test par un organisme qualifié reste à faire), **16.4**,
  **18.8**, **18.9**, **18.12**, **19.2**
- **S'appuie sur** : ADR-0025 (fédération OIDC), ADR-0096 (API d'échange externe), ADR-0106 (porte de sécurité de la
  chaîne de livraison : Trivy, npm audit, Dependency-Check, ZAP), ADR-0126 (webhooks VinaSign)
- **Plan et résultats** : [25_tests_d_intrusion.md](../25_tests_d_intrusion.md); registre antérieur des cas PT-A à
  PT-F : [02_architecture/13_tests_d_intrusion.md](../../02_architecture/13_tests_d_intrusion.md)
- **Stories** : US-540 (balayage d'injection), US-541 (matrice d'autorisation), US-542 (SSRF, jetons altérés),
  US-543 (XSS rendu, ZAP authentifié)
- **Migration** : aucune (Liquibase 197 réservée, **non utilisée**)

## Contexte et problème

Les essais d'intrusion existants (PT-A à PT-E, `IntrusionHttpSurPostgresTest`) étaient **choisis à la main** : quinze
attaques sur une dizaine d'adresses, sur une API qui en compte près de cinq cents. Une adresse ajoutée demain n'entrait
dans aucun essai d'intrusion tant que quelqu'un ne pensait pas à l'y inscrire, et l'autorisation de chacune ne
reposait que sur les essais de son propre module. ZAP (ADR-0106) balayait l'API **anonymement** : derrière la porte,
rien n'était attaqué. Il fallait une preuve qui **suive le code** et qui couvre chaque opération, chaque entrée et
chaque identité, rejouable en CI.

## Décisions

1. **L'inventaire est la description OpenAPI servie par l'API elle-même** (`/api/openapi`, lue par un compte
   d'intégration). Aucune liste d'adresses maintenue à la main : une opération ajoutée entre d'elle-même dans le
   balayage. Les références (`$ref`), `allOf`, `oneOf`/`anyOf`, tableaux, dictionnaires et multipart sont résolus pour
   composer des corps complets.
2. **Balayage d'injection** (`BalayageDesPointsDEntreeSurPostgresTest` › `injections`), en configuration de
   production sur PostgreSQL réel : chaque opération × dix charges **détectables** (SQL booléenne, union, empilée avec
   `pg_sleep` et `DROP TABLE`, XSS, traversée, formule de tableur, expressions `${}`/`#{}`/`{{}}`, commande du système
   avec fichier témoin, délimiteurs HL7/CRLF/NUL, texte de 20 000 caractères) dans **chaque** paramètre de chaîne et
   **chaque** champ de corps, plus une requête de confusion de types et des champs d'assignation de masse
   (`etablissement` d'un autre établissement, `roles`, `auteur`); puis une **seconde passe** relit toutes les lectures
   pour voir les charges stockées ressortir. Les identifiants réels de l'attaquant, recensés à une première passe,
   remplissent les paramètres d'identifiant : les charges atteignent les cas d'utilisation, pas seulement la
   conversion des paramètres. Contrôles : aucune 500/502/504, aucune fuite technique (SQL, pile, classe), le marqueur
   de l'autre établissement jamais lu, `1787569` (1337²) jamais calculé, aucun fichier témoin, la table `usager`
   intacte, les lignes de l'autre établissement inchangées dans **toutes** les tables cloisonnées (lues hors RLS),
   aucune charge servie en HTML, aucune cellule CSV commençant par la formule, `nosniff` sur chaque réponse.
3. **Matrice d'autorisation** (même classe, › `matriceDAutorisation`) : chaque opération × {anonyme, compte sans
   habilitation (proche aidant sans lien), compte tout-habilité d'un **autre établissement**}, ce dernier rejouant à
   l'identique les requêtes que l'attaquant a réussies sur **ses** ressources réelles (témoin positif compté).
   Exigence : 401/403/404, ou 2xx **sans rien lire** (ni marqueur, ni identifiant de l'établissement visé) pour une
   lecture; jamais 2xx pour une écriture. Les opérations publiques et celles ouvertes à tout compte sont **énumérées
   dans l'essai**, chacune avec sa justification : une ouverture nouvelle fait échouer l'essai tant qu'elle n'y est pas
   inscrite et justifiée.
4. **Exclusions des injections seulement**, énumérées : session, second facteur, questions de récupération,
   changement de mot de passe du compte attaquant — une charge y verrouillerait ou désactiverait le compte et le reste
   du balayage ne prouverait plus rien. La matrice les couvre; leurs essais d'intrusion dédiés existent (PT-A).
5. **XSS rendu** (`telesoin-ui/e2e/scenarios/intrusion-xss.spec.ts`) : chaque réponse JSON reçue par la page a ses
   champs de texte libre empoisonnés au vol (six charges, dont `javascript:`, `<iframe srcdoc>` et un gabarit Angular);
   chaque écran est rendu aux quatre largeurs sous la **politique de contenu lue dans `politique-contenu.conf`**.
   Exigence : `window.__xss` jamais défini, aucun dialogue, aucun élément actif injecté, aucune violation CSP, aucun
   débordement, axe-core sans violation.
6. **ZAP actif et authentifié** (`BalayageZapSurPostgresTest`, sur demande `-Dintrusion.zap=true`) contre l'API
   démarrée par l'essai, session ajoutée à chaque requête par le *replacer* de ZAP, mêmes règles d'abaissement que la
   porte de la chaîne de livraison (`zap-regles.tsv`).
7. **Garde des adresses sortantes** (`GardeDesAdressesSortantes`, correctif de la faille SSRF trouvée, § Constats) :
   posée sur le client HTTP de la fédération, elle refuse toute requête vers une adresse non publique (bouclage, toute
   adresse, lien local, RFC 1918, RFC 6598, unique locale IPv6, multidiffusion) et ne suit aucune redirection. Ouverte
   seulement par `telesoin.federation.reseaux-internes-permis=true`, posé dans les profils `dev` et `test-postgres`.
8. **Jetons OAuth altérés** (`JetonsExternesAlteresTest`) : `alg: none`, HS256, charge modifiée, signature tronquée ou
   étrangère, clé embarquée (`jwk`) ou désignée (`jku`) — chacune construite à partir d'un jeton valide.

## Constats

- **SSRF de la fédération (moyen; exige le rôle d'exploitation)** : l'émetteur d'un fournisseur d'identités, saisi à
  l'écran d'exploitation, était joint tel quel. La règle du domaine admet `http://localhost` et `http://127.0.0.1`
  (pour les essais) **en production aussi**, et toute adresse interne en HTTPS; le client suivait les redirections.
  Un compte d'exploitation pouvait donc faire joindre par le serveur l'actionneur local, le service de métadonnées du
  nuage ou un service interne. Preuve : `ConfigurationFederationTest` › `emetteurInterneJamaisJoint` (le service local
  reçoit zéro requête; témoin : une avec les réseaux internes permis). Corrigé par la décision 7.
- Les autres constats du balayage et de la matrice, et leur correction, sont consignés au § 6 du plan.
- **Note (2026-11-27) — C-2026-006 corrigé par ADR-0155** : l'écriture au dossier d'un usager d'un autre
  établissement, que la matrice rapportait comme écart connu (2 écritures acceptées), exige désormais la preuve
  d'inscription de l'usager dans l'établissement de la session (404 sinon). La liste `ECARTS_CONNUS` de la matrice est
  vide : tout succès de ce genre la fait échouer. Le balayage PostgreSQL reste à rejouer pour en apporter la preuve.

## Options écartées

- **Liste d'adresses maintenue à la main** (prolonger `IntrusionHttpSurPostgresTest`) : c'était l'état antérieur; elle
  prend du retard sur le code par construction.
- **ZAP seul** : il ne connaît ni les établissements ni les rôles; il ne peut pas prouver qu'une donnée d'un autre
  établissement n'est pas lue (BOLA), ni qu'une ligne n'a pas été créée ailleurs. Gardé en regard indépendant.
- **Schemathesis / RESTler** (fuzzing piloté par l'OpenAPI) : outillage Python ou .NET de plus dans la chaîne, et les
  mêmes limites que ZAP sur le cloisonnement; le balayage maison réutilise le contexte Spring et PostgreSQL déjà
  démarrés par les essais.
- **Interdire `http://localhost` dans le domaine** (`ConfigurationDeFederation`) : casse les essais du fournisseur
  simulé, et ne ferme pas les adresses internes en HTTPS ni les redirections. La garde vit dans l'adaptateur réseau,
  là où l'adresse est résolue.
- **Épinglage de certificat sur le mobile** : écarté (risque résiduel § 6 du plan) — rotation des certificats de
  l'hébergeur et de l'organisme, risque de verrouiller l'application; la validation TLS du système et l'adresse
  `https://` imposée par la configuration gérée restent.

## Conséquences

- Toute nouvelle opération est attaquée et soumise à la matrice dès sa première exécution des essais, sans
  inscription; une ouverture sans session ou à tout compte doit être justifiée dans l'essai.
- Le balayage dure quelques minutes (voir le § 6 du plan pour la durée mesurée) : il tourne avec les essais
  PostgreSQL de `telesoin-bootstrap`. ZAP actif reste sur demande (15 à 40 minutes).
- Un déploiement qui joindrait un fournisseur d'identités sur un réseau privé doit poser
  `TELESOIN_FEDERATION_RESEAUX_INTERNES_PERMIS=true` en connaissance de cause.
- **Ne remplace pas** le test d'intrusion par un organisme qualifié exigé par le critère 16.2 (PT-F03), qui reste à
  faire avant la mise en production.
