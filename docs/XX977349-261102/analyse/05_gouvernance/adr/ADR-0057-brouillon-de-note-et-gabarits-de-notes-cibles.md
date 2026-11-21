# ADR-0057 — Brouillon de note d'intervention, prévention de la perte et gabarits de notes ciblés

- **Statut** : Proposé
- **Date** : 2026-11-21
- **Exigences** : Devis **4.5** (saisie progressive avec brouillon, reprise ultérieure et prévention de la
  perte de données — part « notes » et « mobile ») et **4.9** (gabarits de notes configurables selon la
  profession, le rôle, le service, le programme, le territoire et le contexte d'intervention — part « notes »)
- **Story** : US-421 (lot D4)
- **Prolonge** : ADR-0032 (saisie progressive et applicabilité des formulaires), ADR-0039 (consignation par
  champ d'exercice), ADR-0050 (tournée hors ligne, coffre chiffré), AD-24 (note en écriture seule)
- **Migration** : Liquibase 100

## Contexte et problème

Le lot A3 a rendu progressive la saisie des **formulaires** (`SaisieEnCours`, ADR-0032) et les a ciblés par
une règle d'applicabilité à six dimensions. Deux écarts restaient, nommés aux lignes 4.5 et 4.9 :

- une **note d'intervention** s'écrivait d'un trait, dans un champ d'une ligne, et partait au dossier au clic;
  ce qui n'était pas consigné se perdait à la fermeture de l'onglet ou à une navigation;
- sur l'application **mobile** de l'intervenant (lot F), le texte d'une note en cours n'était gardé nulle part
  avant sa mise en file;
- aucun **gabarit de note** n'existait, donc rien à cibler.

## Facteurs de décision

- Une note inscrite reste un fait en écriture seule (AD-24); un brouillon n'en est pas un et ne doit jamais
  être lu comme tel.
- L'inscription d'un brouillon obéit exactement aux règles de la consignation : permission, portée d'équipe,
  suivi ouvert, type actif, champ d'exercice (ADR-0039).
- Réutiliser le ciblage des formulaires plutôt que d'en écrire un second.
- Mobile : rien en clair sur l'appareil; sans trousseau, le dire, sans contournement (ADR-0050).
- Ne rien inventer : aucun gabarit n'est semé.

## Options envisagées

### Brouillon de note

1. **Agrégat `BrouillonDeNote` propre au contexte des interventions, table `note_brouillon`** (retenue) —
   même patron que `SaisieEnCours` (auteur seul, enregistrement sans exigence, clôture une fois, déclencheur).
2. Réutiliser `SaisieEnCours` — écartée : elle est attachée à une **version de formulaire** (clés de
   questions, évaluateur, finalisation en `ReponseQuestionnaire`); y loger une note demanderait un faux
   formulaire « note » et déformerait l'agrégat et sa table.
3. Une colonne « brouillon » dans `note_intervention` — écartée : mêlerait au dossier, aux rapports et à la
   charge (section 12) des notes non inscrites, et la table est en ajout seul.
4. Copie locale du navigateur — écartée pour la même raison qu'en A3 : un renseignement de santé resterait
   sur un poste partagé, et perdu au changement de poste.

### Gabarits de notes

1. **`GabaritDeNote` versionné en ajout seul, portant l'`Applicabilite` des formulaires; codes vérifiés par
   `CiblerUnFormulaire.exigerConnue`; situation lue par `SituationsDeSaisie`** (retenue).
2. Gabarits comme formulaires d'une destination nouvelle — écartée : un gabarit est un texte de départ, non
   une structure de questions; la saisie d'une note resterait à part.
3. Attributs du référentiel des types de note — écartée : un texte multiligne et six dimensions n'ont pas leur
   place dans des attributs de valeur.

### Prévention de la perte à l'écran

1. **Garde de route `canDeactivate` qui laisse la saisie ouvrir son propre dialogue (enregistrer et quitter,
   quitter sans enregistrer, rester), plus l'avertissement natif `beforeunload` pour l'onglet fermé**
   (retenue).
2. `window.confirm` — écartée : hors des contrôles d'accessibilité, deux choix seulement.

## Décision

### Domaine et persistance

- `domain/intervention/BrouillonDeNote` : `Contenu(type?, texte, dureeMinutes?, realiseeA?)` borné comme la
  note (4 000 caractères, 1 à 480 minutes); `enregistrer`, `aInscrire` (nomme ce qui manque, sans rien
  changer), `marquerInscrit` (même usager, même auteur), `supprimer`; statut `StatutDeBrouillon` (`EN_COURS`,
  puis `INSCRIT` ou `SUPPRIME`, une fois). Un brouillon clos **ne garde plus de texte** : inscrit, le texte vit
  dans la note; supprimé, il n'avait pas à rester. L'instant de réalisation, faute d'être précisé, est
  l'ouverture du brouillon : une inscription tardive se signale comme note tardive (critère 4.6).
- `domain/intervention/GabaritDeNote` : code stable, version, libellé, type amorcé facultatif, texte de départ,
  `Applicabilite` (domaine des questionnaires, que le module « dossier-sante » requiert déjà par
  « telesurveillance »), actif; `definir` produit la version suivante; un retrait est une version inactive.
- Liquibase **100** : `note_brouillon` (contraintes de clôture : texte vide une fois clos) et
  `gabarit_de_note` (unicité établissement-code-version), `COMMENT ON` partout. Déclencheurs PostgreSQL :
  `brouillon_de_note_clos_fige()` (nouvelle; seule la mise à jour d'un brouillon en cours, sans changer ce qui
  l'identifie; suppression par destruction sur instruction seulement) et, pour les gabarits, la fonction
  existante `configuration_versionnee_en_ajout_seul()`. Export et destruction : automatiques (colonnes
  `etablissement` et `usager_id`).

### Application

- `RedigerUneNote` : `gabaritsProposes` (actifs, applicables à la situation, et dont le type est ouvert à la
  personne), `ouvrir` (vide ou amorcé par un gabarit revérifié), `mesBrouillons`, `reprendre`, `enregistrer`,
  `supprimer`, `inscrire`. Mêmes droits que la consignation (`dossier-sante.dossier.consigner`, portée
  d'équipe); un brouillon d'une autre personne **n'existe pas** (404).
- `inscrire` passe par `DocumenterUneIntervention.preparer`, extrait de `consigner` sans changement de règle;
  la note et la clôture s'écrivent dans une transaction (`DepotBrouillonsDeNotes.inscrire`). Un refus laisse
  le brouillon en cours.
- `DefinirLesGabaritsDeNotes` : permission `questionnaires.questionnaires.configurer` (les gabarits sont des
  outils cliniques, configurés avec les formulaires); codes du ciblage et type vérifiés.
- Journal : `REDIGER_UN_BROUILLON_DE_NOTE`, `CONSULTER_LES_BROUILLONS_DE_NOTE` (cliniques) et
  `DEFINIR_UN_GABARIT_DE_NOTE`, ajoutés en fin d'énumération; l'inscription est un `CONSIGNER_INTERVENTION`.

### Adresses

`GET|POST /api/interventions/usagers/{usager}/brouillons`,
`GET|PUT|DELETE /api/interventions/usagers/{usager}/brouillons/{brouillon}`,
`POST /api/interventions/usagers/{usager}/brouillons/{brouillon}/inscription`,
`GET /api/interventions/usagers/{usager}/gabarits?contexte=`, `GET /api/interventions/gabarits`,
`PUT /api/interventions/gabarits/{code}`. Le PUT et le DELETE portent sur le brouillon, jamais sur une note.

### Interface web

- `ts-redaction-de-note` (dossier de l'usager) : « Mes brouillons », contexte d'intervention et gabarit,
  nature, durée, texte multiligne; sauvegarde automatique 1,5 s après la dernière frappe, à la sortie d'un
  champ et sur demande, annoncée dans une région `role="status"` sans déplacer le focus; « Inscrire la note »,
  « Supprimer le brouillon », « Nouvelle note ». L'écran ne consigne plus d'un trait : l'adresse
  `POST /api/interventions/usagers/{usager}` reste pour les clients d'API et la synchronisation de terrain.
- `SaisiesProtegees` et `gardeDesSaisiesProtegees` (route du dossier) : dialogue accessible avant de quitter
  une saisie non enregistrée; `beforeunload` à la fermeture de l'onglet.
- `ts-gabarits-de-notes` (écran des questionnaires) : liste, définition, ciblage par les mêmes dimensions,
  retrait et rétablissement.

### Mobile

`BrouillonsDeTerrain` garde la note en cours, visite par visite, dans une troisième entrée du coffre
(`brouillons`) : **chiffrée** quand le trousseau et le chiffrement sont là, **en mémoire seulement** sinon —
ce qui est le cas aujourd'hui (ADR-0050 : `expo-secure-store` et un chiffrement natif restent à installer);
l'écran le dit. Le brouillon expire avec le paquet, s'efface à la mise en file et à la déconnexion. Il ne
monte pas au serveur.

## Conséquences

### Positives

- 4.5 démontrable pour les notes (web) : brouillon au serveur, reprise, inscription explicite, avertissement
  de sortie; et pour le mobile, dans la mesure du coffre existant.
- 4.9 démontrable pour les gabarits de notes, avec le ciblage même des formulaires.
- Aucune règle de consignation dupliquée : l'inscription passe par la même préparation que la consignation.

### Négatives et risques

- Deux mécanismes de brouillon voisins (formulaires, notes) : même patron, tables distinctes.
- Mobile : tant que le trousseau natif manque, la note en cours ne survit pas à la fermeture de l'application;
  c'est dit à l'écran, non contourné.
- Le brouillon d'une personne qui quitte l'établissement reste en cours jusqu'à la destruction de
  l'établissement ou de l'usager; aucune épuration propre aux brouillons n'est définie.

## Décisions à valider

1. La permission de configurer les gabarits est celle des formulaires (`questionnaires.questionnaires.configurer`).
2. Un brouillon clos ne garde pas son texte (minimisation).
3. Sans instant de réalisation précisé, la note inscrite est réputée réalisée à l'ouverture du brouillon.
4. La profession lue pour le ciblage reste celle du profil, déclarée par son titulaire (comme ADR-0032).
5. Le brouillon mobile n'est pas synchronisé au serveur.

## Conformité

- Domaine : `NotesProgressivesEtGabaritsTest`; BDD `US-421-notes-progressives-et-gabarits` (domaine,
  application) et `US-421-points-d-entree-des-notes-progressives`.
- Application : `RedigerUneNoteTest`.
- PostgreSQL : `NotesProgressivesSurPostgresTest`, `DestructionSurPostgresTest` (tables et fonction protégées,
  destruction ciblée), `DonneesDeLEtablissementSurPostgresTest` (export).
- Interface : `redaction-de-note.spec.ts`, `service-redaction-de-note.spec.ts`, `saisies-protegees.spec.ts`,
  `gabarits-de-notes.spec.ts`; Playwright `scenarios/notes-progressives.spec.ts` (axe-core, quatre largeurs :
  brouillon enregistré, repris, avertissement de sortie, inscription; gabarits).
- Mobile : `essais/brouillons-de-note.test.ts`.

## Liens

ADR-0032 · ADR-0039 · ADR-0050 · AD-24 · Liquibase 100 · Devis 4.5, 4.9.
