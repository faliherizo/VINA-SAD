# ADR-0259 — Requêtes analytiques du lot h-12b en HQL 6, SQL par SGBD en dernier recours

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Story** : US-609-h12b (seconde moitié du lot h-12, inventaire 20, § 2.2)
- **Décideur** : l'utilisateur, le 2026-12-13 : « HQL 6, SQL en repli »
- **S'appuie sur** : ADR-0063 (journal des interfaces HL7), ADR-0067 (rapprochement des factures), ADR-0170
  (statistiques I-CLSC), ADR-0213 (multi-SGBD), ADR-0229 (accès ordinaires par Spring Data JPA), ADR-0246 (pas de
  `merge … on k1 or k2`)
- **Migrations** : aucune (394 et 395 restent libres)
- **Attente externe** : aucune

## Contexte et problème

L'inventaire 20 (§ 2.2) laissait à arbitrer trois adaptateurs JDBC dont le SQL n'était pas du JPQL ordinaire, et ne
s'exécutait que sur PostgreSQL :

| Classe | Ce qui bloquait |
|---|---|
| `DepotMessagesDInterfaceJdbc` | Tableau de bord des flux (critère 19.12) : CTE, `count(*) filter (where …)`, `round(avg(extract(epoch from (recu_le - date_du_message)) * 1000) filter (…))`, statut courant par sous-requête `order by … limit 1` construite par le dialecte; journal en ajout seul par upsert « ne rien faire ». |
| `FaitsDeFacturationJdbc` | Rapprochement des factures (critère 9.1, US-616) : version en vigueur d'un service rendu par `distinct on (service_rendu_id) … order by numero desc`, propre à PostgreSQL, avec des `exists` imbriqués. |
| `SourcesICLSCJdbc` | Extraction des statistiques à I-CLSC (critère 2.6) : cinq CTE (`iclsc`, `effectives`, `presents`, `premiers`, `statistiques`) avec `union all`, clés concaténées (`'SRV-VER:' \|\| cast(… as varchar)`). |

La règle de l'ADR-0229 est que seule la couche de sécurité de la base garde du SQL par SGBD. Il fallait choisir, pour
ces trois classes, entre une réécriture HQL 6, des vues créées par migration, ou du SQL par SGBD.

## Options considérées

1. **Vues en base lues par des entités `@Immutable`.** Écartée : une vue par requête et par SGBD (deux migrations
   à tenir en parité, `PariteDuSchemaSurLesDeuxSgbdTest`), des paramètres (période, limite, établissement) qu'une
   vue ne prend pas — il faudrait des fonctions table, propres à chaque SGBD —, et le cloisonnement des vues à
   prouver de nouveau sous la sécurité au niveau des lignes et la Security Policy.
2. **SQL par SGBD pour toutes les requêtes** (paire PostgreSQL / SQL Server dans la couche sécurité, sur le patron
   de `CompteurParFenetreJdbc` et `EffacementSurPostgres` / `EffacementSurSqlServer`). Écartée : aucune de ces
   requêtes ne relève de la liste fermée de l'ADR-0229 (contexte de session, cloisonnement, comptes analytiques,
   destruction, chaîne d'empreintes, compteurs atomiques, schéma tiers); deux textes SQL à tenir d'accord pour
   chaque évolution du métier.
3. **HQL 6 (Hibernate 6.6.53), SQL par SGBD seulement pour une requête qui ne s'y exprime pas (retenue).**

## Décision

Les trois classes passent en Spring Data JPA, sans requête native; **toutes les requêtes s'écrivent en HQL 6, aucune
n'a eu besoin du repli SQL par SGBD**. Rien n'est ajouté à `securite-sgbd.txt`; les trois lignes quittent
`a-arbitrer.txt`, qui, vidé après h-12a, est supprimé.

