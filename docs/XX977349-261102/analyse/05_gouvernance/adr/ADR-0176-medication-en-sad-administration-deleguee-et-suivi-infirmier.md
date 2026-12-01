# ADR-0176 — Médication en SAD : administration consignée (actes délégués) et suivi infirmier, sans circuit pharmaceutique

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 4.1 et 3.2, précisés par l'addenda 1 (Q40, Q31); story US-561
- **Migration** : Liquibase 218
- **S'appuie sur** : ADR-0004 (référentiels, attributs lus par le code), ADR-0031 (lectures journalisées), ADR-0039 et
  ADR-0056 (consignation par champ d'exercice, catalogues), ADR-0042 et ADR-0130 (chronologie, export complet du
  dossier), ADR-0044 (transaction unique), ADR-0090 (cloisonnement), ADR-0123 (refus à clés), ADR-0166 (prise en charge
  et tâches), US-452 (volets du dossier de santé réglés par champ d'exercice), ADR-0174 (même forme en ajout seul)

## Contexte et problème

L'addenda 1 répond :

- **Q40** — « Le **circuit pharmaceutique complet est exclu** (validation, préparation, distribution). Sont **inclus** :
  la documentation des soins et des **actes délégués liés à l'administration** des médicaments, et le **suivi infirmier
  de la médication** (adhésion à la prise, effets secondaires, réactions ou allergies observées, interventions et suivis
  qui en découlent). »
- **Q31** — la médication est **saisie directement** dans la solution; aucune alimentation par le DSQ ni par une
  pharmacie.

L'existant : le dossier de santé porte déjà le **profil médicamenteux** (`LigneDeMedication` : produit, posologie, voie
du référentiel `voie-d-administration`, source, période, arrêt motivé, doublon et allergie opposée refusés), le **volet
allergique** (`AllergieOuIntolerance`, statut du volet), les **règles de consignation par champ d'exercice** (natures
par volet, US-452) et les **tâches** de la prise en charge (ADR-0166). Il manquait : documenter qu'un médicament du
profil a été administré — ou ne l'a pas été, et pourquoi —, par qui et sous quel champ d'exercice; et suivre la
médication (adhésion, effets, réactions) avec ses suites.

## Facteurs de décision

- **Réutiliser** le profil, le volet allergique, les règles de consignation et les tâches; ne rien créer en parallèle.
- **Acte délégué** : la règle qui ouvre ou refuse l'acte est une **donnée de l'établissement**, vérifiée au serveur,
  refus typé; jamais un `switch` sur la profession.
- En **ajout seul** : corrections par **addendum**; lectures journalisées; cloisonnement par établissement.
- L'exclusion du circuit pharmaceutique doit se **vérifier** par des essais, non par une promesse.
- Ce que l'organisme doit valider (liste des actes délégués, qui les reçoit) ne s'invente pas comme norme.

## Options envisagées

### A. Où porter l'administration

1. **Objet propre `AdministrationDeMedicament` (domaine `sante`), qui cite la ligne du profil, en ajout seul (table
   `administration_de_medicament`)** (retenue).
2. Une note d'intervention (ADR-0039) d'un type « administration ».
3. Un formulaire dynamique (ADR-0010) « feuille d'administration ».
4. Des colonnes ajoutées à la ligne du profil (dernière prise, prochaine prise).

### B. Le contrôle de l'acte délégué

1. **Une nature de règle de consignation `ADMINISTRATION_DE_MEDICAMENT` dont la référence est la voie
   d'administration (catalogue : les voies actives de l'établissement), vérifiée à chaque prise donnée ou non donnée et
   à son addendum** (retenue).
2. Une nature par volet seulement (« administrer des médicaments », toutes voies confondues).
3. Une liste d'actes délégués codée (oral, sous-cutané, gouttes…) et une table « délégation » par intervenant.
4. Une condition sur la profession déclarée au profil.

### C. Le suivi infirmier

