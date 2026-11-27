# ADR-0138 — La conservation par catégorie de pièce jointe l'emporte sur celle du dossier; la durée et le lieu d'archivage réglés par l'établissement

- **Statut** : Accepté pour le logiciel; les décisions elles-mêmes restent à l'organisme (⛔, nommées plus bas)
- **Date** : 2026-11-26
- **Exigences** : Devis **3.7** (joindre des documents, photos et médias selon les droits et **règles de conservation
  établies par l'établissement**), **3.8** (export complet du dossier selon les droits, les formats et **les règles
  d'archivage de l'établissement**); 16.19 (calendrier de conservation et d'archivage)
- **S'appuie sur** : ADR-0036 (calendrier, gels, épuration approuvée, rapport), ADR-0061 (pièces jointes par catégorie
  documentaire), ADR-0091 (épuration des pièces d'une catégorie, à l'intérieur du dossier), ADR-0092 (archivage du
  dossier, paquet scellé), ADR-0099 (PDF/A-2b), ADR-0130 (export complet), ADR-0133 (hébergement Azure), ADR-0135
  (principe : livrer le mécanisme réglable, la décision restant à l'organisme)
- **Migration** : Liquibase 186 (`element_archive` : `duree_mois`, `permanente`, `conserver_jusqu_au`, `lieu`,
  `destination`); 187 réservée, **non utilisée**
- **Stories** : US-528 (3.7), US-529 (3.8)

## Contexte et problème

Deux critères restaient 🟡 sur une décision de l'organisme que le logiciel ne savait pas encore recevoir :

1. **3.7** — « les pièces suivent la conservation du dossier » (ADR-0061). L'ADR-0091 a donné au calendrier une
   catégorie de conservation qui désigne une catégorie documentaire, et sait épurer ces pièces **plus tôt** que le
   dossier. Mais quand la règle de la catégorie conserve **plus longtemps** que celle du dossier, la destruction du
   dossier entier emportait ses pièces avec lui : la règle de la catégorie ne l'emportait que dans un sens. Un gel
   posé sur une catégorie de pièces n'empêchait pas davantage la destruction du dossier qui les porte.
2. **3.8** — l'archivage (ADR-0092) scellait le paquet du dossier et le rangeait à l'entrepôt de documents, sans dire
   **combien de temps** l'archive se conserve ni **où** elle va. Le manifeste ne portait ni l'un ni l'autre.

Le principe est celui d'ADR-0135 : livrer le mécanisme réglable par établissement, avec un défaut prudent et
documenté, pour que la réponse de l'organisme ne demande plus de développement. **Aucune durée légale n'est
inventée**.

## Facteurs de décision

- La règle fixée d'une catégorie gouverne ses pièces **dans les deux sens** : plus courte, elle les épure seules
  (ADR-0091, réutilisée telle quelle); plus longue, rien ne les détruit avant elle.
- Réutiliser le calendrier, ses versions, ses gels, son approbation par une autre personne et son rapport : aucune
  table ni chaîne nouvelle pour 3.7.
- Les réglages d'archivage sont des **paramètres d'établissement** existants (écran Paramètres, daté, journalisé),
  non une configuration d'installation ni une table propre.
- Ce qui est inscrit au manifeste est **vérifié** dans le paquet produit avant qu'il ne soit scellé.
- Rien n'est prétendu : un lieu que la plateforme ne sait pas atteindre est refusé, non simulé.

## Options envisagées

### 3.7

1. **La pièce conservée retient la destruction du dossier entier** (retenue).
2. Détruire le dossier en épargnant les pièces conservées.
3. Une seconde règle portée par la catégorie documentaire elle-même (référentiel `categorie-de-piece-jointe`).

### 3.8

1. **Quatre paramètres du module « conservation »**, inscrits à l'archive et au manifeste (retenue).
2. Une configuration d'installation (`telesoin.conservation.archivage.*`), comme le format du paquet.
3. Une table de « politiques d'archivage » versionnée, comme le calendrier.

## Décision

### 1. La règle d'une catégorie de pièces l'emporte sur celle du dossier (3.7, US-528)

- **Règle par catégorie** : celle d'ADR-0091 — une catégorie de conservation d'objet `PIECES_JOINTES` désigne, par
  son attribut `categorieDePieceJointe`, le code d'une catégorie documentaire administrée (ADR-0061); ses versions,
  son approbation (référence du calendrier approuvé), ses gels et son journal (`ADMINISTRER_LA_CONSERVATION`) sont
  ceux de toutes les règles.
- **« Fixée »** : une durée en mois ou une conservation permanente. Une règle **à fixer** ne retient rien et n'épure
  rien, comme avant. **Défaut : aucune règle par catégorie** — les pièces suivent le dossier (comportement d'avant).
- **Repérage** (`RepereurDEcheances`, `PiecesQuiRetiennentLeDossier`) : pour chaque catégorie documentaire, les
  catégories de conservation qui la désignent s'appliquent ensemble — la plus longue durée en mois fixe le seuil;
  une conservation permanente ou un **gel** de l'une d'elles retient toujours. Un dossier échu pour la
  **destruction** qui porte une pièce non échue à ce seuil (déposée depuis), ou d'une catégorie retenue toujours,
  n'est pas proposé; la raison le dit : « N dossier(s) échu(s) retenu(s) par leurs pièces jointes (catégorie(s)
  « CODE ») : la règle de la catégorie l'emporte sur celle du dossier ». Il le sera quand ses pièces auront été
  épurées (ADR-0091) ou seront échues.
- **À l'approbation**, le repérage en vigueur est refait : un dossier proposé que ses pièces retiennent désormais
  (règle allongée, pièce déposée, gel) est **épargné**, la raison au rapport.
- **L'archivage n'est pas retenu** : le paquet emporte les pièces, rien n'est effacé.
- **Écran** : la catégorie dont la règle en vigueur est fixée dit « Cette règle l'emporte sur celle du dossier… »
  (`VueCategorie.lEmporteSurLeDossier`).

### 2. Durée et lieu d'archivage, réglés par l'établissement (3.8, US-529)

- **Paramètres du module « conservation »** (écran Paramètres, existant) :

  | Clé | Type | Défaut | Sens |
  |---|---|---|---|
  | `archivageDureeMois` | entier 0 à 1200 | `0` | durée de conservation de l'archive; 0 = non déclarée |
  | `archivageConservationPermanente` | booléen | `false` | l'archive se conserve en permanence |
  | `archivageLieu` | choix | `NON_DECLARE` | `ENTREPOT_DE_LA_PLATEFORME`, `ENTREPOT_D_ARCHIVES_DEDIE`, `REMISE_HORS_PLATEFORME` |
  | `archivageDestination` | texte | vide | le conteneur dédié, ou à qui le paquet est remis (ex. service d'archives) |

- **Défaut documenté : rien n'est déclaré, et tout archivage est refusé** (`ReglesDArchivage.exigerCompletes`, refus
  `refus.domaine.conservation.archivage-incomplet` qui nomme ce qui manque) : une version « archiver » ne se consigne
  pas (422); une archive approuvée dont les réglages ont été retirés depuis échoue au rapport (« Échec », le refus
  dit), sans paquet, et le dossier reste tel quel. Prudence : refuser d'archiver ne détruit rien.
- **Complets** si : une durée en mois **ou** permanente (pas les deux); un lieu; une destination pour la remise et
  l'entrepôt dédié; un lieu **branché**. L'entrepôt dédié (conteneur Blob à verrou d'immuabilité, dépôt S3 à
  verrou d'objet) se déclare mais **n'est pas branché** à cette installation : il est refusé plutôt que prétendu.
- **Inscrits** : à l'archivage, les conditions du jour (`ConditionsDeLArchive` : durée, dernier jour de conservation
  = jour de l'archivage au calendrier de l'établissement + durée, lieu, destination) passent
  1. au **manifeste** du paquet : `manifeste.json` de l'archive ZIP, objet `conservationDeLArchive` (`dureeMois`,
     `permanente`, `conserverJusquAu`, `lieu`, `lieuEnClair`, `destination`, `enClair`) — `null` pour un export
     courant; section « Conservation de l'archive » (code local `CONSERVATION_DE_L_ARCHIVE`) de la composition
     FHIR R4; le manifeste reste scellé par le fournisseur de l'établissement (ADR-0113);
  2. au **registre** `element_archive` (Liquibase 186, en ajout seul comme le reste de la ligne);
  3. au **rapport d'exécution** (« Archive conservée 120 mois, jusqu'au … · lieu · destination ») et à la liste des
     dossiers archivés.
