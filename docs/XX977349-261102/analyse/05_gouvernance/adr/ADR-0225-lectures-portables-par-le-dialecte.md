# ADR-0225 — Lectures portables par le dialecte : UUID, bornes de requête et booléens liés

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-d (base de données multi-SGBD, lot d)
- **S'appuie sur** : ADR-0213 (multi-SGBD, SQL Server d'abord, `DialecteSql` et `SqlParSgbd`), ADR-0223 (cloisonnement
  sur SQL Server), ADR-0224 (haute disponibilité sur SQL Server)
- **Plateforme** : `~/project/vhp-socle`, `vhp-persistance` (`DialecteSql`), lu pour garder les mêmes noms; pas de
  dépendance
- **Migrations** : aucune
- **Attente externe** : aucune

## Contexte et problème

L'inventaire 19 relevait, dans les adaptateurs JDBC, trois écritures propres à PostgreSQL qui ne demandent pas de
réécrire une instruction entière, mais qui reviennent partout :

1. **388 lectures d'UUID** par `getObject(…, UUID.class)` (103 classes), plus quelques listes d'UUID lues par
   `queryForList(…, UUID.class)` ou `query(UUID.class)`;
2. **42 bornes** `limit … [offset …]` (28 classes), que SQL Server écrit `offset … rows fetch next … rows only`,
   derrière un `order by` obligatoire;
3. **33 booléens littéraux** (`:tous = true`, `c.actif = true`, `:limitee = false`), que SQL Server refuse à
   l'exécution, faute de type booléen.

Il faut décider où vit la différence, sans condition sur le SGBD dans les adaptateurs, sans changer d'un octet le
comportement servi sur PostgreSQL, et sans que l'écriture propre puisse revenir.

## Options considérées

### Q1. Lecture des UUID

1. **Ne rien changer** : le pilote Microsoft 12.10 sait rendre `getObject(…, UUID.class)` et lier un `java.util.UUID`
   (constaté le 2026-12-11 sur SQL Server 2022 réel).
2. **`DialecteSql.lireUuid(ligne, colonne)` partout**, le point de passage que l'ADR-0213 a posé au lot a.

### Q2. Bornes de requête

1. **Une `SqlParSgbd` par requête bornée**, avec une version par SGBD : 42 instructions dédoublées.
2. **La norme SQL:2008 pour tous** (`offset ? rows fetch next ? rows only`), que PostgreSQL comprend aussi : le texte
   servi à PostgreSQL change, et le `order by` devient obligatoire partout.
3. **Deux méthodes du dialecte**, `limiter(nombre)` et `paginer(nombre, decalage)`, qui rendent la clause finale :
   `limit … offset …` sur PostgreSQL, à l'octet près du texte d'avant; `offset … rows fetch next … rows only` sur SQL
   Server.

### Q3. Booléens littéraux

1. **Une méthode du dialecte** qui rend le littéral (`true` / `1`).
2. **Un paramètre lié** à la place du littéral (`:tous = :oui`, `c.actif = ?`), que les deux pilotes lient dans le
   type booléen du SGBD (`boolean` / `bit`).

## Décision

**Q1 : option 2.** La lecture passe par le dialecte, même si le pilote Microsoft s'en tirerait aujourd'hui : Oracle
(US-609-i) range l'UUID en `raw(16)`, et le pilote n'y rend pas un `UUID`. Le dialecte reste la seule couture. Les
liaisons ne changent pas : un `java.util.UUID` lié est compris des deux pilotes (contrat `ContratDuDialecteSql`), et
`versBase` reste disponible pour le SGBD qui en aura besoin. Chaque adaptateur reçoit le `DialecteSql` par son
constructeur, comme `CompteurParFenetreJdbc` au lot a; les lectures autrefois statiques deviennent des méthodes de
l'instance, ou reçoivent le dialecte en paramètre quand une autre classe les appelle (`LectureDuDetail`,
`DepotOperationsDeTerrainJdbc.lire`).

**Q2 : option 3.** Les bornes ne sont acceptées que sous trois formes : `?`, `:nom` ou un entier écrit dans le code
(`BorneDeRequete`); aucune valeur reçue ne peut donc entrer dans le texte par ce chemin. `paginer` refuse `?` : l'ordre
des deux paramètres diffère d'un SGBD à l'autre, et une liaison positionnelle prendrait le décalage pour la taille sur
le second. `RegistreDesTentativesInconnues`, seul adaptateur paginé par `?`, passe aux paramètres nommés. Une borne
dans une sous-requête corrélée (« la plus récente ») suit la même règle : SQL Server l'admet derrière un `order by`.

