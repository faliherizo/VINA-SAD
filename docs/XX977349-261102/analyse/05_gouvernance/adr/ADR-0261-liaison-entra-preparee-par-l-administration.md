# ADR-0261 — Liaison Entra ID préparée par l'administration de l'établissement

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Story** : US-629, suite (critères 18.1, 18.8, 18.12; [`entra-id.md`](../../entra-id.md) partie A, point 1)
- **Amende** : ADR-0249 (limite « une personne dans deux établissements du même locataire »)
- **S'appuie sur** : ADR-0025 (fédération OIDC par établissement), ADR-0158 (identité stable `iss` + `sub`),
  ADR-0244 (identifiant de connexion unique sur la plateforme), ADR-0007 (paramètres dynamiques)
- **Migrations** : Liquibase 392 (PostgreSQL), 397 (SQL Server)
- **Attente externe** : ⛔ essai sur un vrai locataire Entra ID de l'organisme (inchangée depuis ADR-0249)

## Contexte et problème

Depuis ADR-0249, plusieurs établissements peuvent déclarer le même locataire Entra ID. Chacun lie ses propres comptes,
et la liaison est unique par (établissement, émetteur, sujet). La première connexion retrouve le compte par la
revendication de rattachement configurée, l'UPN par exemple.

L'identifiant de connexion est unique sur toute la plateforme (ADR-0244). Une personne qui travaille dans deux
établissements a donc deux comptes, d'identifiants distincts, alors qu'elle n'a qu'un UPN. La revendication retrouve
le compte du premier établissement, jamais celui du second. ADR-0249 a consigné cette limite et proposé une liaison
préparée par l'administration.

Il faut que cette personne garde **un seul sujet** Entra ID et reçoive une affectation dans chaque établissement, sans
que l'un des deux établissements puisse agir sur les comptes de l'autre.

## Décision

**L'administration de l'établissement prépare la liaison d'un compte qu'elle gère.** Permission `identite.comptes.gerer`
(rôle `ROLE_TS_ADMINISTRATION`), refus par défaut. Elle saisit, pour un compte de **son** établissement :

- l'identifiant d'objet Entra ID (`oid`, un GUID) de la personne, lu dans le centre d'administration Microsoft Entra;
- ou, à défaut, le sujet attendu (`sub`).

L'émetteur et le locataire sont ceux du fournisseur déclaré pour l'établissement. Sans fournisseur déclaré, la
préparation est refusée.

**La première connexion confirme la liaison au lieu de la chercher.** Quand aucune liaison n'existe pour
(établissement, émetteur, sujet), `SeConnecterParFederation` cherche une liaison préparée ouverte, non échue, que
l'identité attestée vérifie :

- même émetteur (barre finale ignorée);
- même locataire que celui déclaré (`tid` du jeton);
- même `oid` (attribut du jeton), et même sujet s'il a été saisi.

Une seule doit concorder, sinon la voie ordinaire (revendication de rattachement) s'applique. La liaison préparée est
alors consommée : la vraie liaison institutionnelle est créée avec le sujet du jeton, et la liaison préparée est close
`CONSOMMEE`. Le journal de la connexion le dit (« liaison institutionnelle préparée confirmée »).

**Garde-fous, tenus par le domaine et l'application** (exceptions typées, messages `refus_fr` / `refus_en`) :

| Règle | Refus |
|---|---|
| Une seule liaison préparée ouverte par compte | `liaison-deja-preparee` (et index unique partiel en base) |
| Jamais pour un compte déjà lié à ce fournisseur | `compte-deja-lie` |
| Jamais pour une identité qui ouvre déjà un autre compte de l'établissement | `identite-deja-liee` |
| Jamais une identité attendue pour deux comptes du même établissement | `identite-deja-attendue` |
| Jamais un compte d'un autre établissement | 404 « Compte introuvable. » |
| `oid` au format GUID (minuscules) | `objet-entra-guid` |
| À la connexion, jamais un compte désactivé ou déjà lié | refus de la connexion fédérée, journalisé |

**Cycle de vie.** Une liaison préparée est ouverte, puis close une fois : `CONSOMMEE` (première connexion), `REVOQUEE`
(par l'administration) ou `ECHUE`. L'échéance est un paramètre dynamique du module `identite`,
`liaisonPrepareeJours` (30 jours par défaut, de 1 à 90). Une liaison échue n'est plus jamais consommée; elle est close
`ECHUE` dès qu'une nouvelle préparation la croise. La préparation et la révocation sont journalisées
(`ActeJournalise.PREPARER_UNE_LIAISON_INSTITUTIONNELLE`). Horloge et identifiants sont injectés.

**Persistance.** Table `liaison_preparee` cloisonnée (RLS sur PostgreSQL, politique de sécurité sur SQL Server), par
Spring Data JPA sans requête native. Les deux schémas sont tenus à parité.

**Opérations** (sous `/api/administration/comptes`, toutes appelées par l'écran Comptes) :

| Opération | Rôle |
|---|---|
| `GET /liaisons-preparees` | Liaisons en attente de l'établissement (étiquette de la liste) |
| `GET /{identifiant}/liaison-institutionnelle` | État du compte : lié, liaison en attente, ou rien |
| `POST /{identifiant}/liaison-preparee` | Préparer (201) |
| `POST /{identifiant}/liaison-preparee/revocation` | Révoquer (204) |

**Interface.** Écran Comptes : bouton « Liaison Entra ID — {compte} », fenêtre « Préparer la liaison Entra ID » avec
validation du GUID et l'endroit où lire l'`oid`; liaison en attente affichée avec son échéance, révocable; étiquette
« Liaison Entra ID en attente » dans la liste.

## Options écartées

- **Identifiant suffixé (`upn@etablissement`)** : déjà écarté par ADR-0249. Convention inventée, invisible pour
  l'organisme.
- **Un compte unique partagé par deux établissements** : contredit le cloisonnement par établissement (RLS, politique
  de sécurité). Les rôles, le journal et la désactivation d'un établissement toucheraient l'autre.
- **Revendication de rattachement différente par établissement** (`employeeId`, attribut d'extension) : exige que
  l'organisme maintienne dans Entra ID un attribut propre à Télésoin, par établissement. Reste possible par la
  configuration, sans remplacer la liaison préparée.
- **Préparation par l'exploitation de la plateforme** : l'exploitant ne gère pas les comptes des établissements; la
  personne qui connaît l'affectation est l'administration de l'établissement.
- **Identifier par `oid` au lieu de `sub`** : déjà écarté par ADR-0249. L'`oid` sert ici à **reconnaître** la
  personne une seule fois; l'identité conservée reste `iss` + `sub`.
- **Liaison préparée sans échéance** : un `oid` mal saisi resterait une porte ouverte indéfiniment.

## Conséquences

- Liquibase 392 (PostgreSQL) et 397 (SQL Server) : table `liaison_preparee`, index unique partiel « une ouverte par
  compte », contraintes d'identité, d'échéance et d'issue.
- Quatre nouvelles opérations, inscrites à l'inventaire des fonctions offertes, à l'instantané OpenAPI et au plan
  d'inventaire JMeter.
- `SeConnecterParFederation` reçoit le dépôt des liaisons préparées. Sans liaison préparée, rien ne change.
- Guide d'adhésion de l'organisme : étape de l'administration de l'établissement pour une personne affectée à deux
  établissements.
- La personne garde un seul sujet Entra ID; chaque établissement garde son compte, ses rôles et son journal.
- ⛔ L'essai sur un vrai locataire reste à faire à l'implantation, comme pour ADR-0249.