| Requête | Écriture retenue | Dépôt |
|---|---|---|
| Journal : consigner, relire, rechercher, contenu | Entités `MessageDInterfaceJpa` (la vue étroite `MessageDInterfaceCiteJpa` de h-9 devient l'entité complète) et `TraitementDeMessageJpa`, `@Immutable`; lectures en projection `select new`, sans le contenu chiffré hors de `contenu`; consignation par `existsBy…` puis HQL `insert … on conflict do nothing` (motif h-5, sans `merge`, ADR-0246) | `MessagesDInterfaceRepository`, `TraitementsDeMessageRepository` |
| Statut courant d'un message | Sous-requête corrélée : le traitement de rang `max(rang)` hors doublons, au lieu de `order by rang desc limit 1` | idem |
| Bilan des flux | CTE HQL `with courant as (…)`; `count(*) filter (where …)` (Hibernate le rend en `case` sur SQL Server); délais par `(recu_le - date_du_message) by nanosecond` (`datediff_big(nanosecond, …)` sur SQL Server), somme convertie en `BigDecimal` en base, moyenne et maximum en millisecondes arrondis en Java | `MessagesDInterfaceRepository.bilan` |
| Version en vigueur d'un service rendu | `not exists` corrélé : la version qui vaut et qu'aucune version plus récente qui vaut ne suit, au lieu de `distinct on`; issue et période filtrées en base | `FaitsDeFacturationRepository.realises` |
| Statistiques I-CLSC | Les cinq CTE en HQL 6, `union all` compris; attributs de référentiel par la collection `attributs` (`key()` / `value()`); clés `'SRV-VER:' \|\| lower(cast(id as String))` | `StatistiquesICLSCRepository.enAttente` |

### Rendre les résultats identiques sur les deux SGBD

Le contrat `ContratDesRequetesAnalytiquesEnHql`, joué sur PostgreSQL et SQL Server réels, compare des valeurs exactes.
Ce qui les rend identiques :

- **Délais** : `extract(epoch from …)` n'est pas portable — Hibernate le rend sur SQL Server par
  `datediff_big(second, '1970-01-01', …)`, à la seconde entière, alors que PostgreSQL garde la microseconde. Le délai
  se compte donc en nanosecondes par `by nanosecond`, exact sur les deux (`datetime2(6)` / `timestamp`), et la somme
  passe en `BigDecimal` en base : une moyenne `avg` d'entiers tronque sur SQL Server, et une somme `bigint` y déborde.
  Moyenne et maximum se divisent ensuite en Java, au plus proche (`HALF_UP`, comme le `round` de PostgreSQL sur des
  délais positifs) : 1 000,250 ms et 2 000,750 ms donnent 1 501 ms, et une microseconde, 0 ms.
- **Ordre des flux** : rangés en Java par un `Collator` fr-CA (« adt », « Écho », « iclsc »), comme les groupes du
  rapport des délais au lot h-10; en base, l'ordre suivrait la collation de chaque SGBD.
- **Égalités d'instant** : départagées par la forme textuelle de l'identifiant (`cast(… as String)`), que les deux SGBD
  rangent de même, alors que SQL Server range un `uniqueidentifier` par son dernier groupe d'abord.
- **Clés des statistiques** : `lower(cast(… as String))`, parce que SQL Server rend un `uniqueidentifier` en
  majuscules; les clés restent celles que PostgreSQL produisait (et que `fait_de_lot_iclsc` garde déjà).
- **Premier assigné** (l'intervenant d'une statistique quand l'auteur de la version n'est pas assigné) : celui dont
  l'assignation est la plus ancienne, départagé par la forme textuelle de sa participation. L'ancien SQL prenait
  `min(intervenant)`, un ordre alphabétique des comptes qui dépend de la collation de chaque base (celle de l'instance
  PostgreSQL, `French_100_CS_AS_SC_UTF8` sur SQL Server) dès que les noms portent ponctuation ou majuscules.
  La règle retenue est aussi celle que la documentation de l'adaptateur énonçait : « le premier assigné non retiré ».
- **Énumérations** : les issues et les mécanismes se comparent par paramètres typés (`NatureDeRealisation`,
  `ModeDeConfirmation`), les statuts et directions du journal par leur texte.

## Conséquences

- Plus aucune de ces trois requêtes n'est propre à PostgreSQL : le tableau de bord des flux, le rapprochement et
  l'extraction I-CLSC sont servis sur SQL Server, ce qu'ils n'étaient pas.
- Écarts de comportement :
  - **premier assigné** : assignation la plus ancienne au lieu du premier compte par ordre alphabétique. Une version
    dont la statistique `SRV-VER` serait déjà partie au nom d'un autre premier assigné, mais dont une statistique
    `SRV-PAR` attend encore, pourrait voir l'ancien premier recevoir une `SRV-PAR`; il faut pour cela un auteur non
    assigné, plusieurs assignés et une limite de lot tombée entre les faits d'une même version;
  - un traitement ou une réservation en double est refusé en `DataIntegrityViolationException` (parente de l'ancienne
    `DuplicateKeyException`), comme aux lots h-6 à h-11;
  - le contenu d'un message absent lève toujours `EmptyResultDataAccessException`;
  - les réalisés du rapprochement sont filtrés (issue, période en jour UTC) en base plutôt qu'en Java, et rangés par
    la forme textuelle de leur service rendu; le rapprochement n'en dépend pas.
- Sur SQL Server, seule une course réelle entre deux consignations du même message laisse un `ERROR` au journal
  (refus d'unicité compté zéro); une provenance connue est lue avant, sans erreur.
- `MessageDInterfaceCiteJpa` (h-9) disparaît : `ChangementsDeSituationRepository` lit le type de message par
  `MessageDInterfaceJpa`.
- La règle « HQL d'abord, SQL par SGBD seulement sur limite prouvée d'Hibernate » vaut pour les requêtes analytiques
  à venir; une requête qui y échapperait rejoindrait `securite-sgbd.txt` avec la limite d'Hibernate citée.
