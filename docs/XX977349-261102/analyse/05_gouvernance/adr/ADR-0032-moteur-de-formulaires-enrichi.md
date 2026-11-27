# ADR-0032 — Moteur de formulaires enrichi : langage d'expressions partagé, préremplissage par sources déclarées, saisie progressive, applicabilité, essai et retrait daté

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **4.3**, **4.4**, **4.5**, **4.9**, **4.10**, et la part « règles et formulaires » de **1.2** (lot A3, story US-416)
- **Étend** : ADR-0010 (DYN-07, formulaires dynamiques), FONC-T05 (publication immuable), AD-22 (brouillon puis version), AD-36 (porte du dossier de santé)
- **Migration** : Liquibase 079

## Contexte et problème

Le moteur de questionnaires (DYN-07) offre des champs obligatoires, des listes (dont les options tirées
d'un référentiel), des textes, des nombres, des échelles, des oui/non, des conditions d'affichage simples
(« posée si Q vaut A ou B ») et des règles de suite; il publie des versions immuables, et une fiche se relit
avec sa version. Le Devis demande davantage :

- **4.3** — des **calculs**, des **règles conditionnelles** et des **validations croisées**; il manquait aussi
  la date, le choix multiple, les sections et les groupes répétables;
- **4.4** — un **préremplissage** à partir du dossier, avec l'**indication de la provenance**;
- **4.5** — une **saisie progressive** : brouillon, reprise, prévention de la perte;
- **4.9** — des outils configurables **selon la profession, le rôle, le service, le programme, le territoire
  et le contexte d'intervention**;
- **4.10** — **tester** un outil avant de le publier, et le **retirer** sans altérer les documents complétés.

Deux contraintes structurent la réponse. Les expressions doivent donner **le même résultat au serveur et dans
le navigateur**, le serveur faisant foi. Et l'application mobile de l'usager, qui ne connaît que le moteur
d'origine, ne doit jamais recevoir un formulaire qu'elle ne sait pas rendre.

## Facteurs de décision

- Pas d'`eval` ni d'exécution de code arbitraire : un administrateur écrit des expressions, une
  intervenante les évalue à chaque frappe, le serveur à chaque enregistrement.
- Évaluation identique au serveur (Java) et au navigateur (TypeScript), prouvée par des cas communs.
- Compatibilité : toute version publiée et toute fiche existante se relisent à l'identique, sans migration
  destructive; le format des fiches (code → valeur) ne change pas.
- Frontières de contexte : le dossier de santé ne se lit que par `LectureDuDossierDeSante` (AD-36).
- Listes métier : aucune énumération administrable nouvelle (`ListesMetierArchitectureTest`, plafond
  inchangé); le contexte d'intervention est un référentiel.
- Traçabilité et sécurité : permissions en refus par défaut, `@Journalise` sur toute lecture ou écriture du
  contexte « questionnaire », historiques en ajout seul protégés par déclencheur.

## Options envisagées

### A. Calculs, conditions et validations

1. **Petit langage d'expressions déclaratif, analysé et borné, avec deux évaluateurs (Java, TypeScript)
   rejoués contre un fichier de cas commun** (retenue).
2. Évaluer au serveur seulement, l'écran interrogeant l'API à chaque frappe : simple à garantir, mais une
   requête par frappe, aucune aide hors ligne, et l'intervenante attend son calcul.
3. Un moteur existant (JavaScript embarqué, langage d'expressions Spring, JSONLogic) : une dépendance
   nouvelle (interdite par la construction hors ligne), une surface d'exécution bien plus large que le besoin,
   et pour SpEL ou un moteur JavaScript, un risque d'exécution de code.

### B. Préremplissage

1. **Catalogue de sources déclarées dans le code (familles `SourcesDuDossier`), chacune lisant par le port
   de son contexte; un champ nomme une source par son code** (retenue).
2. Requêtes ou chemins libres saisis par l'administrateur : franchit les frontières de contexte et ouvre la
   porte à la lecture de n'importe quelle donnée.

### C. Saisie progressive

1. **Agrégat `SaisieEnCours` distinct de la fiche, enregistré au fil de la saisie, puis finalisé en fiche
   par une validation complète au serveur** (retenue).
2. Fiche « brouillon » dans `reponse_questionnaire` : mêlerait au dossier des réponses non validées.
3. Sauvegarde locale du navigateur seulement : perdue au changement de poste; des renseignements de santé
   resteraient sur un poste partagé.

### D. Retrait

1. **Retrait daté d'une version, consigné en ajout seul, qui retire l'outil sans faire revivre une version
   antérieure** (retenue).
2. Suppression ou désactivation de la version : altère la relecture des fiches, qui référencent la version.
3. Retrait faisant revenir la version précédente : surprenant — on retire souvent une version parce qu'elle
   corrige un défaut de la précédente.

## Décision

### Langage d'expressions (domaine `questionnaire.expression`, navigateur `partage/expressions.ts`)

Grammaire (descente récursive, `Analyseur`) :

```
expression  := ou
ou          := et ( "ou" et )*
et          := non ( "et" non )*
non         := "non" non | comparaison
comparaison := addition ( ("=" | "!=" | "<" | "<=" | ">" | ">=") addition )?
addition    := produit ( ("+" | "-") produit )*
produit     := unaire ( ("*" | "/") unaire )*
unaire      := "-" unaire | primaire
primaire    := NOMBRE | 'TEXTE' | vrai | faux | FONCTION "(" arguments? ")" | CODE | "(" expression ")"
```

- **Noms** : les codes de question (`[A-Za-z_][A-Za-z0-9_]*`, ASCII seulement). Ils sont cherchés dans une
  table des réponses, jamais comme propriétés d'objet (« constructor » ou « __proto__ » ne désignent rien).
- **Fonctions**, liste fermée : `vide`, `contient`, `somme`, `min`, `max`, `nombre`, `arrondi`, `abs`, `si`,
  `jours`, `annees`, `aujourdhui`, `date`, `numerique`. Une fonction inconnue est une erreur d'analyse.
- **Valeurs** : nombre (double IEEE 754, le seul nombre de JavaScript), texte, booléen, jour (jours depuis le
  1970-01-01), liste (groupe répétable, choix multiple) et **inconnu**. L'inconnu se propage : une addition
  dont un terme manque, une comparaison de natures différentes, une division par zéro, un dépassement de
  10¹⁵ rendent « inconnu », jamais une erreur. Logique à trois valeurs, sans court-circuit.
- **Bornes** : 500 caractères, 200 éléments, 20 niveaux d'imbrication, 50 arguments, 15 chiffres par nombre,
  200 caractères par texte, 64 par nom. Une expression hors bornes est refusée à l'enregistrement, avec la
  position du caractère fautif.
- **Écriture** d'une valeur calculée : arrondi au millionième par `Math.round`, écriture la plus courte sans
  notation scientifique; un booléen devient « OUI »/« NON »; l'inconnu n'est pas retenu.
- **Preuve d'identité** : `telesoin/langage-d-expressions/vecteurs-de-conformite.json` (déplacé par ADR-0140, rejoué aussi par l'appareil) (plus de 150
  expressions — cas limites, division par zéro, types, bornes, tentatives d'injection — et des formulaires
  complets) est rejoué par `ExpressionsCasPartagesTest` (Java) et `expressions.spec.ts` (Karma).

Usage : `afficherSi` (condition d'une question), `calcul` (type `CALCUL`), `ValidationCroisee` (ce qui doit
être vrai; violée seulement si fausse, l'inconnu ne bloquant pas : c'est l'obligation de répondre qui exige
une réponse). Une condition ou un calcul ne lit que des questions **antérieures** (aucun cycle, un seul
passage); une validation lit n'importe quelle question et s'affiche sous la question qu'elle désigne.

### Modèle

- `TypeQuestion` gagne `DATE`, `CHOIX_MULTIPLE` (réponse « A,B ») et `CALCUL` (ne se saisit pas).
- `Question` gagne `ProprietesDuChamp` (section, `afficherSi`, `calcul`, source), vide pour toute question
  antérieure. `VersionQuestionnaire` gagne `sections` (dont **répétables**, au plus 50 occurrences; réponses
  sous `CODE[n]`), `validations` et `Applicabilite`. `StructureDuFormulaire` vérifie la cohérence (section
  existante et contiguë, anteriorité, références connues, pas de source dans un groupe répétable).
- `EvaluateurDeFormulaire` évalue une saisie (posées, retenues dont calculs **recalculés au serveur**,
  occurrences, anomalies). `ReponseQuestionnaire.soumettre` l'utilise pour une version enrichie, et garde le
  chemin d'origine, inchangé, pour les autres.

### Compatibilité et application mobile

- La définition enrichie est un document JSON (`enrichissement`, colonne `text`) sur `questionnaire_version`
  et `questionnaire_brouillon`; NULL pour toute version existante, qui se relit à l'identique. Les fiches
  gardent leur format (clé → valeur).
- **Mobile** : `VersionQuestionnaire` refuse de se construire — donc de se publier — pour la destination
  USAGER dès qu'elle utilise une nouveauté (type ajouté, section, expression, source, validation,
  applicabilité). En défense, `ConsulterEspaceUsager` écarte toute version enrichie. L'application mobile ne
  reçoit donc jamais un formulaire qu'elle ne sait pas rendre.

