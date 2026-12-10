# ADR-0208 — Refus des exceptions spécialisées et de l'évaluateur des formulaires passés aux clés

- **Statut** : Accepté
- **Date** : 2026-12-09
- **Exigence** : Devis **1.2** (interface servie en français et en anglais)
- **S'appuie sur** : ADR-0121 (refus du serveur dans la langue choisie), ADR-0123 (refus du domaine par clé, plafond 0
  au 2026-12-01), ADR-0032 (langage d'expressions et évaluateur des formulaires)
- **Story** : US-604
- **Migration** : aucune

## Contexte et problème

Au 2026-12-01, `RefusDuDomaineArchitectureTest` tenait à **0** les refus construits sans clé — mais il ne comptait que
`new RegleMetierViolee(…)`, `new AccesRefuse(…)` et `new RessourceIntrouvable(…)`. Deux familles lui échappaient et
restaient rédigées en français seul :

1. **Les exceptions spécialisées**, qui dérivent des trois refus de base : 43 classes, dont 24 ne recevaient qu'un
   message (`ReferentielInvalide`, `EvenementDeSecuriteInvalide`, `RequeteAnalytiqueInvalide`, `CycleDeVieInvalide`,
   `ConfigurationInvalide`, `RoleInvalide`, `MoteurIaInvalide`, `AutorisationIaInvalide`, `NoteDeVersionInvalide`,
   `LibelleInvalide`, `LivraisonInvalide`, `ClePubliqueIllisible`, `EcranInvalide`, `DependanceInvalide`,
   `DeclarationEnDouble`, `CleTropFaible`, `AutorisationIaRequise`, `ModuleSocle`, `ModuleRequisParUnAutre`,
   `DependanceInactive`, `MoteurHorsDuCanada`, `ChampDExerciceNonAutorise`, `ConsentementManquant`,
   `EnvironnementIncompatible`) et 13 rédigeaient le leur (`ModuleInactif`, `FonctionnaliteNonOfferte`,
   `PermissionsIncompatibles`, `SceauDUnAutreFournisseur`, `AccuseDeReceptionRefuse`,
   `ConnexionInstitutionnelleExigee`, `DossierArchiveEnLectureSeule`, `RemiseDeFinDeContratManquante`,
   `NatureDEnvironnementInconnue`, `FichierRefuseParLAntivirus`, `EmpreinteDisparue`,
   `BaseDeProductionHorsDeLaProduction`, `BaseHorsProductionEnProduction`) : **291 refus distincts** (autant de clés).
2. **L'évaluateur** : `ExpressionInvalide` (19 refus du langage d'expressions, dont l'arité vérifiée par `Fonctions`)
   et les **8 messages de champ** d'`EvaluateurDeFormulaire`, que le refus d'une fiche citait tels quels dans son
   paramètre `{{anomalies}}` — le refus traduit encadrait donc un détail resté en français.

## Décision

### 1. Les exceptions spécialisées reçoivent la clé comme leurs parents

- Le constructeur `(String message)` des 24 classes qui recevaient un message est **remplacé** par
  `(String cle, String gabarit, ParametreDeRefus... parametres)`, relayé au parent : un refus spécialisé sans clé
  ne se compile plus. Leurs 262 constructions sont réécrites comme le lot du 2026-12-01 (littéral → gabarit;
  `"%s"`, `"%d"` → paramètres `{{nom}}` typés, texte français inchangé mot pour mot).
- Les 13 classes qui rédigent leur refus le rédigent par clé (`super("refus.…", gabarit, paramètres…)`); celles qui
  le recevaient tout fait reçoivent un `MotifDeRefus` (`ModuleInactif` protégé, pour `FonctionnaliteNonOfferte`;
  `ConsentementManquant`, que lève `VerdictDeConsentement`, désormais porteur du `MotifDeRefus` rédigé par
  `FinaliteDeConsentement` — `motif()` rend toujours le français).
- Les refus qui choisissaient leur phrase par une alternative (`DecisionDeLOrganisme`, semence de référentiel) en
  ont deux, une par branche, plutôt qu'un fragment français passé en paramètre.

### 2. Un refus peut en citer d'autres, traduits à leur tour

- `ParametreDeRefus` gagne la variante `Motifs` (`motifs(nom, liste)`, `motif(nom, motif)`) : des refus cités à la
  suite, séparés d'une espace. En français, chacun rend son français (le texte d'avant, mot pour mot); à la
  frontière, `GestionnaireErreurs` traduit **chacun** par sa clé, et garde le français de celui qui n'est pas
  traduit.
