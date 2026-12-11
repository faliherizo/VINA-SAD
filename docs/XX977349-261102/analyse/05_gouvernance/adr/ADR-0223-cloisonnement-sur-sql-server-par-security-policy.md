# ADR-0223 — Cloisonnement sur SQL Server : Security Policy à prédicats sur SESSION_CONTEXT, contexte de session par SGBD

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-b (base de données multi-SGBD, lot b)
- **S'appuie sur** : ADR-0090 (cloisonnement par RLS PostgreSQL, critère 13.9), ADR-0213 (multi-SGBD, SQL Server
  d'abord, couche mince calquée sur `vhp-persistance`), ADR-0003 (isolation des établissements)
- **Plateforme** : `~/project/vhp-socle`, `vhp-persistance` (`ContexteSession`, `ContexteSessionSqlServer`, contrat
  `sqlserver.sql`), lu, non modifié, pas de dépendance
- **Migrations** : Liquibase 270 (journal SQL Server : `270-cloisonnement-par-security-policy.sql`,
  `270-cloisonnement-en-dernier.sql`); 271 (journal PostgreSQL, politique oubliée par la 258)
- **Attente externe** : aucune

## Contexte et problème

Sur PostgreSQL, le cloisonnement des établissements tient dans la base (ADR-0090) : la migration 130 crée les
fonctions `telesoin_etablissement_lisible` / `_inscriptible` et la politique `cloisonnement_par_etablissement`, posée
par `telesoin_cloisonner` sur chaque table qui porte une colonne `etablissement` (75 occurrences dans 37 migrations,
inventaire 19). `CloisonnementDeLaBase` pose, à chaque emprunt de connexion, `set role` et deux variables de session.
Cette classe parlait PostgreSQL en dur (`set_config`, `estPostgres`).

ADR-0213 a reporté au lot b la traduction SQL Server. Il faut décider :

1. comment la portée passe dans la session SQL Server, et comment le code choisit la bonne langue sans condition
   sur le SGBD;
2. la forme des prédicats et de la politique SQL Server;
3. comment chaque table cloisonnée de PostgreSQL reçoit son équivalent, alors que le journal SQL Server part du
   schéma actuel, module par module (ADR-0213, Q2), et qu'aucun module à colonne `etablissement` n'y est encore porté;
4. ce qui tient lieu du rôle sans `BYPASSRLS`.

## Options considérées

### Q1. Portée dans la session

1. **Une condition dans `CloisonnementDeLaBase`** selon le produit de la connexion.
2. **Un port `ContexteSession`**, une implantation par SGBD (`ContexteSessionPostgres`, `ContexteSessionSqlServer`),
   choisie par la configuration (`telesoin.persistance.sgbd`) dans un catalogue; `CloisonnementDeLaBase` lui délègue.
3. **Ajouter la pose de portée à `DialecteSql`.**

### Q2. Prédicats SQL Server

- **A.** Une fonction par table, à la façon des politiques générées.
- **B.** Deux fonctions inline schemabound (`etablissement_lisible`, `etablissement_inscriptible`), même règle que les
  fonctions PostgreSQL, lisant `SESSION_CONTEXT(N'telesoin.etablissement')` et `N'telesoin.contournement'`; une
  politique unique `telesoin_cloisonnement.cloisonnement_par_etablissement`.

### Q3. Tables couvertes