**Q3 : option 2.** Un paramètre lié ne demande aucun code par SGBD et se lit comme la règle qu'il porte. Les deux
`nulls last` rencontrés en route (`BrouillonsATerminerJdbc`, `DepotDemandesJdbc`) et l'ordre par une comparaison
(`order by v.code = l.service desc`, `ServicesFacturesJdbc`) deviennent des `case`, de même sens sur les deux SGBD.

**Périmètre.** Toutes les classes à accès JDBC **sans upsert ni SQL de session ou de catalogue** : 95 classes à UUID
lus, 27 à bornes, 11 à booléens, 98 en tout (l'inventaire en estimait ≈ 70). Restent, chacune nommée avec son lot
dans `LecturesPortablesArchitectureTest` : les 15 classes à `on conflict` (US-609-e, pour ne pas les toucher deux
fois), `EpurateurDuJournalJdbc` et `SchemaDeLaBase` (US-609-f), `ProducteurDePaquetZip` (module `donnees`, US-609-e/f)
et `Repositories` (upsert natif du parc; ses 26 booléens sont du JPQL, qu'Hibernate traduit). Les deux constructeurs de
requêtes analytiques (`RequeteSqlAnalytique`, `RequeteSqlDeGraphique`) lisent les vues du schéma `analytique`, portées
avec elles au lot f.

## Vérification

- **Contrat du dialecte** (`ContratDuDialecteSql`, PostgreSQL et SQL Server réels) : aller-retour d'un UUID, UUID nul,
  `limiter` par `?`, par nom et écrit, `paginer` (page, dernière page, page au-delà de la fin), borne dans une
  sous-requête corrélée, booléen lié comparé à un booléen lié. `SgbdTest` vérifie le texte exact de chaque dialecte et
  refuse toute borne qui n'est ni un paramètre ni un entier (injection comprise), et la page liée par `?`.
- **Garde d'architecture** (`LecturesPortablesArchitectureTest`) : aucune lecture d'UUID par le pilote, borne écrite,
  conversion `::uuid` ou booléen littéral dans une classe à accès JDBC hors de la liste des classes pas encore portées;
  une entrée de la liste qui ne sert plus fait échouer l'essai.
- **Non-régression sur PostgreSQL** (2026-12-11) : 7 365 essais unitaires; 1 242 essais d'intégration en trois
  tranches (403, 429, 410), verts — deux échecs étrangers au lot, éclaircis : le conteneur ClamAV lent à démarrer
  en suite (vert seul), et `HeuresAutoriseesSurPostgresTest`, que la vue `analytique.heures_autorisees` de la 266
  faisait échouer avant ce lot (catalogue lu par nom; corrigé en `relkind = 'r'`); 1 751 essais BDD. Les 103 classes
  touchées sont toutes à 96 % de lignes au moins (99,75 % sur l'ensemble); agrégé du projet 99,86 % de lignes,
  97,82 % de branches. `ContratDuDialecteSql` : 7/7 sur chaque SGBD réel.
- **Sur SQL Server, module par module** : aucune table des modules portés n'existe encore dans le journal SQL Server
  (le schéma métier arrive au lot g). Ce qui se vérifie aujourd'hui sur SQL Server réel est la couture elle-même (le
  contrat ci-dessus); chaque requête portée sera rejouée sur SQL Server avec son module au lot g.

## Conséquences

**Positives**

- Les trois écritures les plus nombreuses de l'inventaire disparaissent des adaptateurs portés (UUID lus 390 → 49,
  bornes 47 → 7, booléens 36 → 26, ceux-ci tous en JPQL), sans une condition sur le SGBD.
- PostgreSQL reçoit les mêmes requêtes qu'avant, à l'exception des trois `case` de même sens.
- Un nouvel adaptateur JDBC est tenu aux mêmes règles sans qu'on pense à l'inscrire nulle part.

**Négatives et dettes**

- Les requêtes portées ne sont pas encore rejouées sur SQL Server : d'autres écritures propres à PostgreSQL y restent
  (`cast(… as uuid)`, `||`, colonne booléenne en prédicat nu, `cast(… as varchar)` sans longueur, `exists(…)` rendu en
  colonne). Le lot g les révélera par les essais de chaque module sur SQL Server.
- Un adaptateur de plus prend un paramètre de constructeur; les essais qui le construisent à la main passent le
  dialecte PostgreSQL.