- **Vérifiés** : `ProducteurDuPaquetDArchiveParLExport` relit le paquet produit (`MentionAuManifeste`) et refuse de le
  rendre s'il n'inscrit pas **exactement** ces conditions : aucun paquet n'est scellé, rangé ni inscrit.
- **Archive antérieure** : une ligne d'`element_archive` sans lieu (archivée avant ce changement) se lit « Durée et
  lieu non déclarés »; une contrainte (`ck_element_archive_conditions`) refuse toute combinaison incohérente.
- **Écran `/conservation`** : section « Réglages d'archivage » (durée, lieu, destination, complets ou ce qui manque,
  lien vers Paramètres); chaque archive listée dit sa durée et son lieu. Aucune adresse nouvelle : `GET
  /api/conservation/calendrier` rend `archivage`, `GET /api/conservation/archives` rend `conservation`.

## Options écartées

- **3.7 — Détruire le dossier en épargnant les pièces (option 2)** : les pièces appartiennent à l'usager (clé
  étrangère, contenu rangé sous lui à l'entrepôt); un dossier détruit dont subsistent des pièces n'a plus de sens
  clinique, et la base n'admet de destruction d'usager qu'entière (`destruction_d_usager_en_cours`).
- **3.7 — Une règle portée par la catégorie documentaire (option 3)** : doublerait le calendrier — versions,
  approbation, gels, journal — dans un second référentiel; la catégorie de conservation qui la désigne existe déjà.
