# ADR-0143 — Le préremplissage par une donnée du dossier emporté dans le paquet de tournée, comparé au rejeu

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigences** : Devis **6.8** (documenter hors ligne l'information requise à l'intervention, US-538); 4.4
  (préremplissage par les données du dossier)
- **S'appuie sur** : ADR-0032 (moteur de formulaires enrichi, sources du dossier), ADR-0050 et ADR-0078 (paquet de
  tournée chiffré au coffre AES-GCM de l'appareil, échéance), ADR-0084 (réconciliation des conflits), ADR-0118
  (formulaires de la tournée), ADR-0129 (effacement sélectif par MDM), ADR-0140 (langage d'expressions sur l'appareil;
  **complétée** ici), ADR-0031 (lectures journalisées)
- **Migration** : aucune (Liquibase 195 réservé, non utilisé — rien n'est persisté de neuf : le paquet n'est pas gardé
  au serveur, et la saisie en conflit garde déjà sa forme rejouable)

## Contexte et problème

Après ADR-0140, un seul formulaire de l'intervenante restait « à remplir en ligne » : celui dont une question se
préremplit d'une donnée du dossier (critère 4.4 — la date de naissance, le nom ou le téléphone de la fiche, les
allergies du dossier de santé, la dernière mesure). En ligne, `SaisirUnFormulaire.ouvrir` lit ces valeurs au moment
d'ouvrir la saisie. Hors ligne, il n'y a pas de lecture possible : soit la valeur part avec le paquet, soit la question
reste vide, soit le formulaire reste en ligne.

Emporter une donnée du dossier, c'est l'écrire sur un téléphone; et une valeur lue le matin peut avoir changé à midi.
Il faut donc trois garanties : n'emporter que le **minimum nécessaire**, le **protéger** comme le reste du paquet, et
**ne pas consigner en silence** une valeur périmée comme si elle venait d'être constatée.

## Options considérées

1. **Emporter au paquet, par usager visité et par formulaire emporté, les seules valeurs que ses questions déclarent,
   lues sous les droits de l'intervenante et datées de la lecture; préremplir à l'écran avec « valeur du dossier au
   … »; au rejeu, relire la valeur courante et, si celle que la réponse a reprise a changé, garder la saisie en conflit**
   (retenue).
2. Laisser ces formulaires en ligne (ADR-0140) : écartée — c'est le reste à faire nommé du critère 6.8.
3. Emporter le formulaire sans les valeurs (question vide hors ligne) : écartée — l'intervenante ressaisit de mémoire ce
   que le dossier sait, et le formulaire ne se remplit pas comme en ligne.
4. Emporter les sources entières (fiche, dossier de santé, mesures) et préremplir sur l'appareil : écartée — contraire à
   la minimisation; l'appareil n'a besoin que des valeurs que les questions nomment.
5. Au rejeu, écraser la réponse par la valeur courante du dossier : écartée — l'intervenante a pu agir sur la valeur
   vue pendant la visite; la remplacer effacerait cette trace (même raisonnement que `ConcordanceDesCalculs`).
6. Signaler un écart dès que la valeur du dossier a changé, même quand l'intervenante a changé sa réponse : écartée —
   une réponse modifiée est la sienne (la provenance d'`OrigineDuPreremplissage` tombe alors); ce serait un conflit sans
   objet, qui encombre la réconciliation.

## Décision

- **Domaine** : `VersionQuestionnaire.seRemplitHorsLigne()` admet aussi le préremplissage (toute version se remplit
  désormais hors ligne; la décision reste au domaine). `Question.seRemplitHorsLigne` disparaît. Une question préremplie
  n'exige aucune version du langage.
- **Composition du paquet** (`TelechargerLaTournee`) : pour chaque usager visité, une fois les formulaires adaptés à
  l'appareil (`pourUnAppareil`), le port `FormulairesDeTerrain.preremplissages` reçoit les **seuls formulaires
  remplissables** — un formulaire nommé sans ses questions n'emporte rien du dossier — et l'instant de la composition.
  Par défaut, le port n'emporte rien (refus par défaut). `VueDossier.preremplissages` porte des
  `PreremplissageDeTournee` (formulaire, question, libellé de la source, valeur, `lueA`), et rien d'autre.
- **Lecture** : `SaisirUnFormulaire.preremplirLaTournee` (module des questionnaires) lit, pour chaque version emportée,
  les sources que ses questions déclarent par le `CatalogueDesSourcesDuDossier` — chaque famille par les ports de son
  contexte, sous les droits de l'intervenante, comme à l'ouverture en ligne. Elle porte
  `@Journalise(PREREMPLIR_LES_FORMULAIRES_DE_LA_TOURNEE)`, acte clinique distinct du téléchargement
  (`LecturesJournaliseesArchitectureTest`).
- **Protection sur l'appareil** : les valeurs sont dans le paquet, donc chiffrées au coffre (AES-GCM 256, clé au
  trousseau, ADR-0050/0078), effacées à l'échéance `expireA` et par l'ordre d'effacement MDM, **inchangés** (ADR-0129).
  La fiche en file garde les valeurs reprises, chiffrées avec elle.
