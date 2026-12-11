# ADR-0230 — Destruction, export et transport portables sur SQL Server; contournement qui l'emporte sur l'identité

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-g (base de données multi-SGBD, lot g, suite)
- **S'appuie sur** : ADR-0014 et ADR-0038 (paquet d'export), ADR-0090 (cloisonnement), ADR-0116 (transport chiffré),
  ADR-0213 (multi-SGBD), ADR-0223 (Security Policy), ADR-0228 (démarrage sur SQL Server)
- **Migrations** : PostgreSQL 272, SQL Server 309 (`analytique.libelle` en `fr-CA`); SQL Server 310 (rang du journal
  unique hors nuls); aucun changeset appliqué modifié
- **Attente externe** : aucune

## Contexte et problème

L'ADR-0228 laissait propres à PostgreSQL trois mécanismes que l'API exerce en production, et une anomalie de
parité :

- la destruction de fin de contrat et la destruction ciblée (`EffaceurDeDonneesJdbc` : `delete … returning` dans une
  expression de table, `string_agg`, `sha256`, `set_config`), dont les gardes SQL Server (304) étaient posées mais
  qu'aucun code ne menait;
- la liste d'UUID liée de `RetenueDuJournal` (`Types.OTHER`, refusé par `mssql-jdbc`);
- la garde du transport chiffré (`pg_stat_ssl`); l'équivalent naturel, `sys.dm_exec_connections`, exige le droit
  serveur `VIEW SERVER STATE`, qu'un compte applicatif ne doit pas avoir;
- `analytique.libelle()` lisait la langue `fr`, alors que tous les libellés sont écrits en `fr-CA`
  (`DepotReferentielsJpa.FRANCAIS`) : les vues analytiques rendaient des libellés nuls, des deux côtés.

La destruction de fin de contrat produit d'abord le paquet d'export de l'établissement (FONC-S03) : l'export devait
donc être porté avec elle. Il appelait les fonctions PostgreSQL `telesoin_*_d_autres_etablissements` et filtrait par
`where true`, et ne reconnaissait pas les tables techniques que Liquibase et Spring Session créent en majuscules sur
SQL Server. Une tentative de rejouer le parcours HTTP complet a aussi montré que la trame d'un appareil inconnu,
déposée par une passerelle authentifiée, était refusée par le prédicat d'écriture (code `INCONNU`). Enfin, la 303
posait `uq_journal_rang` sans filtre : SQL Server n'y admet qu'un rang nul par établissement, PostgreSQL plusieurs.

## Options considérées

### Q1. Destruction par SGBD

1. Une branche `if (sgbd == …)` dans `EffaceurDeDonneesJdbc` : interdite (ADR-0213).
2. **Une stratégie `EffacementParSgbd` par SGBD**, choisie au démarrage par `DialecteSql.sgbd()` :
   `EffacementSurPostgres` garde l'instruction d'avant à l'octet près (lot en une instruction, empreinte
   `sha256(string_agg(ligne::text))`); `EffacementSurSqlServer` efface table par table, dans l'ordre des clés
   étrangères, et calcule l'empreinte par `for json path` → `string_agg … within group (order by)` →
   `hashbytes('SHA2_256')`. L'annonce `telesoin.destruction_en_cours` est un `set_config` local à la transaction sur
   PostgreSQL, un `sp_set_session_context` sur SQL Server — qui survit à la transaction et est donc retiré après.

