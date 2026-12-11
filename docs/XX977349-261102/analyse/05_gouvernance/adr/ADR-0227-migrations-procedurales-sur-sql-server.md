# ADR-0227 — Migrations procédurales sur SQL Server : inaltérabilité, pseudonyme, comptes de lecture, catalogue

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-f (base de données multi-SGBD, lot f)
- **S'appuie sur** : ADR-0013 (inaltérabilité, chaîne d'empreintes), ADR-0079 et ADR-0098 (exploitation autonome,
  comptes de lecture), ADR-0213 (multi-SGBD), ADR-0222 (vues SAD), ADR-0223 (Security Policy), ADR-0225 (lectures
  portables)
- **Migrations** : SQL Server seulement, `db/sqlserver/` 290 à 293 (`dbms:mssql`, au-dessus de 270); PostgreSQL
  inchangé (aucun changeset appliqué modifié)
- **Attente externe** : aucune

## Contexte et problème

L'inventaire 19 relevait, dans les migrations PostgreSQL, ce qui ne se traduit pas par un type :

- **342 occurrences de déclencheurs dans 77 fichiers**, issues de **56 fonctions plpgsql** « en ajout seul » (041 à
  258) : `before update or delete` qui lève une exception, `before truncate` qui en lève une autre;
- les **fonctions** du schéma `analytique` (`pseudonyme`, `libelle`, `etablissement_du_compte`, `etablissement_lu`,
  `ouvrir_compte`, `revoquer_compte`), en `security definer`;
- les **vues analytiques** de 120, 139 et 266 (neuf vues), `security_barrier`, filtrées par établissement;
- les **comptes de lecture** : rôles PostgreSQL créés à partir d'un vérificateur SCRAM, membres de
  `telesoin_analytique`;
- côté Java, le **catalogue `pg_*`** (`SchemaDeLaBase`, `LecteurAnalytiqueJdbc`, `RegistreDesComptesDeLectureJdbc`),
  et trois classes restées hors de la garde des lectures portables : `EpurateurDuJournalJdbc`, `SchemaDeLaBase`, et
  les constructeurs de requêtes `RequeteSqlAnalytique` / `RequeteSqlDeGraphique`.

Les 56 fonctions ne sont pas toutes semblables :

| Famille | Fonctions | Exemple | Lot |
|---|---:|---|---|
| Refus pur, aucune suppression | 3 | `registre_des_cles`, `signal_d_alerte` | **f** (tables présentes) / g |
| Refus pur, suppression admise pendant la destruction de fin de contrat (FONC-S07) | 23 | `element_archive`, `sceau_de_signature` | g |
| Refus conditionnel (« se clôt une fois », « immuable une fois publiée », « retrait seul »), avec fin de contrat | 26 | `annulation_de_changement`, `…_clos_une_fois` | g |
| Refus conditionnel, sans fin de contrat | 3 | `…_reponse_unique`, `…_immuable` | g |
| Journal : suppression admise par l'épuration seule | 1 | `entree_journal` | g |

Seules deux tables en ajout seul existent sur SQL Server à ce lot (le schéma métier arrive au lot g) : le registre
des clés et le registre des incidents, créés ici. Aucune des tables sources des vues analytiques n'y existe.

## Options considérées

### Q1. Refus d'altération

1. **Un déclencheur écrit à la main par table**, comme sur PostgreSQL : 56 textes à relire contre leur original.
2. **Une procédure `mettre_en_ajout_seul`** qui pose le refus sur une table nommée, identifiants pris au catalogue et
   passés par `quotename`; le libellé du refus, une valeur, rangé dans un registre et lu par le déclencheur.
3. **`deny update, delete` au rôle applicatif** seulement : ne vise pas le propriétaire, qui est la vraie menace de
   l'inaltérabilité (ADR-0013), et ne dit pas pourquoi.

### Q2. TRUNCATE

SQL Server ne déclenche rien sur `truncate`.

1. **Refuser le droit `alter`** (que `truncate` exige) : le propriétaire le garde.
2. **Une table de garde vide** qui référence la clé primaire par une clé étrangère : `truncate` est refusé sur une
   table référencée, propriétaire compris, sans rien coûter à l'insertion.

### Q3. Mot de passe des comptes de lecture

PostgreSQL reçoit un vérificateur SCRAM, jamais le mot de passe. `create user … with password` de SQL Server n'accepte
qu'un littéral, sans option `hashed` pour un utilisateur contenu.

1. **Créer un login serveur** (`create login … hashed`) : hors de portée sur Azure SQL, et la base ne serait plus
   autonome.
