# ADR-0090 — Sécurité au niveau des lignes de PostgreSQL, réalisée : rôle applicatif, portée par emprunt, contournements nommés

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **13.9** (démontrer les mécanismes d'isolation logique des données, des traitements et des accès
  entre les clients ou locataires) — volet logiciel
- **Réalise et précise** : ADR-0003 (cloisonnement par colonne + RLS PostgreSQL, resté « Proposé » sans réalisation)
- **S'appuie sur** : ADR-0049 (sessions et verrous partagés), ADR-0053 (amorçage de l'exploitation), ADR-0079 (vues
  analytiques)
- **Migration** : Liquibase 130, complétée par la Liquibase 133 (gardes inter-établissements) · **Story** : US-441

## Contexte et problème

Le cloisonnement des établissements était seulement applicatif : chaque requête des adaptateurs filtre la colonne
`etablissement`, à partir du `ContexteAutorisation` tiré de la session (`FournisseurContexte`). Une requête qui oublie
son filtre suffit à exposer un autre établissement. ADR-0003 avait décidé une seconde barrière en base, sans la
réaliser : aucune table n'avait de politique.

Trois faits de la configuration actuelle contraignent la réalisation :

1. **La connexion de l'application est celle du propriétaire du schéma**, et même d'un super-utilisateur dans la pile
   Docker (`POSTGRES_USER` de l'image officielle). PostgreSQL n'applique jamais la sécurité au niveau des lignes (RLS)
   à un super-utilisateur, ni à un rôle `BYPASSRLS`, ni au propriétaire d'une table sans `FORCE ROW LEVEL SECURITY`.
2. **Le schéma compte 197 tables qui portent `etablissement`** — une politique écrite à la main pour chacune, et pour
   chaque table à venir, serait oubliée un jour.
3. **Des traitements n'ont pas d'établissement courant** : tâches planifiées qui parcourent tous les établissements,
   ouverture de session avant que la personne soit connue, amorçage, super-administration, migrations.

## Facteurs de décision

- Une requête sans filtre doit être cloisonnée par la base; l'oubli du contexte doit ne rien rendre, et non tout.
- Aucun traitement ne contourne le cloisonnement implicitement : chaque contournement est nommé, inventorié, journalisé.
- Ne rien exiger de nouveau de l'hébergeur à la mise à jour (pas de second secret obligatoire), et refuser de démarrer
  plutôt que de servir sans cloisonnement.
- Compatibilité avec le pool de connexions, JPA, les transactions Spring, et la base en mémoire du développement.
- Démonstration sur la vraie base (Testcontainers), y compris contre la régression des cent essais PostgreSQL existants.

## Options envisagées

### Rôle de la connexion

1. **Rôle applicatif distinct, non propriétaire, sans `BYPASSRLS`, endossé par `set role` à chaque emprunt** (retenue).
2. `FORCE ROW LEVEL SECURITY` sur chaque table, connexion inchangée.
3. Rôle de connexion distinct (`LOGIN`), avec son propre mot de passe, et un second compte pour les migrations.

### Contournements

A. **Valeur explicite et nommée d'une variable de session, contrôlée par la politique contre une liste fermée**
   (retenue).
B. Rôle `BYPASSRLS` séparé, endossé par les traitements hors cloisonnement.

## Décision

### En base (Liquibase 130, `dbms: postgresql`)

- Deux variables de session : `telesoin.etablissement` (code de l'établissement courant) et `telesoin.contournement`
  (motif nommé).
- Fonctions de politique : `telesoin_etablissement_lisible(e)` — la ligne est de l'établissement courant, ou commune
  (`etablissement is null`), ou un contournement admis est déclaré; `telesoin_etablissement_inscriptible(e)` — même
  règle, sans les lignes communes : seul un contournement les écrit. `telesoin_contournement_admis()` n'admet que les
  huit motifs de l'inventaire (redéfinie par la Liquibase 133) : une autre valeur ne contourne rien.
- `telesoin_cloisonner(table)` active la RLS et crée la politique `cloisonnement_par_etablissement`
  (`USING` + `WITH CHECK`). La migration l'applique à **toutes** les tables qui portent une colonne `etablissement`,
  énumérées depuis le catalogue (`pg_attribute`), et non depuis une liste écrite. Toute migration future qui crée une
  telle table appelle `select telesoin_cloisonner('…')`; `CloisonnementEnProfondeurSurPostgresTest` échoue sinon.
- Rôle **`telesoin_application`** : `NOLOGIN`, ni super-utilisateur ni `BYPASSRLS`, propriétaire de rien; droits
  `select/insert/update/delete` sur les tables (sauf écriture du journal Liquibase) et usage des séquences, et privilèges
  par défaut pour les tables à venir. Le propriétaire en devient membre, pour pouvoir l'endosser s'il n'est pas
  super-utilisateur.
- Pas de `FORCE` : le propriétaire reste hors RLS. C'est voulu pour les migrations, et pour les vues analytiques de la
  Liquibase 120, définies par le propriétaire et évaluées avec ses droits : elles filtrent elles-mêmes sur le compte de
  connexion (`analytique.etablissement_du_compte()`), et le rôle `telesoin_analytique` n'a aucun droit sur les tables.

### Dans l'application

- **`SourceDeDonneesCloisonnee`** enveloppe la source de données (une seule, `ConfigurationDuCloisonnement`). À chaque
  emprunt d'une connexion PostgreSQL, une seule instruction pose `role`, `telesoin.etablissement` et
  `telesoin.contournement` : une connexion rendue au pool ne transmet rien à l'emprunt suivant. Sur H2, rien n'est posé.
- **`CloisonnementDeLaBase`** résout la portée du fil, du plus précis au plus général : restriction explicite à un
  établissement; identité authentifiée (son établissement, ou le contournement `exploitation` pour
  `ROLE_TS_SUPER_ADMIN`); contournement ouvert sur le fil; sinon **aucune**. Quand la portée change pendant une
  transaction, la connexion de celle-ci la reçoit aussitôt, puis la portée précédente à la sortie.
- **`AspectDuCloisonnement`** (conseiller Spring, précédence la plus haute, donc autour de la transaction et de la garde
  des modules) : toute méthode publique d'un cas d'utilisation ou d'un adaptateur dont le premier paramètre est un
  `ContexteAutorisation` ou un `IdentifiantEtablissement` s'exécute **restreinte** à cet établissement. Une restriction
  ne fait jamais *changer* d'établissement : sous la portée de A, un appel pour B garde A, et la base refuse B. Elle ne
  fait que resserrer une portée vide ou un contournement. Exclus : contrôleurs, contexte `plateforme` (comme la garde
  des modules), classes finales.
- **`GardeDuCloisonnement`** refuse le démarrage si, sur une connexion de l'application sans portée,
  `row_security_active('usager')` est faux ou si la table des usagers rend une ligne. Une installation qui se connecterait
  en propriétaire sans rôle applicatif, ou dont la migration 130 n'aurait pas pu créer le rôle, ne sert donc rien.
- Réglage : `telesoin.cloisonnement.role-applicatif` (`TELESOIN_BD_ROLE_APPLICATIF`), **`telesoin_application` par
  défaut**. Vide, la connexion garde son rôle de connexion — ce qui n'est admis que si ce rôle est lui-même non
  propriétaire (option 3, voie d'évolution); la garde le vérifie.

### Gardes qui doivent voir les autres établissements (Liquibase 133)

La RLS rend muette toute condition qui suppose de voir les autres établissements : sous A,
`code not in (select code … where etablissement <> :etablissement)` ne voit que A, la sous-requête est vide et la
garde laisse tout passer. La vérification complète l'a révélé sur `regle_alerte` et `questionnaire_protocole`, tables
sans colonne `etablissement` rattachées par le code de leur protocole : l'export de A emportait les règles des
protocoles que B possède aussi, et la destruction de A les aurait effacées.

Inventaire de ces conditions et sort de chacune :

| Condition | Où | Sous RLS | Traitement |
|---|---|---|---|
| Protocole / questionnaire « sans autre propriétaire » | `PerimetreDeLExport` (`regle_alerte`, `questionnaire_protocole`) | garde vide : **fuite à l'export** | fonctions `telesoin_protocoles_d_autres_etablissements`, `telesoin_questionnaires_d_autres_etablissements` |
| Protocole « en propre » | `PerimetreDeLaDestruction` (`regle_alerte`, `questionnaire_protocole`) | garde vide : **effacement des règles d'un autre** | même fonction |
| Identifiant de connexion « déjà pris » (unique sur la plateforme) | `GererLesComptes.creer`, `OuvrirUnAdministrateurDEtablissement` | identifiant d'un autre établissement invisible : refus remplacé par une violation de clé primaire | `DepotComptes.identifiantDeConnexionPris`, contournement `verification-d-unicite` |
| Appareil « déjà apparié » (unique sur la plateforme) | `ConnecterUnAppareil` | appairage d'un autre établissement invisible : refus remplacé par une violation d'index unique | `DepotObjetsConnectes.appareilApparie`, contournement `verification-d-unicite` |
| `not exists` sur les enfants d'une ligne (actes de signature, notes versées, faits I-CLSC, versions plus récentes, prises de connaissance, retraits de participant, décisions de correction, qualifications de détection) | adaptateurs JDBC/JPA | même établissement que la ligne parente : inchangé | sûr |
| Gardes des déclencheurs (`destruction_*_en_cours`, `epuration_du_journal_en_cours`, ajout seul de l'historique clinique, des cycles de vie, du registre de sécurité, des partages) | migrations 051, 052, 062, 082, 131 | conditions **positives** sur l'instruction ou la ligne parente : moins de visibilité ne peut que refuser (échec fermé); la destruction s'exécute restreinte à l'établissement de l'instruction, qui les voit | sûr |
| Vues analytiques (120) | propriétaire des vues | hors RLS, filtrées sur le compte de connexion | sûr |
| `GererLesAccesLocaux`, `GererLesRoles`, rattachement d'un compte à un partenaire | lecture d'un compte puis filtre « même établissement » | l'invisible est déjà refusé par le filtre : même issue | sûr |

**Choix du mécanisme.**

- **Pour une garde intégrée à une requête plus large (export, destruction)** : une **fonction `security definer`**
  appartenant au propriétaire, qui ne rend que des **codes** de protocole ou de questionnaire possédés par d'autres
  établissements, jamais une ligne. Un contournement nommé aurait ouvert *toute* la requête englobante — l'export et
  l'effacement eux-mêmes — à tous les établissements; la fonction ne lève la RLS que pour la question posée. Ces
  requêtes n'existent que sur PostgreSQL (l'export et la destruction s'appuient déjà sur des fonctions qui manquent à
  H2) : aucun équivalent H2 n'est nécessaire. Exécution révoquée à `public`, accordée à `telesoin_application`.
- **Pour une vérification d'unicité isolée, côté Java** : le contournement nommé **`verification-d-unicite`**, limité à
  une requête d'existence dans l'adaptateur, qui ne rend qu'un **booléen**. Il fonctionne aussi sur la base en mémoire
  du développement, où une fonction PostgreSQL n'existe pas; la lecture du compte ou de l'appairage, elle, reste
  cloisonnée (`parIdentifiantDeConnexion`, `appairageActif` ne rendent rien d'un autre établissement).
- **Garde-fou** : `GardesInterEtablissementsArchitectureTest` interdit toute inégalité sur l'établissement
  (`etablissement <> …`, `… != :etablissement`) dans les littéraux SQL du code et dans les migrations, hors des
  fonctions du propriétaire de la Liquibase 133.

### Inventaire des contournements (`MotifDeContournement`)

| Motif | Traitement | Point d'application | Restreint de nouveau ? |
|---|---|---|---|
| `migration` | Liquibase; seul motif qui garde les droits du propriétaire | `SourceDesMigrations` (source de `SpringLiquibase`) | — |
| `amorcage` | Premier compte d'exploitation d'une base neuve (ADR-0053) | `AmorcageDeLExploitation.run` | oui, par son contexte |
| `authentification` | Ouverture de session : mot de passe, second facteur, fédération (offres, départ, retour) | `SessionController.ouvrir`, `.confirmerLeSecondFacteur`; `FederationController` | l'identité, dès qu'elle est établie, l'emporte |
| `fin-de-contrat` | Accusé de réception sans session d'un établissement clôturé | `AccuseDeFinDeContratController.accuser` | — |
| `exploitation` | Super-administration : registre, premier compte d'administration, fin de contrat et destruction | dérivé de l'identité `ROLE_TS_SUPER_ADMIN` | oui, par tout contexte ou établissement désigné |
| `ordonnanceur` | Les 9 tâches planifiées (échéances, appels sans réponse, rappels, détection de sécurité, épurations, invitations au portail, quotas, I-CLSC, DCI) | `@HorsCloisonnement` sur chaque méthode `@Scheduled` | oui : chaque cas d'utilisation appelé pour un établissement s'y restreint |
| `appareil-inconnu` | Trame d'un appareil qu'aucun appairage ne rattache à un établissement : archivée sous le code `INCONNU`, relue par la détection de sécurité | `DepotObjetsConnectesJpa.archiverLaTrame` (code `INCONNU` seulement); `SourceDesSignauxJpa` (trames inconnues) | la détection rapproche la trame de l'appairage de l'établissement examiné |
| `verification-d-unicite` | Identifiant de connexion ou appareil apparié déjà pris dans un autre établissement; ne rend qu'un booléen | `DepotComptesJpa.identifiantDeConnexionPris`, `DepotObjetsConnectesJpa.appareilApparie` | — |

Les autres entrées n'en ont pas besoin, et ne contournent rien :

- **Destruction de fin de contrat** (`PerimetreDeLaDestruction`, `EffaceurDeDonneesJdbc`) : lancée par l'exploitation,
  sous `exploitation`; la transaction d'effacement est en outre **restreinte à l'établissement de l'instruction** : elle
  ne peut physiquement rien effacer d'un autre établissement. Les lignes communes (`etablissement is null`) ne sont pas
  visées.
- **Vues analytiques** (Liquibase 120, rôle `telesoin_analytique`) : hors application, évaluées avec les droits du
  propriétaire des vues; leur propre filtre sur le compte de connexion est la barrière (ADR-0079).
- **Portail partenaire** : les comptes de partenaire sont des identités authentifiées de leur établissement; le portail
  travaille sous cette portée.
- **Points d'entrée publics sans session** : seuls ceux de l'ouverture de session et de l'accusé de fin de contrat
  touchent des tables cloisonnées (motifs ci-dessus). Les sondes `/actuator/health` n'en lisent aucune.
- **Interfaces HL7** : un message reçu sur un fil d'écoute MLLP, sans session, est traité restreint à l'établissement
  que déclare son flux (`ConfigurationDesInterfaces.recevoirPourLEtablissementDuFlux`) — sans quoi l'index patient
  maître ne pouvait plus rien écrire, ce que `IndexPatientSurPostgresTest` a révélé sous RLS. Les versements sortants
  (I-CLSC, DCI) sont appelés par leur ordonnanceur pour un établissement, et s'y restreignent.

Trois adaptateurs se restreignent eux-mêmes à l'établissement que désigne leur donnée, parce qu'ils sont appelés sur
des fils sans requête HTTP : le journal d'utilisation (`DepotJournalJpa.consigner`, établissement de l'entrée, écrit
avant la fin de la restriction), les comptes en vigueur (`ComptesEnVigueurJdbc`, vérifiés par la voie temps réel sur
ses propres fils), et l'effacement (`EffaceurDeDonneesJdbc`). La lecture de l'identité, qui peut elle-même emprunter
une connexion pour relire une session HTTP partagée en base, n'est pas relue récursivement : cet emprunt imbriqué
travaille sans établissement, sur des tables qui n'en portent pas.

Chaque contournement est consigné au journal technique (`Contournement du cloisonnement de la base : <motif>`).

## Conséquences

**Positives**

- Une requête SQL sans filtre exécutée pour A ne voit aucune ligne de B; une insertion pour B sous A est refusée par
  PostgreSQL (`new row violates row-level security policy`); un traitement sans contexte ne lit rien et n'écrit rien.
- L'inventaire des contournements est fermé deux fois : par l'énumération Java, et par la liste admise en base.
- Aucune configuration nouvelle n'est exigée de l'hébergeur : la connexion reste celle d'aujourd'hui, le rôle
  applicatif est créé par la migration, et la garde refuse de démarrer si le cloisonnement n'est pas effectif.
- Les cent essais PostgreSQL s'exécutent désormais sous RLS : les cas d'utilisation et adaptateurs qu'ils appellent
  pour un établissement s'y restreignent, et les requêtes HTTP servies portent la portée de leur utilisateur. Le fil de
  l'essai, lui, prépare et vérifie ses données avec les droits du propriétaire, comme une migration
  (`PrepareCommeLesMigrations`).

**Négatives**

- Une instruction de plus à chaque emprunt de connexion (trois `set_config` en un aller-retour).
- La connexion de l'application reste celle du propriétaire, qui *endosse* le rôle applicatif : une injection SQL
  pourrait l'abandonner (`reset role`). Les requêtes sont paramétrées (aucun SQL concaténé, règle du projet); l'option
  3 (connexion `LOGIN telesoin_application`, migrations sous un autre compte) ferme cette porte et ne demande qu'un
  second secret : la valeur vide du réglage la prévoit déjà.
- Les tables qui ne portent pas `etablissement` (tables filles cloisonnées par leur parent, tables de la plateforme)
  restent cloisonnées par l'application et par la jointure à leur parent, non par une politique propre.
- Toute migration qui crée une table portant `etablissement` doit appeler `telesoin_cloisonner`; l'essai d'architecture
  sur PostgreSQL le rappelle.

## Options écartées

- **2. `FORCE ROW LEVEL SECURITY`** : sans effet sur la connexion de la pile Docker, super-utilisateur que la RLS ne vise
  jamais; elle soumettrait aussi aux politiques les migrations et les vues analytiques du propriétaire, qui devraient
  alors toutes contourner.
- **3. Rôle de connexion distinct dès maintenant** : meilleur contre l'injection, mais un second secret et un second
  compte de migration à créer chez chaque hébergeur, et une base déployée qui ne démarrerait plus à la mise à jour tant
  que l'hébergeur ne les a pas créés. Gardé comme évolution, sans changement de code.
- **B. Rôle `BYPASSRLS`** : un rôle qui voit tout, endossable par l'application, ne dit pas *pourquoi* il voit tout; un
  motif nommé, contrôlé par la base contre une liste fermée, le dit et se journalise.
- **Filtre Hibernate (`@Filter`)** : ne couvre ni le SQL natif ni les adaptateurs JDBC, qui sont la majorité.

## Conformité

- `CloisonnementEnProfondeurSurPostgresTest` (Testcontainers) : toute table qui porte `etablissement` a la RLS et sa
  politique (essai d'architecture sur le catalogue); le rôle applicatif n'est ni super-utilisateur, ni `BYPASSRLS`, ni
  propriétaire; sous A, une requête sans filtre ne voit que A; une insertion pour B sous A est refusée; une mise à jour
  sans filtre ne touche pas B et ne déplace rien vers B; sans contexte, rien n'est lu ni écrit; l'identité porte son
  établissement, la super-administration contourne nommément; chaque motif de l'inventaire est admis, une autre valeur
  ne l'est pas; une restriction posée pendant une transaction s'applique à sa connexion puis se lève; une restriction
  ne fait pas changer d'établissement; la garde refuse une connexion qui échappe à la RLS.
- `GardesInterEtablissementsSurPostgresTest` : sous A, la sous-requête « etablissement <> A » est vide et la fonction
  rend le code de B; l'export de A n'emporte aucune règle d'un protocole que B possède aussi; la destruction de A laisse
  les règles de B; un identifiant ou un appareil pris dans B reste pris sous A, sans rien en montrer.
  `GardesInterEtablissementsArchitectureTest` : aucune inégalité sur l'établissement hors du mécanisme.
- `CloisonnementDeLaBaseTest`, `SourceDeDonneesCloisonneeTest`, `CloisonnementDesAdaptateursTest` (unitaires).
- Toute la suite `*SurPostgresTest` du démarrage, désormais sous RLS.
- Cas d'essai US-441 : `telesoin-bootstrap/src/bdd/cas-d-essai/US-441-cloisonnement-en-profondeur.md`.

## Liens

ADR-0003 · ADR-0049 · ADR-0053 · ADR-0079 · Devis 13.9 · Contrat 10.23.03 d) i) · DYN-TX-05.