1. **Objet propre `ObservationDeLaMedication` (adhésion du référentiel `adhesion-a-la-medication`, effets secondaires,
   réaction, intervention), réglé comme un volet (`SUIVI_DE_LA_MEDICATION`); ses suites passent par les volets
   existants : allergie versée par `TenirLesAllergies`, tâche ouverte par `GererLesTaches`** (retenue).
2. Une note d'intervention libre.
3. Une adhésion codée en énumération (conforme, partielle, non prise).

### D. Corrections

1. **Addendum : une nouvelle consignation nomme celle qu'elle corrige (`corrige_id`, unique) et dit pourquoi; la
   corrigée reste lisible, marquée corrigée** (retenue).
2. Mise à jour en place avec historique.
3. Retrait avec motif (forme des problèmes « consignés par erreur »).

### E. Circuit pharmaceutique

1. **Aucun objet, aucune colonne, aucun point d'entrée de validation, de préparation ou de distribution; essais qui le
   vérifient (domaine, base, points d'entrée)** (retenue).
2. Un statut « validé par la pharmacie » facultatif sur la ligne du profil.

## Décision

**A1.** `AdministrationDeMedicament` (record, en ajout seul) : `Visee` (usager, établissement, **ligne du profil**),
`Geste` (issue `PREVUE` / `DONNEE` / `NON_DONNEE`, heure prévue, heure d'administration, dose en clair, **voie** du
référentiel, motif), `Consignation` (l'intervenant qui consigne — celui qui a accompli l'acte —, l'instant),
`realise` (la prise prévue qu'elle documente) et `addendum`. Chaque issue exige ce qu'elle dit : prévue → heure et dose;
donnée → heure et dose, sans motif; non donnée → motif, sans heure d'administration. On ne consigne pas avant le geste.
`HistoriqueDesAdministrations` dit l'état : `A_FAIRE`, `REALISEE`, `CONSIGNEE`, `CORRIGEE`; une prise prévue ne se
documente qu'une fois; une prise réalisée se corrige par l'administration qui la documente. Un médicament arrêté au
profil ne s'administre plus, mais une administration passée se corrige encore. La voie est celle de la ligne par défaut.
`IssueDAdministration` est une liste technique (chaque issue décide des champs exigés et de l'acte) : classée à
`ListesMetierArchitectureTest`. Option A2 écartée : une note n'a ni dose, ni voie, ni lien à la ligne du profil, et ne
dit pas qu'une prise prévue reste à faire. Option A3 écartée : un formulaire ne se contrôle pas champ par champ contre le
profil et la règle de l'acte. Option A4 écartée : réécrire la ligne effacerait l'histoire des prises.

**B1.** `NatureDeConsignation.ADMINISTRATION_DE_MEDICAMENT` (« administrer un médicament par cette voie »), référence =
identifiant d'une voie du référentiel `voie-d-administration` (catalogue `TypesDUnReferentiel`, existant), gérée à
l'écran des règles de consignation comme les autres natures. `ConsignerUneAdministration` appelle
`ReglesDeConsignation.exigerOuverte(ADMINISTRATION_DE_MEDICAMENT, voie)` pour toute prise **donnée ou non donnée** et
leur addendum; refus `ChampDExerciceNonAutorise` (403) qui nomme le geste. Une **prévision** n'est pas un acte : elle
reste sous la seule permission. La **délégation** s'exprime par les champs d'exercice **reconnus à chaque compte** par
l'administration (ADR-0039) : un établissement qui délègue l'administration orale à une catégorie (p. ex. préposés
formés) ajoute ou reconnaît ce champ et l'ouvre pour la voie orale — sans livraison. Sans règle, la permission
`dossier-sante.dossier.consigner` décide seule, comme pour le profil. **Rien n'est semé** : la liste des actes délégués
(par voie) et des catégories qui les reçoivent **est à valider par l'organisme (à valider, D-02)**; aucune norme
n'est inventée ici. Option B2 écartée : l'administration sous-cutanée et l'orale ne se délèguent pas pareil. Option B3
écartée : une liste codée d'actes serait une norme inventée, et une table de délégation doublerait les champs
d'exercice. Option B4 écartée : la profession déclarée n'est pas une habilitation (ADR-0039).

**C1.** `ObservationDeLaMedication` (record, en ajout seul) : `Sujet` (usager, établissement, ligne du profil
facultative — une observation peut porter sur la médication entière), `Constat` (instant, **adhésion** du référentiel
`adhesion-a-la-medication`, effets secondaires, réaction, intervention, 1 000 caractères chacun), `Suites` (allergie,
tâche), `Consignation`, `addendum`. **Un écart appelle une intervention** : si l'adhésion porte l'attribut
`estUnEcart` (vrai par défaut : une valeur ajoutée sans se prononcer n'exempte pas l'intervenant de dire ce qu'il a fait)
ou si un effet ou une réaction est observé, l'intervention est exigée — à la saisie seulement. Référentiel semé de cinq
valeurs (prise conforme, partielle ou irrégulière, non prise, refus de la personne, non évaluée), renommables et
complétables sans livraison; le modèle de paramétrage passe de 197 à **202** valeurs. Les suites passent par les volets
existants, sous leurs propres droits :
- **allergie versée à la fiche** (critère 3.2) : `TenirLesAllergies.verserUneReactionObservee` — même permission et même
  règle que la consignation d'une allergie; une allergie **encore opposable** de la même substance (sans accent, casse
  ni blancs : `AllergieOuIntolerance.designeLaMemeSubstance`) est **reprise telle quelle**, ni doublée ni écrasée — sa
  criticité et sa réaction ne changent que par une révision motivée; sinon l'allergie est créée avec la réaction
  observée, et le volet passe à « documenté » comme pour toute allergie;
- **tâche** de la prise en charge : `GererLesTaches.ouvrir`, origine `OrigineTache.MEDICATION`, fait déclencheur =
  l'observation.
L'observation, l'allergie et la tâche s'écrivent dans une **transaction unique** (ADR-0044) : un refus de l'une n'en
laisse aucune. Le suivi se règle comme un volet (`SUIVI_DE_LA_MEDICATION`, référence « volet »). Option C2 écartée :
une note libre ne dit ni l'adhésion ni l'écart, et ne verse rien à la fiche. Option C3 écartée : l'adhésion est une
liste que l'établissement doit pouvoir administrer (FONC-T03).

**D1.** Les deux tables portent `corrige_id` (index unique : une consignation ne se corrige qu'une fois) et
`motif_correction` (présent si et seulement si `corrige_id` l'est). Un addendum garde la nature de ce qu'il corrige
(prévision pour prévision, acte pour acte) et le même médicament; il ne documente pas d'autre prise. Option D2 écartée :
une mise à jour réécrit ce qui a été consigné. Option D3 écartée : un retrait ne dit pas ce qui s'est réellement passé.

**E1.** `AdministrationDeMedicament` n'a aucun champ de validation, de préparation ni de distribution (essai du domaine,
BDD CE-09); les tables n'ont aucune colonne de ce nom (`MedicationEnSadSurPostgresTest`); la contrainte des natures de
règle refuse une nature « préparation »; l'API ignore et ne rend pas une validation, une préparation ou une distribution
glissées dans une requête, et n'offre aucune adresse pour elles (BDD points d'entrée CE-10). Option E2 écartée : Q40
exclut le circuit, et un statut vide invite à le remplir.

**Persistance.** Table `administration_de_medicament` (contraintes de vérification par issue, index uniques sur
`realise_id` et `corrige_id`) et `observation_de_la_medication` (Liquibase **218**) : en ajout seul par déclencheur
(`historique_de_la_fiche_en_ajout_seul()`, sauf destruction sur instruction), cloisonnées (`telesoin_cloisonner`),
commentées colonne par colonne, sans clé étrangère vers le profil, les allergies, les tâches ni entre lignes — pour que
la destruction efface les lignes d'un usager sans ordre. Export complet de l'établissement et destruction ciblée sans
classement particulier (colonnes `etablissement`, `usager_id`). La contrainte `ck_regle_de_consignation_nature` reçoit
les deux natures.

**Chronologie et export du dossier.** `SuiviDeLaMedicationALaChronologie` verse administrations et observations, sous la
rubrique « Médication », à la chronologie du dossier et à l'export complet (ADR-0042, ADR-0130); un addendum ne fait pas
disparaître ce qu'il corrige (« corrigé par addendum »).

**Accès et journal.** Lire : `dossier-sante.dossier.consulter` (intervention, pilotage) + titre d'accès et portée
d'équipe — lecture du personnel soignant, non de l'usager ni du proche. Consigner : `dossier-sante.dossier.consigner`
(intervention) + inscription de l'usager + portée d'équipe + règle de l'acte ou du volet. Actes
`CONSULTER_LE_SUIVI_DE_LA_MEDICATION`, `CONSIGNER_UNE_ADMINISTRATION`, `CONSIGNER_UN_SUIVI_DE_LA_MEDICATION`, l'usager
nommé. Adresses : `GET /api/usagers/{usager}/sante/suivi-de-la-medication`, `POST …/administrations`,
`POST …/observations`. Écran : carte « Médication en SAD » de la page du dossier de santé
(`/usagers/:id/dossier-sante`) — administrations (prévoir, consigner donnée ou non donnée, documenter une prise prévue,
corriger par addendum) et suivi infirmier (adhésion, effets, réaction versée au volet, intervention, tâche de suivi);
formulaires dans le flux, rien ne recouvre la page.

## Conséquences

- Positives : Q40 démontrable — l'administration se documente avec dose, voie, heure et intervenant, sous la règle de
  l'acte délégué que l'établissement fixe par voie; le suivi infirmier dit l'adhésion, les effets et les réactions, et
  ses suites atteignent le volet allergique (3.2) et les tâches; tout est en ajout seul, corrigé par addendum, journalisé
  et exporté. Q31 reste vrai : rien n'est importé.
- Négatives : sans règle définie, l'acte délégué n'est contrôlé que par la permission — c'est voulu tant que l'organisme
  n'a pas validé la liste des actes délégués (D-02). La dose est en clair (pas de calcul ni d'unité structurée) : aucun
  contrôle de dose n'est fait, ce qui relèverait du circuit pharmaceutique exclu. La prévision des prises se saisit une à
  une (aucun horaire récurrent généré depuis la posologie).
- À valider par l'organisme : la liste des actes délégués liés à l'administration, par voie, et les catégories
  d'intervenants qui les reçoivent; les adhésions de départ et lesquelles sont des écarts.

## Preuves

- Domaine (100 % lignes et branches) : `AdministrationDeMedicamentTest`, `ObservationDeLaMedicationTest`,
  `ConsignationDesPlansEtDesMesuresTest` (ordre des natures); BDD
  `sante/medication-en-sad.feature` (CE-01 à CE-09).
- Application (100 % des lignes des classes ajoutées) : `MedicationEnSadApplicationTest`; contrat
  `ContratDuDepotDuSuiviDeLaMedication` (mémoire et JDBC); `ConsignationDuDossierDeSanteApplicationTest` inchangé.
- PostgreSQL : `MedicationEnSadSurPostgresTest` (contrat, ajout seul, contraintes, RLS, commentaires, aucune colonne du
  circuit, chronologie); `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`,
  `ExportCompletDuDossierSurPostgresTest`, `ModelesSurPostgresTest` (202). Points d'entrée : BDD
  `points-d-entree/sante/points-d-entree-de-la-medication-en-sad.feature` (CE-01 à CE-11).
- Architecture : `ListesMetierArchitectureTest`, `RefusDuDomaineArchitectureTest`, `LecturesJournaliseesArchitectureTest`.
- Interface : Karma `medication-en-sad.spec.ts`, `service-medication-en-sad.spec.ts` (100 % des lignes et des branches);
  e2e EF-4.1-6 et EF-3.2-6 (cas .md, données JSON, axe-core et recouvrement dans chaque état) et
  `scenarios/medication-en-sad.spec.ts` (quatre largeurs, cibles de 24 px); doublure `medication-en-sad-simulee.ts`.