2. **Envoyer le mot de passe** à une procédure qui le valide (32 caractères de l'alphabet du générateur, donc aucun
   guillemet) et le passe par `quotename(…, '''')`; SQL Server masque ces instructions dans ses traces.

### Q4. Le compte de lecture sous la Security Policy

La RLS de PostgreSQL laisse passer le propriétaire des vues; la Security Policy de SQL Server vise tout le monde. Une
vue lue par un compte de lecture, qui n'a pas de contexte de session, ne rendrait rien.

1. **Poser le contexte de session** à la connexion du compte : le compte peut le poser lui-même
   (`sp_set_session_context`) et lirait un autre établissement.
2. **Rattacher le compte à son établissement** dans une table hors de sa portée
   (`telesoin_cloisonnement.compte_de_lecture`), lue par le prédicat : pour un compte rattaché, seules les lignes de
   son établissement, sans lignes communes, sans contexte de session.

### Q5. Catalogue et SQL analytique en Java

1. **`SqlParSgbd`** pour chaque requête de catalogue et chaque requête analytique.
2. **Le dictionnaire au dialecte** (`DialecteSql.tablesDuSchemaCourant`, `vuesDuSchema`, `refusDAuthentification`,
   `paginerParPosition`) et une **stratégie d'expressions analytiques** par SGBD (`ExpressionsAnalytiques`) pour ce
   qui diffère dans les requêtes construites (groupement par ordinal, `nulls last`, moyenne entière, ordre avant
   borne).

## Décision

**Q1 : option 2.** `telesoin_inalterabilite.mettre_en_ajout_seul @schema, @table, @registre, @suppression` (290) :

- crée ou remplace `<table>_ajout_seul`, déclencheur `after update, delete` qui lève 51290 (« … est en ajout seul »,
  libellé lu dans `table_en_ajout_seul` par `@@procid`) : l'instruction et la transaction sont annulées;
- refuse un mode inconnu (51291), le mode `fin-de-contrat` (51292, « pas encore porté », US-609-g : il suppose les
  tables de la destruction), un libellé vide (51293), une table inconnue (51294) ou sans clé primaire (51295);
- est idempotente (un second appel ne change rien);
- vit dans un schéma refusé au rôle applicatif.

**Q2 : option 2.** La même procédure crée `telesoin_inalterabilite.[schema__table]` (`select top 0 <clé> into`) et
sa clé étrangère `fk_sans_troncature__schema__table`.

**Q3 : option 2.** `analytique.ouvrir_compte` (293), `execute as owner` — le chaînage de propriété remplace le
`security definer` — valide le nom (`bi_…`, 6 à 43 caractères `[a-z0-9_]`) et le mot de passe, refuse un nom déjà pris
(51298), inscrit `acces_analytique` et `compte_de_lecture`, puis crée l'utilisateur contenu dans
`telesoin_analytique`. `revoquer_compte` date la révocation, désactive le rattachement, retire le rôle et refuse la
connexion. La politique de mots de passe de SQL Server exige trois classes de caractères : le générateur
(`GenerateurDeMotsDePasseAleatoires`) en garantit désormais une de chaque (29 tirés librement, puis une majuscule, une
minuscule, un chiffre). Prérequis d'exploitation : base à confinement partiel et authentification des bases contenues
(natifs sur Azure SQL).

**Q4 : option 2.** Le prédicat `ligne_lisible` remplace `etablissement_lisible` (270) sur toutes les tables de la
politique; `cloisonner` pose désormais celui-ci. `user_name()` y est ramené à la collation de la base (une base
contenue a sa propre collation de catalogue).

**Pseudonyme (292).** `analytique.pseudonyme(@usager, @etablissement)` rend le SHA-256 hexadécimal minuscule des
octets UTF-8 de `sel|uuid-minuscule|etablissement` (`hashbytes` sur un `varchar` en collation
`Latin1_General_100_BIN2_UTF8`), exactement la forme de PostgreSQL : un même sel donne le même pseudonyme sur les deux
SGBD, accents compris. Le sel vit dans `secret_de_pseudonymisation`, refusé au rôle applicatif. Sur SQL Server, les
comptes de lecture n'ont pas `execute` sur `pseudonyme` (sur PostgreSQL, la 120 le leur donne : faiblesse relevée,
non corrigée ici, un changeset appliqué ne se modifie pas — à reprendre par une migration PostgreSQL dédiée).