### Préremplissage (4.4)

`CatalogueDesSourcesDuDossier` réunit des familles : fiche de l'usager (`USAGER.DATE_DE_NAISSANCE`,
`USAGER.NOM`, `USAGER.TELEPHONE`, par `DepotUsagers`), dossier de santé (`SANTE.ALLERGIES`,
`SANTE.PROBLEMES_ACTIFS`, `SANTE.MEDICATION_ACTIVE`, `SANTE.STATUT_ALLERGIQUE`, par la seule porte
`LectureDuDossierDeSante`), dernière mesure (`MESURE.<PARAMETRE>`, par `DepotMesures`). La publication et
l'essai refusent une source inconnue. À l'ouverture d'une saisie, les valeurs lues que la question reçoit
sont reportées avec leur `OrigineDuPreremplissage` (source, libellé, valeur lue, date de la donnée); la
provenance tombe dès que l'intervenante modifie la valeur, et celle des fiches finalisées reste consultable.

### Saisie progressive (4.5)

`SaisieEnCours` (table `formulaire_saisie`) : ouverte sur la version en vigueur et attachée à elle,
enregistrée sans validation (clés du formulaire, longueurs et nombre bornés), reprise par **son seul
auteur**, puis finalisée — réponses posées seulement, évaluation complète au serveur, fiche et clôture
écrites dans une même transaction — ou abandonnée. Une finalisation refusée laisse la saisie en cours, ses
réponses enregistrées. Côté web, sauvegarde automatique 1,5 s après la dernière frappe, annoncée dans une
région `role="status"` sans déplacer le focus. Une saisie close ne se modifie plus (déclencheur).