- **3.7 — Laisser une règle « à fixer » retenir le dossier** : un établissement qui ne fixe encore rien verrait tous
  les dossiers à pièces retenus pour toujours, contre le comportement d'avant et sans décision de sa part.
- **3.8 — Configuration d'installation (option 2)** : la durée et le lieu sont une règle d'archivage **de
  l'établissement** (3.8); un établissement ne règle pas l'installation.
- **3.8 — Table de politiques versionnée (option 3)** : les paramètres d'établissement sont déjà datés
  (`effectifDu`), journalisés et administrés à l'écran Paramètres; chaque archive inscrit ceux du jour.
- **3.8 — Défaut « entrepôt de la plateforme, durée à fixer, archivage permis »** : archiverait sans durée,
  c'est-à-dire sans règle; le refus est le défaut prudent qu'exige le mandat.
- **3.8 — Brancher dès maintenant un conteneur dédié sur le même compte** : sans compte de stockage réel ni politique
  d'immuabilité souscrite (ADR-0133), le verrou serait prétendu; et la destruction de l'usager devrait alors décider
  du sort d'une archive verrouillée — à concevoir avec l'archiviste.

## Conséquences

- Positives : la règle d'une catégorie de pièces gouverne ses pièces dans les deux sens, gels compris; la durée et
  le lieu de l'archive sont la donnée de l'établissement, inscrits et vérifiés au manifeste, au registre et au
  rapport; la réponse de l'organisme se saisit à l'écran Paramètres, sans développement.
- Négatives : un dossier peut attendre longtemps la fin de conservation d'une seule pièce (conservation permanente
  d'une catégorie : jamais détruit) — c'est le sens même de la règle, et la raison du repérage le dit; tant que
  l'établissement n'a rien déclaré, l'archivage est refusé, y compris pour un calendrier qui le prévoyait déjà
  (aucun en production).
- Limites assumées : la durée de l'archive est **inscrite**, non appliquée par un traitement à son échéance (la copie
  de la plateforme suit le calendrier du dossier, ADR-0092); le lieu « remise hors plateforme » décrit la
  destination, la remise elle-même se fait par téléchargement du paquet; l'entrepôt dédié est déclarable mais refusé.
- **À fixer par l'organisme (⛔)** : les durées par catégorie documentaire et la durée de conservation des archives
  (calendrier approuvé, Q-16.19), le lieu d'archivage retenu et son destinataire (BAnQ ou autre : format, bordereau,
  canal — question 3.8), le compte de stockage réel et sa politique d'immuabilité pour un entrepôt dédié (ADR-0133),
  l'antivirus retenu (D-11), le format d'archivage confirmé (PDF/A, FHIR, CDA — question 3.8).