**Q5 : option 2.** `SchemaDeLaBase` et `LecteurAnalytiqueJdbc` lisent le dictionnaire par le dialecte
(`information_schema` + `pg_description` / `INFORMATION_SCHEMA` + `MS_Description`); `EpurateurDuJournalJdbc` borne
par le dialecte et annonce l'épuration par `SqlParSgbd` (`set_config` / `sp_set_session_context`);
`RegistreDesComptesDeLectureJdbc` ouvre et révoque par `SqlParSgbd` (fonction / procédure);
`AccesParCompteDeLectureJdbc` reconnaît un refus d'identifiants par le dialecte (état `28…` / erreur 18456).
PostgreSQL reçoit le même texte qu'avant, à l'octet près (`ExpressionsAnalytiquesPostgres`).
`LecturesPortablesArchitectureTest` n'a plus d'exception.

**Ce qui attend le lot g, et pourquoi.** Les tables manquent à SQL Server; porter sans elles serait écrire du SQL
qu'aucun essai ne peut exécuter :

- les 54 autres fonctions d'inaltérabilité : la troisième pure attend sa table, 23 + 26 attendent le mode `fin-de-contrat` (tables de la destruction,
  051), 26 + 3 conditionnelles s'écrivent table par table avec leurs tables, et la garde du journal doit comparer la
  transaction qui a posé l'annonce d'épuration (`CURRENT_TRANSACTION_ID()`) avant d'admettre une suppression;
- les neuf vues analytiques et `analytique.libelle` (sources : `demande_service`, `occurrence_intervention`,
  `service_rendu_version`, `plan_intervention_version`, `evaluation_rsipa`, `note_intervention`,
  `demande_orientation`, `mandat_partenaire`, `heures_autorisees`, `libelle_referentiel`…);
- la clé étrangère `acces_analytique → etablissement`, `rapport_analytique`;
- `EffaceurDeDonneesJdbc` (`delete … returning`, `string_agg`, `pg_constraint`) et la liste d'UUID liée de
  `RetenueDuJournal`.

Ce plan est **exécutable** : `MigrationsProceduralesParSgbdArchitectureTest` nomme chaque vue en attente avec ses
sources, et échoue dès qu'une source arrive sans sa vue, dès qu'une table en ajout seul sur PostgreSQL est créée sur
SQL Server sans `mettre_en_ajout_seul`, et dès que `etablissement` existe sans la clé étrangère des comptes.

## Vérification

Voir 05_stories_restantes.md, ligne « 8 f », pour les chiffres de la passe.

- `ContratDeLInalterabilite` sur PostgreSQL et SQL Server réels : mise à jour, suppression et troncature refusées,
  propriétaire compris; insertion admise. Sur SQL Server en plus : déclencheur et garde posés, refus de la procédure
  (mode, libellé, table, clé), idempotence, mécanisme hors de portée de l'application.
- `ContratDesComptesDeLecture` sur les deux : un compte ne lit que son établissement, quoi qu'il pose en session; ne
  lit aucune table source ni le sel, n'écrit rien; voit des pseudonymes (jamais l'UUID brut); lit par le flux sous son
  compte (mot de passe faux : refus, non panne); perd l'accès à la révocation, session ouverte comprise; catalogue des
  vues décrit. Sur SQL Server en plus : lecture par l'application sous sa portée, sel hors de portée de
  l'application, nom ou mot de passe hors de forme refusé, nom déjà pris refusé sans rien inscrire.
- `PseudonymeIdentiqueSurLesDeuxSgbdTest` : même sel, même pseudonyme sur les deux bases et en Java (accents compris),
  nul pour un usager nul.
- `ContratDuDialecteSql` ×2 SGBD (pagination par position, dictionnaire, refus d'identifiants);
  `CloisonnementSurSqlServerTest` (18) vert avec `ligne_lisible`.

## Conséquences

**Positives**

- Un mécanisme d'inaltérabilité réutilisable : porter une table pure au lot g tient en une ligne
  (`exec mettre_en_ajout_seul …`), et la garde d'architecture l'exige.
- Le pseudonyme est le même sur les deux SGBD : une extraction ne change pas de clé en changeant de base.
- Aucun SQL de catalogue ou d'analyse propre à PostgreSQL ne reste hors du dialecte dans les classes portées.

**Négatives et dettes**

- Sur SQL Server, le mot de passe d'un compte de lecture traverse la connexion applicative (chiffrée) jusqu'à la
  procédure, là où PostgreSQL ne voit qu'un vérificateur.
- Le prédicat `ligne_lisible` lit une table par ligne filtrée pour les comptes de lecture (recherche par clé primaire);
  à mesurer au lot g sur un volume réel.
- Le mode `fin-de-contrat` refuse en attendant le lot g : aucune table n'en a besoin avant.
- `execute` de `analytique.pseudonyme` reste ouvert aux comptes de lecture sur PostgreSQL (voir ci-dessus).