- `ExpressionInvalide` encadre son détail : `refus.domaine.questionnaire.expression-invalide` = « Expression invalide
  (position {{position}}) : {{detail}} », le détail portant sa clé `refus.domaine.questionnaire.expression.<sujet>`
  (mêmes sujets que les clés `ecran.expressions.*` de l'écran, même anglais). `Fonctions.verifierLArite` lève le
  refus elle-même au lieu de rendre un texte.
- `EvaluationDuFormulaire.Anomalie` porte un `MotifDeRefus` au lieu d'un texte (`message()` rend le français);
  l'évaluateur rédige ses 8 messages par clé `refus.domaine.questionnaire.anomalie.<sujet>`. Le message d'une
  **validation croisée** est saisi par l'administration : `Anomalie.deValidation` le cite par
  `refus.domaine.questionnaire.anomalie.validation` = `{{message}}`, sans le traduire. Le refus d'une fiche cite ses
  anomalies en `Motifs`.
- L'essai d'un formulaire (`POST …/essai`) expose ses anomalies par une vue `VueAnomalie(cle, nature, code,
  message)` : le contrat JSON ne change pas.

### 3. Le cliquet couvre la famille entière

`RefusDuDomaineArchitectureTest` reconstitue, au texte des sources, la famille des refus à tous les degrés de
dérivation, et compte sans clé : toute construction d'une classe qui reçoit sa clé de l'appelant (refus de base et
exceptions dotées d'un constructeur `(String cle, String …)`) sans `"refus.…"` en premier argument; tout `super(…)`
d'une exception spécialisée sans clé littérale ni relais (`cle`, `motif`); tout `MotifDeRefus.de(…)` ou
`new MotifDeRefus(…)` sans clé littérale ni relais. Plafond : **0**. La confrontation mot pour mot avec
`refus_fr.properties` et l'exigence d'une traduction anglaise s'étendent aux constructions spécialisées, aux
`super(…)` et aux motifs composés. Un essai vérifie que la famille reconnaît bien les exceptions spécialisées
(plus de 40, dont `ExpressionInvalide`, `FonctionnaliteNonOfferte`, `PermissionsIncompatibles`).

## Options écartées

- **Traduire le détail par son texte français** (table phrase → phrase) : écarté pour les mêmes raisons qu'en
  ADR-0123 — une donnée citée rend la phrase introuvable.
- **Garder le constructeur `(String message)` à côté du nouveau** : le cliquet le verrait, mais le compilateur ne
  l'empêcherait plus; le retirer rend l'oubli impossible.
- **Traduire les anomalies de l'essai dans la vue** : l'écran de conception affiche celles du serveur; les traduire
  demande d'extraire la traduction de `GestionnaireErreurs` en un composant partagé — utile, hors du périmètre d'un
  refus.

## Conséquences

- Une page anglaise lit en anglais les refus des exceptions spécialisées, des expressions invalides et des fiches
  incomplètes ou incohérentes; leur français ne change pas d'un caractère.
- **320 clés** ajoutées aux deux fichiers `refus_<langue>.properties` : 291 des exceptions spécialisées, 20 des
  expressions (le cadre et 19 détails), 9 des anomalies d'une fiche.
- **Restent en français** : ce que des personnes ont saisi et que les refus citent (message d'une validation
  croisée, libellés de questions, motifs de règle), les **fragments que des méthodes d'aide reçoivent en paramètre**
  (`{{quoi}}`, `{{geste}}`, `{{de}}`, `{{usage}}` — « sa signature », « d'état »… — comme dans les lots de
  2026-12-01), les libellés français d'énumérations cités en donnée (nature d'environnement, geste d'une
  consignation), les messages de l'évaluateur affichés par l'essai d'un formulaire, et les refus d'exceptions hors
  de la famille (`CleDetruite`, `IndexPatientIndisponible`, `InterpretationIndisponible`, gestionnaires propres à un
  contrôleur).
- Les traductions n'ont pas été relues par une personne de langue anglaise.