SQL Server vérifie les clés étrangères à la fin de chaque instruction : deux tables qui se désignent mutuellement
(`paquet_de_donnees.demande` ↔ `demande_de_transmission`) ne s'effacent pas l'une après l'autre. Le cycle est rompu
par un lien **déclaré** (`LIENS_A_ROMPRE`, mise à nul de `paquet_de_donnees.demande` avant l'effacement); un cycle
non déclaré interrompt la destruction (`EffacementInterrompu.cycleSansLienARompre`) plutôt que de deviner.

### Q2. Codes possédés par d'autres établissements (export et destruction)

L'export n'emporte pas, et la destruction n'efface pas, les règles d'un code de protocole ou de questionnaire qu'un
autre établissement possède aussi. Sous le cloisonnement, une sous-requête ne voit pas les autres établissements.

1. Reproduire sur SQL Server les fonctions du propriétaire hors RLS (133) : impossible, la Security Policy vise aussi
   le propriétaire.
2. Ouvrir un nouveau motif de contournement : il faudrait réécrire les prédicats liés à la politique (270), sans gain
   sur le motif existant.
3. **Lire les seuls codes avant, sous le contournement `VERIFICATION_D_UNICITE`** (`CodesDesAutresEtablissements`),
   et les lier comme une liste jamais vide (`not in (:protocolesDAutresEtablissements)`). Même SQL sur les deux SGBD;
   seuls des codes sortent, jamais une ligne — la nature même de ce motif.

### Q3. Préséance d'un contournement sur l'identité

`CloisonnementDeLaBase.courante()` donnait toujours la priorité à l'identité authentifiée sur un contournement ouvert
plus haut sur le fil. Or deux motifs sont demandés **par** une personne authentifiée et n'ont de sens qu'au-delà de
son établissement : la trame d'un appareil inconnu (archivée sous `INCONNU` par la passerelle) et la vérification
d'unicité (identifiant de connexion pris, codes possédés ailleurs).

1. Ouvrir ces traitements sans identité (vider le contexte de sécurité) : fragile, et perd l'auteur.
2. **`MotifDeContournement.prevautSurLIdentite()`**, vrai pour `APPAREIL_INCONNU` et `VERIFICATION_D_UNICITE`
   seulement; les autres motifs cèdent toujours à l'identité. La liste est figée par un essai
   (`CloisonnementDeLaBaseTest.appareilInconnu`).

### Q4. Garde du transport sur SQL Server

1. `sys.dm_exec_connections` : exige `VIEW SERVER STATE` (ou `VIEW SERVER PERFORMANCE STATE`), même pour la
   seule ligne de sa propre connexion — vérifié sur SQL Server 2022 sous le compte applicatif.
2. `CONNECTIONPROPERTY('encrypt_option')` : sans droit, mais **rend nul** sur SQL Server 2022 (propriété non prise en
   charge; vérifié), donc inutilisable.
3. Une procédure signée par un certificat porteur du droit serveur : déplace le droit sans le supprimer, et demande
   une installation au niveau du serveur (`master`) que l'exploitation d'Azure SQL n'offre pas toujours.
4. **Les réglages que le pilote a appliqués à la connexion ouverte** (`DatabaseMetaData.getURL()`, `encrypt=True`) :
   avec ce réglage, `mssql-jdbc` refuse d'ouvrir une connexion que le serveur ne chiffrerait pas, et la machine
   virtuelle Java n'offre pas de TLS antérieur à 1.2. Aucun droit serveur. `TransportVersLaBase` porte, par SGBD, la
   consigne d'adresse (PostgreSQL `sslmode=verify-full`; SQL Server `encrypt=true|strict|mandatory`, sans
   `trustServerCertificate=true` ni protocole TLS antérieur à 1.2) et la lecture du chiffrement effectif
   (`pg_stat_ssl` sur PostgreSQL).

### Q5. `libelle()` en `fr` ou `fr-CA`

1. Conserver `fr` par parité (ADR-0228) : laisse des vues aux libellés nuls.
2. **Nouveaux changesets** (272 PostgreSQL, 309 SQL Server) qui lisent `fr-CA`; aucun changeset appliqué n'est
   modifié. Les essais qui masquaient l'anomalie (`isNotBlank` satisfait par la chaîne « null ») comparent désormais
   au libellé attendu.

## Décision

**Q1 : option 2. Q2 : option 3. Q3 : option 2. Q4 : option 4. Q5 : option 2.**

Portés au passage, sans décision structurante :

