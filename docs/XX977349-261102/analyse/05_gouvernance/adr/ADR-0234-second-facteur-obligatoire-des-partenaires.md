# ADR-0234 — Second facteur obligatoire des comptes de partenaires, enrôlement guidé à la première connexion

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-624 (critères 8.2 et 8.3; addenda no 3, Q16)
- **S'appuie sur** : ADR-0025 (second facteur imposé, sessions limitées à l'enrôlement), ADR-0047 (portail partenaire),
  ADR-0096 (API d'échange externe), ADR-0141 (règles par type de prestataire), ADR-0229 (persistance)
- **Migrations** : PostgreSQL 350, SQL Server 351 (pendant); aucun changeset appliqué modifié
- **Attente externe** : aucune

## Contexte et problème

L'addenda no 3 (Q16) précise que les comptes des partenaires externes sont **gérés dans la solution**, hors du
service institutionnel d'identité, et que **l'authentification multifacteur y est obligatoire**. Jusqu'ici :

- le second facteur était une règle **par type** de prestataire (`ReglesDuTypeDePartenaire.secondFacteurExige`, un
  booléen), qu'un type pouvait laisser à faux; la reprise de l'existant (Liquibase 192) l'avait mise à faux partout;
- l'enrôlement imposé à la connexion (ADR-0025 : session limitée à `/api/session`, `/api/second-facteur`, langue et
  libellés, refus `second-facteur-a-enroler` partout ailleurs) ne visait que les comptes privilégiés et les accès
  locaux autorisés : un partenaire sans facteur ouvrait une session ordinaire, puis le portail le refusait — ou
  l'admettait si son type n'exigeait rien;
- l'écran d'enrôlement offrait « Continuer » avant toute activation.

Le seul second facteur de la plateforme est le code temporel d'une application d'authentification (TOTP,
`SecondFacteur`, codes de secours, verrouillage après échecs). Aucun nouveau facteur n'est nécessaire.

## Options considérées

### Q1. Où porter l'obligation

1. **Garder le booléen par type et le forcer à vrai à la publication.** Le type continuerait de pouvoir *dire*
   « aucun » : une donnée reprise, une version ancienne ou un client d'API qui l'écrit rouvrirait la question.
2. **Retirer le réglage par type.** Simple, mais ferme la porte à un facteur plus fort exigé d'un type (clé
   matérielle pour un type qui manipule plus de renseignements, par exemple).
3. **Remplacer le booléen par une énumération des facteurs, sans valeur « aucun »** (`SecondFacteurExige`, une valeur
   aujourd'hui : `APPLICATION_D_AUTHENTIFICATION`), et imposer l'enrôlement par le rôle à la connexion. *Retenue* : le
   type nomme le facteur; il ne peut pas l'écarter, parce que la valeur n'existe pas. Une valeur absente se lit comme
   le facteur de la plateforme; une valeur inconnue (« AUCUN ») est refusée par le cas d'utilisation et par la
   lecture en base.

### Q2. À la connexion : enrôlement imposé ou refus

1. **Refuser la connexion** d'un partenaire sans facteur. Le partenaire ne pourrait jamais en enrôler un : seul
   l'intéressé inscrit le sien (ADR-0025), aucune administration ne le fait à sa place.
2. **Session limitée à l'enrôlement** (mécanisme d'ADR-0025), étendue au rôle `ROLE_TS_PARTENAIRE`. *Retenue* : c'est
   l'« enrôlement guidé à la première connexion » demandé, et le serveur refuse toute autre adresse — l'écran n'a
   aucun raccourci à surveiller.

### Q3. La suspension datée de l'exploitation

La suspension (au plus 14 jours) dispense de l'enrôlement imposé quand l'écran d'inscription est en panne. Pour le
partenaire, *retenu* : **aucune dispense** (`PolitiqueDAuthentification.imposeSansDispense`). Son portail exige de
toute façon un facteur actif : une session ouverte sans lui ne servirait qu'à l'enrôler, et Q16 ne prévoit pas
d'exception. Seuls les profils de développement et d'essai lèvent l'obligation (`second-facteur-impose: false`), comme
pour tout compte; le profil `prod` refuse de démarrer ainsi.

### Q4. Les versions déjà publiées qui n'exigeaient aucun facteur

Les règles par type sont **en ajout seul** (Liquibase 191, déclencheurs) : réécrire une version publiée est exclu.

1. **Relire seulement** les anciennes versions avec le facteur de la plateforme. Juste à l'exécution, mais la version
   en vigueur dirait encore « aucun » à qui lit la base.
2. **Publier par-dessus**, pour chaque type dont la version en vigueur portait `secondFacteurExige: false`, une
   version suivante signée « plateforme », identique sauf le second facteur, motivée par Q16. *Retenue*, avec la
   relecture de l'option 1 en défense : l'historique dit ce qui était publié et quand cela a changé.

## Décision

- **Domaine** : `SecondFacteurExige` (énumération sans « aucun ») remplace le booléen de `ReglesDuTypeDePartenaire`;
  `exigerLesConditionsDAcces` et `accesPermis` exigent un facteur actif **quel que soit le type** (refus
  `refus.domaine.partenaire.second-facteur-obligatoire-aux-partenaires`). `PolitiqueDAuthentification` impose le
  second facteur au rôle `ROLE_TS_PARTENAIRE` (`imposeLeSecondFacteur`) et sans dispense (`imposeSansDispense`).
