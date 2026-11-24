# ADR-0039 — Consignation par champ d'exercice, addenda, notes tardives et corrections motivées par type d'information

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis, Conformité fonctionnelle 4.1 (chaque catégorie d'intervenants documente ce qui
  relève de son rôle et de son champ d'exercice), 4.6 (notes tardives, addendas et corrections sans masquer
  ni remplacer l'original), 4.7 (correction associée à son auteur, sa date, son heure et, lorsque requis, son
  motif)
- **Story** : US-421 (lot D2)
- **Prolonge** : ADR-0018 (historique clinique en ajout seul), ADR-0023 (corrections motivées), ADR-0031
  (journalisation), ADR-0032 (moteur de formulaires enrichi), ADR-0007 (rôles dynamiques)

## Contexte et problème

Trois écarts restaient ouverts après les lots A3 et D1 :

- **4.1** : la consignation tenait à une seule permission (`dossier-sante.dossier.consigner`,
  `questionnaires.formulaires.remplir`). Rien ne distinguait l'infirmière, la travailleuse sociale ou
  l'ergothérapeute; l'écran proposait à toutes les mêmes types de note et les mêmes formulaires.
- **4.6** : la seule correction était la rectification (AD-24). Ni addenda distinct, ni note tardive
  signalée (l'écart entre `realiseeA` et `consigneeA` existait sans être montré), ni correction d'une fiche
  de formulaire remplie.
- **4.7** : la rectification d'une note exigeait un motif, codé en dur; aucune règle par type
  d'information, et rien pour les fiches.

Le profil de la personne porte déjà une profession (référentiel « profession »), mais il est **déclaré par
son titulaire** : il ne peut décider de rien (`ProfilUtilisateur`, « jamais une source d'autorisation »).

## Facteurs de décision

- Mandat « tout dynamique » : ni catégorie d'intervenants ni délai codés; l'établissement décide.
- Refus par défaut et vérification au serveur, quel que soit l'écran.
- Ajout seul imposé par la base, comme les lots précédents; aucune ligne passée réécrite.
- Ne rien inventer : aucun partage des champs d'exercice ni aucun délai légal n'est semé.
- Dépendances de modules : les questionnaires ne requièrent pas le dossier de santé; la règle doit vivre
  plus bas que les deux.

## Options envisagées

**Source du champ d'exercice d'une personne**

1. **Champs d'exercice attribués par l'administration à chaque compte**, valeurs du référentiel
   « profession », registre de mouvements en ajout seul (retenue).
2. La profession déclarée au profil — écartée : autodéclarée, elle n'autorise rien.
3. Des permissions par champ d'exercice dans le catalogue des modules — écartée : une liste codée
   (« infirmière », « TS »…), contraire au mandat, et une livraison par nouvelle profession.
4. Un champ d'exercice porté par les rôles d'établissement — écartée pour ce lot : changerait le modèle
   versionné des rôles (VersionDeRole) et son écran, pour un gain nul sur l'exigence; reste possible plus tard.

**Où déclarer la règle d'un type**

1. **Table de règles par (nature, référence)** — type de note ou formulaire — avec champs autorisés et motif
   exigé, définitions en ajout seul (retenue).
2. Attributs de la valeur du référentiel des types (texte « codes séparés par des virgules ») — écartée :
   aucune intégrité référentielle, et rien d'équivalent pour les formulaires.

**Addenda** : table propre rattachée à la note (retenue) plutôt qu'une note de plus — une note compte dans
la charge d'intervention (durée) et se lirait comme une intervention nouvelle.

**Correction de fiche** : fiche nouvelle (même formulaire, même version, même moteur de validation) et lien
`fiche_correction` (retenu); la fiche d'origine n'est jamais touchée.

## Décision

- **Contexte `exercice`** (module `identite`, socle) : `RegleDeConsignation` (établissement, nature
  `TYPE_DE_NOTE` | `FICHE_DE_FORMULAIRE`, référence, champs autorisés, motif exigé, signature),
  `ChampsDExercice` rejoués depuis `MouvementDExercice`, `MotifDeCorrection` construit **seulement** par la
  règle (`RegleDeConsignation.motif`) : `NoteIntervention.rectifier` et `CorrectionDeFiche.corriger` ne
  reçoivent qu'un motif vérifié — l'oubli de la règle est inexprimable. Refus : `ChampDExerciceNonAutorise`
  (refus d'accès, 403).
- **Règle par défaut**, tant que l'établissement n'en définit pas : aucun champ exigé (la permission seule,
  comme avant), motif de correction **exigé** (lecture prudente de « lorsque requis », continuité
  d'ADR-0023).
- **Vérification au serveur** : consigner, rectifier, ajouter un addenda (type de note); remplir, ouvrir et
  finaliser une saisie, corriger une fiche (formulaire). Les listes (`GET /api/interventions/types-permis`,
  `GET /api/formulaires`, formulaires applicables) ne proposent que ce qui est permis.
- **Note tardive** : `NoteIntervention.estTardive(seuil)` — consignée plus de `seuil` après l'intervention;
  jamais une rectification. Seuil : paramètre `dossier-sante.noteTardiveApresMinutes` (60 à 43 200),
  **défaut de produit 1 440 min (24 h)**, non une valeur réglementaire : une note écrite le lendemain ou
  plus tard se lit autrement qu'une note écrite au retour de la visite; l'établissement l'ajuste (question à
  l'organisme). Le seuil est une durée : il ne dépend pas du fuseau; le paramètre, lui, se lit au calendrier
  de l'établissement (DYN-05). Les écrans montrent l'instant de consignation et le délai, en mots.
- **Addenda** : `NoteIntervention.completer` → `AddendaDeNote`, après la note, relu sous elle; la note n'est
  ni rectifiée ni modifiée.
- **Correction de fiche** : `RemplirUnFormulaire.corriger` revalide la fiche nouvelle dans la version de
  l'originale (même si elle a été retirée depuis), au jour de l'établissement; refuse une correction
  identique, d'un autre formulaire, d'une autre version ou d'un autre usager.
- **Persistance** (Liquibase 085, PostgreSQL et H2, `COMMENT ON` partout, établissement sur chaque table) :
  `regle_de_consignation`, `regle_de_consignation_champ`, `champ_d_exercice_mouvement` (rang par compte),
  `note_intervention_addenda`, `fiche_correction`. Déclencheurs `consignation_en_ajout_seul()` (fin de
  contrat seule) et `complements_cliniques_en_ajout_seul()` (fin de contrat ou usager sur instruction).
- **Adresses** : `GET /api/consignation/regles`, `PUT /api/consignation/regles/{nature}/{reference}`,
  `GET /api/consignation/comptes/{compte}/champs`, `POST /api/consignation/comptes/{compte}/champs/{champ}`,
  `POST …/{champ}/retrait`, `GET /api/interventions/types-permis`, `POST /api/interventions/{note}/addenda`,
  `POST /api/formulaires/usagers/{usager}/fiches/{fiche}/correction`; les vues des notes et des fiches
  portent addenda, note tardive, motif exigé et liens de correction.
- **Permission** `identite.exercice.administrer` (modèle « Administration de l'établissement »); écran
  `/regles-de-consignation`. Actes journalisés, ajoutés en fin d'énumération : `AJOUTER_UN_ADDENDA`,
  `CORRIGER_UNE_FICHE_DE_FORMULAIRE` (cliniques), `DEFINIR_UNE_REGLE_DE_CONSIGNATION`,
  `ADMINISTRER_LES_CHAMPS_D_EXERCICE`.

## Conséquences

- **Positives** : 4.1, 4.6 et 4.7 démontrables de bout en bout; aucune catégorie ni délai codés; trace
  complète (registres en ajout seul, journal); continuité stricte pour un établissement qui ne définit rien.
- **Négatives** : un établissement qui restreint un type doit d'abord reconnaître les champs d'exercice de
  ses comptes, sans quoi plus personne ne le consigne (l'écran le dit : « Aucun type de note ne vous est
  permis »). Le code de formulaire d'une règle n'est pas vérifié contre le catalogue (le module des
  questionnaires n'est pas requis par celui des comptes). Une fiche d'une version qui n'est plus offerte se
  corrige par l'adresse, non à l'écran.
- **Hors portée** : vérifier les champs d'exercice auprès d'un ordre professionnel; reconstituer les
  champs d'exercice du passé.

## Conformité

- Domaine : `ConsignationParChampDExerciceTest`, `CorrectionDeFicheTest`, `DossierCliniqueEcritureSeuleTest`;
  scénarios BDD `US-421-*` (domaine, application, points d'entrée).
- PostgreSQL : `ConsignationSurPostgresTest` (déclencheurs, règle la plus récente, rang du registre,
  journal), `DestructionSurPostgresTest` (tables et fonctions protégées, destruction ciblée),
  `DonneesDeLEtablissementSurPostgresTest` (export).
- Interface : `consignation-par-champ-d-exercice.spec.ts` (axe-core par état, quatre largeurs),
  `mise-en-page.spec.ts`.

## Complément (2026-11-24, US-452, Liquibase 141) — volets du dossier de santé

La même règle s'étend aux quatre volets du dossier de santé : **problèmes de santé, allergies, médication et
consultations** (natures `PROBLEME_DE_SANTE`, `ALLERGIE`, `MEDICATION`, `CONSULTATION`, catalogue
`VoletDuDossierConsignable`).

- **Une règle par volet, non par ligne** : la référence est le volet entier (`volet`). Une ligne de problème, de
  médication ou d'allergie n'a pas de type avant d'être écrite; régler par catégorie d'allergie ou par type de
  consultation se fera par une nature de plus, sans toucher celles-ci. Écartée : régler les consultations par type
  dès maintenant — l'écran de consultation choisit son type dans le référentiel générique, et le filtrer
  demanderait une liste propre sans demande exprimée de l'organisme (D-02).
- **Vérifiée au serveur à chaque écriture** : consigner, résoudre et retirer un problème; consigner, réviser et
  déclarer « aucune allergie connue »; consigner et arrêter une médication; consigner, rectifier et conclure une
  consultation (`ChampDExerciceNonAutorise`, 403), juste après la permission, avant toute lecture du dossier.
- **L'écran ne propose que ce qui est permis** : `GET /api/sante/volets-permis` rend, pour la personne connectée,
  les volets qu'elle peut écrire — permission **et** champ d'exercice; sans réponse, l'écran n'offre aucune
  écriture.
- **Aucune semence** : sans règle, la permission seule décide, comme avant. Le partage des volets entre champs
  d'exercice est une décision de l'établissement et de ses ordres professionnels (D-02).
- L'agent d'inscription, qui recueille les allergies, est soumis à la règle du volet allergique comme les autres :
  c'est à l'établissement de lui reconnaître un champ si le volet est réservé.

Conformité : `ConsignationDuDossierDeSanteApplicationTest`, BDD `US-452-*` (application; points d'entrée sur
PostgreSQL, CE-45 à CE-51), Karma `dossier-sante.spec.ts`, Playwright `consignation-du-dossier-de-sante.spec.ts`.

## Liens

ADR-0007 · ADR-0018 · ADR-0023 · ADR-0031 · ADR-0032 · ADR-0056 · Liquibase 085, 141 · US-452 · Devis 4.1, 4.6, 4.7.