- `RetenueDuJournal.liste` lie chaque UUID par `DialecteSql.versBase`; un ensemble vide devient l'UUID nul
  (`PERSONNE`).
- Export : `where 1 = 1` pour les tables communes (`where true` n'est pas du T-SQL); tables exclues ou conservées
  reconnues sans égard à la casse (`DATABASECHANGELOG`, `SPRING_SESSION` sur SQL Server), à l'export comme à la
  destruction.
- 310 : `uq_journal_rang` filtré `where rang is not null`, pendant exact de la 041.

**Hors de ce lot** (décision du 2026-12-11) : le parcours HTTP complet rejoué sur SQL Server et le balayage du SQL
propre à PostgreSQL restant (bilan des flux d'interface, faits d'attente, etc.) sont abandonnés ici. Le lot h migre
les quelque 151 classes `JdbcTemplate` / `JdbcClient` vers Spring Data JPA, module par module, avec des essais de
contrat des dépôts sur PostgreSQL et SQL Server : ce SQL écrit à la main y devient caduc.

Les fonctions PostgreSQL `telesoin_*_d_autres_etablissements` (133) ne sont plus appelées par l'application; elles
restent en base, et leur essai (`GardesInterEtablissementsSurPostgresTest.lePiege`) documente le piège qu'elles
évitaient. Leur retrait demanderait un changeset de plus, sans gain de sécurité.

## Vérification

Voir 05_stories_restantes.md, ligne « 8 g », pour les chiffres de la passe.

- `DestructionSurSqlServerTest` (pendant de `DestructionSurPostgresTest`) : destruction ciblée d'un usager par HTTP
  (journal d'utilisation conservé), et fin de contrat d'un établissement entier, export préalable et cycle paquet ↔
  demande compris, empreintes SHA-256, recomptage nul,
  établissement voisin intact.
- `TransportVersSqlServerTest` : connexion chiffrée admise sous un compte sans `VIEW SERVER STATE`, connexion en
  clair refusée, adresse sans vérification du certificat refusée.
- Unitaires : `EffacementParSgbdTest`, `RetenueDuJournalTest`, `CloisonnementDeLaBaseTest`,
  `GardeDuTransportVersLaBaseTest`; architecture : `AucuneSuppressionPhysiqueArchitectureTest` nomme les deux
  stratégies d'effacement.

## Conséquences

**Positives**

- La destruction (FONC-S06, FONC-S07), l'export (FONC-S03) et la garde du transport (Devis 16.9) fonctionnent sur
  SQL Server sans code métier propre au SGBD.
- Le compte applicatif SQL Server n'a toujours aucun droit serveur.
- La vérification d'unicité voit au-delà de l'établissement même quand elle est demandée sous l'identité d'une
  personne authentifiée, sur les deux SGBD; auparavant, seule une restriction explicite (sans identité) le lui
  permettait.
- Les vues analytiques rendent leurs libellés.

**Négatives et dettes**

- Sur SQL Server, l'effacement d'un lot est une suite d'instructions, et non une seule : l'atomicité repose sur la
  transaction de la destruction, et un nouveau cycle de clés étrangères doit être déclaré dans `LIENS_A_ROMPRE`.
- Les codes d'ailleurs sont lus juste avant la photographie de l'export, hors de sa transaction en lecture
  répétable : un code publié ailleurs pendant l'export peut échapper à l'exclusion — la règle concernée reste alors
  dans le paquet de l'établissement qui l'avait aussi, ce qui n'expose aucune donnée d'un autre.
- Sur SQL Server, la garde du transport constate le chiffrement exigé par le pilote, non le protocole TLS négocié,
  que seul un droit serveur montrerait : elle s'appuie sur la garantie du pilote (pas de repli en clair avec
  `encrypt=true`).
- `ProducteurDePaquetZip` reçoit six collaborateurs (seuil : quatre); ils sont de natures distinctes, et les grouper
  ne ferait qu'un sac sans comportement.