### Applicabilité (4.9)

`Applicabilite` : par dimension (professions, rôles, services, programmes, territoires, contextes), des
codes stables; une dimension vide ne restreint rien, une dimension renseignée exige une valeur connue de la
situation. `SituationDepuisLeDossier` lit la profession au profil, les rôles au contexte, les services de
l'unité de rattachement (port d'attache, lot A1), le territoire et les programmes de l'usager, et le
contexte d'intervention déclaré (référentiel `contexte-d-intervention`, nouveau, déclaré par le module
« questionnaires »). La règle est versionnée avec le formulaire, vérifiée à la liste des applicables, à
l'ouverture et à la saisie directe. C'est une règle de **pertinence**, non d'autorisation : le droit de
remplir reste la permission `questionnaires.formulaires.remplir`.

### Essai et retrait (4.10)

- **Essai** (`POST /api/questionnaires/{code}/essai`) : construit la version que la publication produirait
  (mêmes vérifications) et y évalue une saisie d'exemple; rien n'est écrit, aucun dossier réel n'est lu.
- **Retrait** (`POST /api/questionnaires/{code}/versions/{n}/retrait`, permission nouvelle
  `questionnaires.versions.retirer`, modèle « Pilotage clinique ») : daté au présent ou à l'avenir, motivé,
  une fois par version, en ajout seul (`questionnaire_retrait`, déclencheur). La version en vigueur retirée
  retire l'outil, sans faire revivre une version antérieure; une nouvelle publication le rend disponible.
  Les fiches et les saisies déjà ouvertes gardent leur version.

## Conséquences

### Positives

- Les cinq critères du lot A3 sont couverts par un mécanisme unique, déclaratif et versionné; la preuve de
  l'identité serveur/navigateur est exécutable.
- Aucune version ni fiche existante n'est réécrite; l'application mobile est protégée à la publication et
  à la lecture.

### Négatives et risques

- Deux implémentations du langage à maintenir; toute évolution passe par le fichier de cas commun.
- Arithmétique binaire : `arrondi(2.345, 2)` suit le double IEEE (documenté dans les cas).
- ~~Les modèles de paramétrage (DYN-06) ne transportent pas encore la définition enrichie.~~ Levé par US-453
  (2026-11-24, complément d'ADR-0009) : la définition enrichie voyage et se vérifie dans la cible.
- L'applicabilité par profession s'appuie sur le profil, déclaré par son titulaire : acceptable pour une
  règle de pertinence, insuffisant pour une règle d'accès (à valider).

## Décisions à valider

1. Une dimension d'applicabilité restreinte et une situation qui l'ignore (usager sans territoire,
   profession non déclarée) : l'outil n'est **pas** proposé (choix retenu, prudent).
2. Le brouillon n'est repris que par son auteur.
3. La saisie directe en une fois (`POST /api/formulaires/{code}/usagers/{usager}`) est conservée pour les
   clients d'API; l'écran web passe par la saisie progressive.
4. La sauvegarde automatique est faite au serveur seulement (pas de copie locale du navigateur) : pas de
   renseignement de santé sur un poste partagé; une coupure de réseau prolongée perd au plus la dernière
   frappe non enregistrée.
