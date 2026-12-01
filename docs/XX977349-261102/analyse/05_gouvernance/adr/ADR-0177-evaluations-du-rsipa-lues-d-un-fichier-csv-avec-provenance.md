# ADR-0177 — Évaluations du RSIPA (ISO-SMAF, OEMC) lues d'un fichier CSV, avec leur provenance

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 4.4 (préremplir sans ressaisie, en indiquant la provenance) et 3.2 (fiche usager), précisés par
  l'addenda 1 (Q13); story US-557
- **Migration** : Liquibase 220
- **S'appuie sur** : ADR-0026 (fiche usager, identifiants sources et droits), ADR-0032 (préremplissage par sources
  déclarées, provenance), ADR-0065 (appariement par identifiant fiable, doublons), ADR-0090 (cloisonnement), ADR-0110
  (format d'import paramétrable, essai à blanc, bornes du fichier hostile), ADR-0123 (refus à clés), ADR-0169
  (complément de la semence), ADR-0170 (identifiant source par code de système), ADR-0174 (même forme, en ajout seul)

## Contexte et problème

L'addenda 1 répond, à **Q13** : « L'**OEMC** et le calcul des **profils ISO-SMAF** restent saisis dans le **RSIPA**. La
solution doit **récupérer les informations pertinentes du RSIPA à partir d'un fichier CSV**, pour éviter la double
saisie. »

L'existant : la fiche porte des identifiants sources par système (ADR-0026), le préremplissage des formulaires indique
sa provenance (ADR-0032), et l'import des factures sait lire un format texte délimité décrit par l'établissement
(ADR-0110). Mais rien ne lit l'export du RSIPA, et le **format réel de cet export n'est pas public** : ni ses colonnes,
ni son encodage, ni l'écriture de ses jours.

## Facteurs de décision

- Le format réel doit n'être qu'un choix de configuration de l'établissement, décrit sans livraison; une hypothèse
  livrée, documentée et marquée « à confirmer », permet de démontrer d'ici là.
- **Rien n'est deviné** : un usager s'apparie par un identifiant fiable (NAM ou identifiant source), jamais par son nom;
  ce qui est ambigu attend une décision humaine; un jour ou un séparateur ne se devinent pas.
- **Rien n'est recalculé** : le profil ISO-SMAF reste celui que le RSIPA a calculé.
- Voir avant d'écrire : un essai à blanc dit, ligne par ligne, ce qui sera versé, rejeté ou ambigu.
- Provenance visible à la fiche; ré-import sans effet; fichier hostile borné (taille, encodage, formules de tableur);
  refus par défaut, lectures journalisées, refus à clés fr/en.

## Options envisagées

### A. Le format du fichier

1. **Description fermée, versionnée, propre à l'import du RSIPA (`FormatDImportRsipa`) : encodage, séparateur, écriture
   des jours, système source de l'identifiant, en-tête de chaque renseignement; gabarit d'hypothèse livré en version 0**
   (retenue).
2. Réutiliser la description des factures (`DescriptionDeFormat`, ADR-0110).
3. Format codé en dur, à livrer quand l'organisme le fournira.
4. Deviner séparateur et colonnes (comme l'import d'usagers du registre).

### B. Mise en vigueur d'un format

1. **Une version nouvelle vaut dès sa description (ajout seul, motivée); chaque versement refait la lecture du fichier
   sous la version en vigueur, après un essai à blanc que l'écran impose** (retenue).
2. Le cycle d'ADR-0110 : décrire, essayer, puis mettre en vigueur séparément.

### C. Appariement à l'usager

1. **Par NAM et par identifiant source du système que le format nomme (code ou code externe du référentiel
   `systeme-source`, comme la transmission à I-CLSC); dès que les identifiants se contredisent, qu'un seul désigne
   quelqu'un, ou que le nom au fichier n'est pas celui de la fiche : ambiguë, décision humaine parmi les candidats**
   (retenue).
2. Par NAM seul.
3. Par nom, prénom et date de naissance à défaut d'identifiant.

### D. Ce qui est versé, et comment

1. **Une évaluation par ligne, en ajout seul (table `evaluation_rsipa`) : jour de l'OEMC, profil ISO-SMAF (1 à 14), score
   SMAF (0 à -87), nature, numéro et sommaire si exportés, et sa provenance (RSIPA, nom et empreinte du fichier, ligne,
   version du format, auteur et instant de l'import); empreinte de l'évaluation unique dans l'établissement** (retenue).
2. Une pièce jointe (le fichier CSV) au dossier de chaque usager.
3. Un formulaire dynamique prérempli et finalisé par ligne.
4. Mettre à jour un champ « profil ISO-SMAF » de la fiche.

## Décision

**A1.** `FormatDImportRsipa` (domaine `usager`) : `Structure` (encodage `UTF_8`, `WINDOWS_1252` ou `ISO_8859_1`;
séparateur point-virgule, virgule, tabulation ou barre verticale; jours `AAAA_MM_JJ` ou `JJ_MM_AAAA`, motifs fixes;
système source en 32 lettres, chiffres ou traits), l'en-tête de chaque `ChampRsipa` (NAM, identifiant source, nom,
jour de l'évaluation, profil, score, nature, numéro, sommaire), comparé sans blancs ni casse. Le jour et le profil sont
exigés, et **le NAM ou l'identifiant source** : un format sans identifiant fiable est refusé. Aucun nom de colonne ne
commence par =, +, - ou @. **Gabarit d'hypothèse** (version 0) : UTF-8, point-virgule, AAAA-MM-JJ, système `RSIPA`,
colonnes `NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC`
— ⛔ **à confirmer avec l'organisme sur un export réel du RSIPA**. Le système source `RSIPA` est ajouté aux valeurs de
départ du référentiel `systeme-source` (complété chez les établissements existants, ADR-0169; modèle de paramétrage
**198** valeurs). Option A2 écartée : la description des factures porte des unités, montants, codes de service et de
prestataire, et un module (facturation) dont l'usager ne dépend pas; la lecture du RSIPA en reprend les règles
(encodage strict, motifs fixes, bornes, refus des formules) sans en dépendre. Option A3 écartée : une livraison par
changement d'export — le problème qu'ADR-0110 a résolu. Option A4 écartée : « 03/02 » se lit de deux façons, et une
colonne devinée verse une évaluation au mauvais renseignement.

**B1.** `GererLeFormatRsipa` : la version en vigueur est la plus récente (`FormatDImportRsipa.enVigueur`), à défaut le
gabarit; une version ne se modifie pas, la base refuse deux descriptions concurrentes du même numéro. Option B2 écartée :
ADR-0110 sépare essai et mise en vigueur parce qu'une facture lue fait foi dès sa réception; ici rien n'est versé sans
que le versement relise le même fichier sous la version en vigueur et ne verse que ce que l'essai a annoncé — une étape
de plus n'ajouterait aucune garantie, et la dernière version reste toujours lisible à l'écran.

**Lecture.** `LectureDuFichierRsipa` (fonction pure) : **refuse le fichier entier** s'il dépasse 2 Mio, s'il est vide,
d'un autre encodage que celui du format (aucun octet remplacé), si son en-tête n'a pas les colonnes nommées (la liste
en est citée), s'il porte plus de 5 000 évaluations; **rejette une ligne seule**, avec son numéro et son `MotifRsipa`,
sans recopier ce qu'elle porte : identifiant absent, NAM invalide, identifiant source illisible, jour absent, illisible
ou futur, profil absent ou hors de 1 à 14, score hors de 0 à -87 (au dixième), texte trop long, cellule commençant par
=, +, - ou @ (**injection CSV neutralisée à l'entrée** : rien de tel n'est conservé, donc rien ne devient formule à
l'export), ligne indécoupable (guillemet ouvert, plus de 4 000 caractères ou de 200 cellules), évaluation répétée plus
haut dans le fichier.

**C1.** `AppariementRsipa` et `RapportRsipa` : les candidats de tout le fichier se lisent en deux interrogations
(`RepertoireRsipaDesUsagers` : NAM du registre, identifiants sources de la fiche), bornées à l'établissement. Une ligne
est **à verser** (un seul usager, identifiants concordants, nom conforme à la fiche aux accents, casse et ponctuation
près), **déjà versée**, **ambiguë** (`IDENTIFIANTS_DISCORDANTS` ou `NOM_DISCORDANT`, avec ses candidats) ou **rejetée**
(`USAGER_INCONNU` ou un motif de lecture). Une décision ne vaut que pour une ligne ambiguë et pour l'un de ses
candidats; une ligne ambiguë non tranchée n'est pas versée. Option C2 écartée : le RSIPA connaît l'usager par son propre
numéro, que la fiche porte comme identifiant source; ignorer l'un des deux cacherait une discordance. Option C3 écartée :
deux homonymes nés le même jour existent, et l'addenda vise à éviter la double saisie, non à deviner.

**D1.** `EvaluationRsipa` (contenu `ContenuDEvaluationRsipa` reçu tel quel, `ProfilIsoSmaf`, `ScoreSmaf`;
`Provenance`, `Origine`). `ImporterLesEvaluationsRsipa.essayer` rend le compte rendu sans rien écrire;
`ImporterLesEvaluationsRsipa.verser` relit le même fichier et verse les lignes à verser et les lignes tranchées. Le
fichier n'est **jamais conservé** (il nomme des usagers) : seuls son nom et son empreinte SHA-256 suivent chaque
évaluation. **Ré-import idempotent** : l'empreinte de l'évaluation (identifiants et contenu, sans le nom, qu'une
correction ne doit pas changer) est unique dans l'établissement — `on conflict do nothing`, même pour deux versements
concurrents. Tables `evaluation_rsipa` et `format_import_rsipa` (Liquibase **220**) : en ajout seul par déclencheur —
`historique_de_la_fiche_en_ajout_seul()` pour les évaluations (sauf destructions sur instruction, de l'usager ou de
l'établissement), `format_import_rsipa_en_ajout_seul()` pour les versions du format (sauf destruction de fin de
contrat : aucune ne nomme un usager) —, cloisonnées (`telesoin_cloisonner`),
commentées colonne par colonne, contraintes de vérification (profil 1 à 14, score 0 à -87, ligne ≥ 2, identifiant
fiable au format). Export complet de l'établissement; destruction ciblée d'un usager (ses évaluations) et de
l'établissement (les deux tables). Option D2 écartée : un CSV joint n'évite aucune ressaisie, ne se lit pas à la fiche
et conserve les renseignements de tous les usagers du fichier dans le dossier de chacun. Option D3 écartée : un
formulaire finalisé se signe et se corrige comme une saisie clinique, non comme une copie du RSIPA. Option D4 écartée :
un champ mis à jour perd l'historique des évaluations et leur provenance.

**Préremplissage (4.4).** `SourcesDuRsipa` ajoute au catalogue des sources du dossier (ADR-0032) `RSIPA.PROFIL_ISO_SMAF`,
`RSIPA.SCORE_SMAF` et `RSIPA.DATE_OEMC`, lus de la dernière évaluation versée : un formulaire qui les nomme se
préremplit, et sa provenance dit « RSIPA », datée du jour de l'évaluation.

**Accès et journal.** Permission dédiée **`usager.rsipa.importer`** (module `usager`), en refus par défaut, donnée au rôle
de départ « inscription », qui tient le registre et voit déjà les NAM qu'un essai montre; l'établissement peut la donner
à un autre rôle (DYN-04). Lire les évaluations : droits de la fiche (`usager.fiches.consulter` — intervention,
inscription, pilotage). Actes `CONSULTER_LE_FORMAT_RSIPA`, `DECRIRE_LE_FORMAT_RSIPA`, `ESSAYER_UN_IMPORT_RSIPA` et
`VERSER_UN_IMPORT_RSIPA` (cliniques : ils montrent ou versent des usagers), `CONSULTER_LES_EVALUATIONS_RSIPA`. Le compte
rendu ne recopie ni le NAM ni l'identifiant lus. Adresses : `GET|POST /api/registre-usagers/rsipa/format`,
`POST /api/registre-usagers/rsipa/essais`, `POST /api/registre-usagers/rsipa/versements` (fichier en base64),
`GET /api/registre-usagers/{usager}/evaluations-rsipa`. Écrans : **« Évaluations du RSIPA »** (`/imports-rsipa`, menu
Suivi) — fichier, essai à blanc, compte rendu ligne par ligne avec choix de l'usager pour chaque ligne ambiguë,
versement, format en vigueur et description d'une version —; carte **« Évaluations du RSIPA »** de la fiche (la plus
récente d'abord, provenance en clair). Formulaires dans le flux, aucun recouvrement; couleur des issues doublée du texte.

## Conséquences

- Positives : Q13 démontrable — l'OEMC et le profil ISO-SMAF ne se ressaisissent plus; chaque valeur versée dit d'où
  elle vient; les formulaires s'en préremplissent avec leur provenance (4.4); la fiche montre les évaluations (3.2). Le
  format réel se décrit à l'écran le jour où l'organisme le fournit, sans livraison.
- Négatives : l'export du RSIPA reste un geste manuel (aucun échange automatisé avec le RSIPA n'est prévu par Q13); une
  ligne ambiguë non tranchée doit être reprise dans un versement suivant; une évaluation versée à tort ne se retire pas
  (ajout seul) — une correction au RSIPA, réexportée, s'ajoute comme une évaluation nouvelle et devient la plus récente.
  L'export du dossier d'un usager (3.8) ne porte pas encore de rubrique « Évaluations du RSIPA » (l'export complet de
  l'établissement, si).
- ⛔ Reste à obtenir de l'organisme : un **export réel du RSIPA** (ou sa spécification) pour confirmer le gabarit
  d'hypothèse — colonnes, encodage, écriture des jours, numéro d'usager RSIPA — et les renseignements qu'il juge
  « pertinents » au-delà du profil, du jour et du score.

## Preuves

- Domaine (100 % lignes et branches des classes ajoutées) : `FormatDImportRsipaTest`, `LectureDuFichierRsipaTest`,
  `AppariementRsipaTest`, `EvaluationRsipaTest`; BDD `usager/evaluations-du-rsipa-lues-d-un-fichier-csv.feature`
  (CE-01 à CE-11).
- Application : `EvaluationsRsipaApplicationTest`, `SourcesDuRsipaTest`; contrats `ContratDuDepotDesEvaluationsRsipa`,
  `ContratDuDepotDesFormatsRsipa`, `ContratDuRepertoireRsipaDesUsagers` (mémoire et JDBC).
- PostgreSQL : `EvaluationsRsipaSurPostgresTest` (contrats, essai, versement, provenance, ré-import, format décrit,
  ajout seul, RLS, commentaires, refus, journal); `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`,
  `ModelesSurPostgresTest` (198). Points d'entrée : BDD `points-d-entree/usager/points-d-entree-des-evaluations-du-rsipa.feature`
  (CE-01 à CE-08).
- Architecture : `ListesMetierArchitectureTest`, `RefusDuDomaineArchitectureTest`, `LecturesJournaliseesArchitectureTest`,
  `FonctionsOffertesArchitectureTest`.
- Interface : Karma `imports-rsipa.spec.ts`, `service-imports-rsipa.spec.ts`, `evaluations-rsipa.spec.ts`,
  `service-evaluations-rsipa.spec.ts`; e2e EF-4.4-3, EF-4.4-4 et EF-3.2-6 (axe-core et recouvrement dans chaque état),
  `scenarios/imports-rsipa.spec.ts` (débordement, recouvrement et cibles de 44 px aux quatre largeurs, chaque état).