- **Écran** (`FormulairesDeVisite`) : le formulaire s'ouvre prérempli; sous la question, « Valeur du dossier au
  <jour> — <source> », le jour de la lecture au calendrier de l'établissement (`VuePaquet.fuseau`). La personne garde ou
  remplace la valeur.
- **Rejeu** : la saisie renvoie, pour les seules réponses qui reprennent telles quelles une valeur emportée,
  `formulaire.preremplissages` = `{question: {valeur, lueA}}`. `RemplirUnFormulaire` relit la valeur courante (même
  catalogue, droits de la personne qui synchronise) et `ConcordanceDuDossier` compare : valeur changée ou retirée du
  dossier → `RegleMetierViolee` (`refus.domaine.questionnaire.valeur-du-dossier-changee` / `-retiree`, citant le jour de
  la lecture, la valeur emportée et la courante) → la synchronisation garde la saisie **en conflit** avec ses réponses et
  ouvre une tâche de réconciliation (ADR-0084), comme pour un calcul divergent. Ce qu'annonce l'appareil ne sert qu'à
  comparer; seules comptent les questions que la version déclare préremplies.
- **Réconciliation** : appliquer une saisie en conflit la rejoue **sans** comparaison au dossier
  (`SaisieDeFormulaire.sansPreremplissages`) : l'équipe a vu l'écart; la comparer encore la refuserait pour la même
  raison. La forme rejouable garde les valeurs reprises (`dossier.<question>`, `dossierLuA.<question>`).
- **Compatibilité** : un appareil antérieur ignore `preremplissages` et laisse la question vide; il n'envoie rien à
  comparer. Un serveur antérieur n'envoie rien : l'appareil ouvre le formulaire vide.

## Conséquences

- 6.8 : plus aucun formulaire de l'intervenante n'est « en ligne seulement ». Restent externes (⛔) la démonstration
  sur appareil physique et la durée maximale de conservation hors ligne (question 6.8), qui conditionne l'échéance du
  paquet — donc la durée pendant laquelle une valeur du dossier peut résider sur l'appareil.
- Le paquet transporte davantage de renseignements (les valeurs nommées par les questions des formulaires applicables);
  l'EFVP de la tournée doit les compter parmi ce qui part sur l'appareil.
- Une valeur reprise qui a changé depuis le téléchargement produit un conflit à revoir; une valeur modifiée par
  l'intervenante n'en produit pas.
- Un nouvel acte au journal (`PREREMPLIR_LES_FORMULAIRES_DE_LA_TOURNEE`), une ligne par usager visité au
  téléchargement.
- Essais : `ConcordanceDuDossierTest`, `PreremplissageDeTourneeTest`, `FormulaireHorsLigneTest` (domaine, 100 %);
  `TourneeApplicationTest`, `SaisirUnFormulaireTest`, `RemplirUnFormulaireTest`, `SaisieRejouableTest`,
  `ReconciliationApplicationTest`; BDD US-538 (CE-01 à CE-05); `AdaptateursDesFormulairesDeTerrainTest`,
  `TerrainControllerJsonTest`, `*ArchitectureTest*`; mobile `formulaires.test.ts`, `coffre.test.ts`.