- **Application** : `ReglesDeConnexion.imposeLeSecondFacteur` ignore la suspension pour le partenaire; la connexion
  rend `secondFacteurAEnroler` et la session reste limitée à l'enrôlement jusqu'à la confirmation du facteur.
  `AdministrerLesReglesDesTypes` exige un `secondFacteur` nommé, refuse toute valeur hors de l'énumération. Le retrait
  du facteur par l'intéressé reste refusé (facteur imposé); l'administration peut le réinitialiser (appareil perdu),
  et le compte enrôle de nouveau à sa connexion suivante.
- **API** : `POST /api/administration/regles-des-types-de-partenaires/{type}/versions` reçoit `secondFacteur`
  (chaîne, obligatoire) au lieu de `secondFacteurExige`; les vues rendent `secondFacteur`.
- **API d'échange externe** (ADR-0096) : le client emprunte un compte au seul rôle partenaire; le portail exige que ce
  compte ait un second facteur actif. Un jeton OAuth seul n'ouvre donc rien tant que la personne responsable du compte
  n'a pas enrôlé son facteur.
- **Persistance** : le JSON figé porte `secondFacteur`; `secondFacteurExige` des versions antérieures est ignoré à la
  lecture et relu comme le facteur de la plateforme. Aucun nouveau dépôt : `DepotReglesDesTypesJdbc` n'est modifié que
  dans son format figé (ADR-0229 : aucune nouvelle persistance JdbcTemplate).
- **Migrations** : 350 (PostgreSQL, `jsonb`) et 351 (SQL Server, `json_modify`) publient la version suivante des
  types concernés (signée `plateforme`, motif citant Q16 et cet ADR) et mettent à jour la description de la colonne
  `regles`. Idempotentes : rejouées, elles ne trouvent plus de version en vigueur à `false`.
- **Interface** : l'écran des règles par type ne propose plus de case « exiger un second facteur »; il nomme le facteur
  exigé et dit qu'il ne s'écarte pas. L'écran `/second-facteur-requis` explique l'obligation au partenaire dans ses
  mots, numérote les quatre étapes (installer, activer, confirmer, noter les codes de secours), ne montre « Continuer »
  qu'une fois le facteur actif et les codes notés, et n'offre pas le retrait d'un facteur imposé. Cibles de 44 px.

## Vérification

- Domaine : `ReglesDuTypeDePartenaireTest`, `PolitiqueDAuthentificationTest` (100 % lignes et branches).
- Application : `ReglesParTypeApplicationTest`, `ConnexionLocaleLimiteeTest` (partenaire sans et avec facteur),
  `SuspensionDuSecondFacteurTest` (aucune dispense); BDD US-624 CE-01 à CE-07 et US-534 CE-04.
- PostgreSQL : `ReglesDAuthentificationSurPostgresTest.partenaireConduitALEnrolement` — connexion d'un partenaire sans
  facteur, **toutes** les adresses de l'application hors enrôlement éprouvées (403 `second-facteur-a-enroler`), puis
  enrôlement par l'API et session levée; `ReglesDesTypesSurPostgresTest.secondFacteurObligatoire` — la 350 bornée à un
  établissement, rejouée deux fois, sans réécrire de version.
- Interface : Karma `second-facteur-requis.spec.ts`, `regles-des-types-de-partenaires.spec.ts`; e2e
  `second-facteur-des-partenaires.spec.ts` (cas `.cas.md`, données JSON) — enrôlement guidé de Julie, code refusé,
  codes de secours, « Continuer » à la fin seulement; axe-core, focus visible, aucun débordement ni recouvrement et
  cibles de 44 px de 320 à 1680 px — et `regles-des-types-de-partenaires.spec.ts` (aucune case pour écarter le facteur).
- Documentation : OpenAPI (`DemandeRegles.secondFacteur`, `VueRegles.secondFacteur`), aide des partenaires (fr, en) :
  étape « Activer votre second facteur » du portail, règles par type.
- Essais : les comptes de partenaires des fixtures reçoivent un facteur actif (`ReglesOuvertesDEssai.secondFacteurActif`),
  comme la connexion l'aurait imposé; la règle n'est pas assouplie pour eux.

## Conséquences

- Positives : 8.3 n'a plus d'écart sur Q16; aucun réglage, aucune donnée reprise ni aucun client d'API ne peut ouvrir
  un compte de partenaire sans second facteur; l'historique des règles dit quand et pourquoi l'obligation est venue.
- Négatives : chaque partenaire déjà en service doit enrôler son facteur à sa prochaine connexion (annonce à prévoir
  à l'implantation); un compte emprunté par un client de l'API externe doit avoir été enrôlé par la personne qui en
  répond avant que le jeton serve.
- Neutres : un facteur plus fort s'ajoutera comme une valeur de `SecondFacteurExige`, avec sa vérification; la
  persistance des règles par type passera à Spring Data JPA avec le lot h du module partenaires, format figé inchangé.