- **a.** Traduire maintenant les 37 migrations à politique, donc créer sur SQL Server les tables qu'elles visent.
- **b.** Une procédure `telesoin_cloisonnement.cloisonner` (l'équivalent de `telesoin_cloisonner`), appelée par chaque
  fichier porté.
- **c.** La procédure, plus un **balayage joué à chaque mise à jour, en dernier dans le journal** (`runAlways`), qui
  cloisonne toute table à colonne `etablissement`, comme le balayage de la 130.

### Q4. Équivalent du rôle sans `BYPASSRLS`

- `execute as user` à chaque emprunt, puis `revert` au retour au pool.
- **Aucun changement d'identité** : une Security Policy s'applique à tout utilisateur, propriétaire compris. Un rôle de
  base `telesoin_application` (lecture et écriture sur `dbo`, refus sur `telesoin_cloisonnement` et sur le journal
  Liquibase), sans `ALTER ANY SECURITY POLICY`.

## Décision

**Q1 : option 2.** `ContexteSession` (`sgbd()`, `ouvrir(connexion, portée)`) reprend le port de `vhp-persistance`.
`CatalogueDesContextesDeSession.livres(rôle).pour(Sgbd)` rend celui du SGBD configuré; `ConfigurationDuCloisonnement`
le passe à `CloisonnementDeLaBase`. Une connexion à une autre base (H2 du poste de développement) ne reçoit rien,
comme avant : la comparaison se fait au nom de produit du SGBD du contexte, non plus à « PostgreSQL » en dur. L'option 3
est écartée : la pose de portée dépend de `PorteeDeLaBase`, du cloisonnement, que le paquet `sgbd` n'a pas à connaître,
et `DialecteSql` du socle ne la porte pas non plus. L'option 1 est la condition que la DIP interdit.

- PostgreSQL : `set_config('role' | 'telesoin.etablissement' | 'telesoin.contournement')`, **inchangé**.
- SQL Server : `sys.sp_set_session_context` sur les deux mêmes clés, `@read_only = 0` (la connexion retourne au pool);
  une valeur vide est posée nulle.

**Q2 : option B.** Les prédicats reprennent la règle de la 130 et la liste des contournements de la 167, qui est celle
de `MotifDeContournement`. Prédicats posés par table :

| Prédicat | Fonction | Équivalent PostgreSQL |
|---|---|---|
| filtre | `etablissement_lisible` | `using` |
| blocage après insertion | `etablissement_inscriptible` | `with check` |
| blocage avant et après mise à jour | `etablissement_inscriptible` | `using` + `with check` |
| blocage avant suppression | `etablissement_inscriptible` | `using` |

Le blocage **avant suppression** rend SQL Server plus strict que PostgreSQL sur un seul point : une ligne commune
(sans établissement) ne peut y être supprimée que sous un contournement, ce que dit déjà le commentaire de la 130
(« seul un contournement les écrit »). Sur PostgreSQL, la politique `for all` laisse la suppression d'une ligne commune
à tout établissement. Ce cas est tenu hors du contrat commun, et laissé à PostgreSQL tel quel (aucun changement de
comportement exigé par ce lot).

**Q3 : option c.** L'option a reviendrait à porter tout le schéma, objet des lots d à g. La procédure `cloisonner`
valide la table par le catalogue (`sys.tables`, `sys.columns`) et compose l'instruction par `quotename` : seuls des
identifiants du catalogue entrent dans le SQL dynamique. Le balayage (`270-cloisonner-toute-table`, `runAlways`) est
inclus en dernier dans `db.changelog-sqlserver.yaml` : toute table qu'un module porté créera plus haut sera cloisonnée
sans que son fichier ait à le demander. `CloisonnementSurSqlServerTest` échoue sur toute table à colonne
`etablissement` qui n'aurait pas ses cinq prédicats.

**Q4 : aucun changement d'identité.** `execute as` exigerait un `revert` fiable au retour au pool et un droit
d'emprunt d'identité, pour un gain nul : la politique vise déjà l'administrateur (vérifié par essai, `sa` compris). Le
rôle `telesoin_application` est créé par la 270; l'exploitation y ajoute l'utilisateur contenu d'Azure SQL.

## Vérification

- **Contrat commun** `ContratDuCloisonnementDeLaBase` (12 essais), joué sur PostgreSQL 16 (`CloisonnementSurPostgresTest`,
  par la configuration de l'application) et sur SQL Server 2022 (`CloisonnementSurSqlServerTest`) réels : lecture
  sans filtre limitée à l'établissement, insertion, modification, suppression et déplacement vers un autre
  établissement refusés, ligne commune lisible mais non inscriptible, refus par défaut sans contexte, chaque
  contournement de l'inventaire et refus d'une valeur hors inventaire, portée non transmise par le pool, restriction
  dans une transaction, identité authentifiée et super-administration, 64 emprunts concurrents sur quatre
  établissements.
- **Propre à SQL Server** (6 essais) : toute table à colonne `etablissement` a ses cinq prédicats et la politique est
  active et schemabound; le journal cloisonne une table nouvelle à sa prochaine mise à jour; la procédure refuse une
  table sans `etablissement`; le refus vient du prédicat de blocage, non d'un droit manquant; le rôle applicatif ne
  peut ni lever la politique ni écrire au journal Liquibase; l'administrateur sans contexte ne lit rien.

## Conséquences

**Positives**

- PostgreSQL ne change pas : même instruction de session, même journal (hors 271, qui comble un oubli), mêmes essais
  `CloisonnementEnProfondeurSurPostgresTest`.
- Le choix du SGBD reste une donnée de configuration jusque dans le cloisonnement; ajouter Oracle (US-609-i), c'est
  ajouter `ContexteSessionOracle` au catalogue et sa VPD au journal Oracle.
- Une table portée vers SQL Server est cloisonnée par construction, et l'essai le vérifie.

**Négatives et dettes**

- La liste des contournements est écrite trois fois : `MotifDeContournement`, `telesoin_contournement_admis` (167) et
  les deux prédicats de la 270. Le contrat d'isolation essaie chaque motif sur les deux SGBD : un motif ajouté à
  l'énumération sans sa migration fait échouer l'essai.
- `GardeDuCloisonnement` (refus de démarrer une connexion qui échappe à la RLS) ne vise encore que PostgreSQL. Sa
  version SQL Server (politique active, rôle sans `ALTER ANY SECURITY POLICY`) vient avec le démarrage complet
  (US-609-g).
- Les adaptateurs qui posent eux-mêmes une variable de session PostgreSQL (`EffaceurDeDonneesJdbc`,
  `EpurateurDuJournalJdbc`, inventaire 19) restent à porter avec leur module (US-609-f).
- Les migrations Liquibase jouées sur SQL Server hors de l'application (essais) n'ouvrent pas le contournement
  `migration` : sans conséquence tant qu'elles n'écrivent pas de données dans une table cloisonnée.

## Correctif relevé en passant

`CloisonnementEnProfondeurSurPostgresTest` a relevé sur `develop` une table sans politique :
`gabarit_de_note_retrait` (258, US-615). La 271 lui applique `telesoin_cloisonner`, sans effet si une autre branche
l'a déjà fait.
