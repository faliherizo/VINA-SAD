# ADR-0140 — Le langage d'expressions évalué sur l'appareil, tenu identique au serveur par des vecteurs de conformité communs

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigences** : Devis **6.8** (documenter hors ligne l'information requise à l'intervention, US-532), 4.3
  (formulaires à calculs, conditions et validations croisées, US-533)
- **S'appuie sur** : ADR-0032 (moteur de formulaires enrichi et cas partagés serveur/navigateur), ADR-0050 (tournée
  hors ligne), ADR-0118 (formulaires de la tournée), ADR-0129 (dates et choix multiples hors ligne; **complétée** ici),
  ADR-0084 (réconciliation des conflits)
- **Migration** : aucune (Liquibase 190 réservé, non utilisé — rien n'est persisté de neuf)

## Contexte et problème

ADR-0129 avait laissé « en ligne seulement » tout formulaire à calculs, sections répétées, validations croisées ou règle
d'applicabilité, au motif que le remplir hors ligne exigerait un second moteur d'expressions sur l'appareil, et que
**deux moteurs divergent** : l'appareil accepterait ce que le serveur refuse, des heures plus tard, en conflit.

L'objection porte sur la divergence, pas sur l'existence d'un second moteur : le navigateur en a déjà un depuis ADR-0032
(`expressions.ts`, `evaluation-formulaire.ts`), tenu identique au serveur par un fichier de cas partagés. Ce qu'il
fallait, c'est une **suite de conformité** qui couvre toute la grammaire et ses cas limites, rangée hors de tout module
et rejouée **telle quelle** par chaque implémentation — de sorte qu'une divergence fasse échouer une construction, et
non une synchronisation.

## Inventaire du langage (évaluateur du serveur, `domain/questionnaire/expression`)

- **Grammaire** (`Analyseur`) : `ou`, `et`, `non`, une comparaison au plus (`= != < <= > >=`), `+ -`, `* /`, moins
  unaire, littéraux (nombre, texte entre apostrophes, `vrai`, `faux`), référence à un code de question, appel d'une
  fonction de la liste fermée, parenthèses. Bornes : 500 caractères, 200 éléments, 15 chiffres, texte de 200, nom de 64,
  20 niveaux d'imbrication, 50 arguments. ASCII seul hors des textes. Erreur = `ExpressionInvalide` avec la position
  du caractère fautif dans le texte **rogné**.
- **Types** (`Valeur`) : nombre (double IEEE 754, borné à 10^15 — au-delà, inconnu), texte, booléen, jour (jours depuis
  le 1970-01-01, calendrier grégorien proleptique de `java.time`), liste (groupe répétable, choix multiple), nul.
- **Valeurs absentes** : le nul est « inconnu » et se propage; logique à trois valeurs **sans court-circuit**; la
  division par zéro, l'infini et le non-nombre deviennent nul; aucune exception en cours d'évaluation.
- **Fonctions** (`Fonctions`) : `vide`, `contient`, `somme`, `min`, `max`, `nombre` (agrégats qui aplatissent les listes
  et ignorent le nul, mais rendent nul devant un texte), `arrondi` (0 à 6 décimales, `Math.round` du produit, demi vers
  +∞), `abs`, `si`, `jours`, `annees` (années révolues, signe pour un ordre inverse), `aujourdhui` (fournie par
  l'environnement, jamais lue à l'horloge), `date` (« AAAA-MM-JJ » qui existe), `numerique`.
- **Écriture** (`Formatage`) : arrondi au millionième sous le milliard, écriture la plus courte sans notation
  scientifique; booléen « OUI »/« NON » en fiche, nul en chaîne vide.
- **Formulaire** (`EvaluateurDeFormulaire`) : un passage dans l'ordre; une question masquée ne retient rien; dans un
  groupe répétable, une expression lit sa ligne, hors du groupe la liste des lignes; validations croisées sur
  l'ensemble, seul un « faux » signale; réponses lues comme `Question.valeurDe` et jugées comme `Question.accepte`
  (`trim()` et `isBlank()` de Java).

## Options considérées

1. **Un fichier de vecteurs de conformité versionné hors des modules (`telesoin/langage-d-expressions/`), rejoué par le
   serveur (qui en devient la spécification exécutable), le navigateur et un évaluateur TypeScript écrit pour
   l'appareil; la version du langage portée par le paquet de tournée** (retenue).
2. Partager le code TypeScript du navigateur avec l'application mobile (paquet commun) : écartée — deux constructions
   (Angular et Expo/Metro) aux règles de modules et de dépendances différentes; le code du navigateur dépend des
   libellés de l'écran (ADR-0122). Le partage du **comportement** par les vecteurs suffit, et vaut aussi pour Java.
3. Évaluer les expressions sur l'appareil par un moteur JavaScript générique (`eval`, `Function`, ou une bibliothèque
   d'expressions) : écartée — surface d'injection, sémantique différente (court-circuit, coercitions, arrondis), et
   l'interdiction d'`eval` d'ADR-0032.
4. Envoyer à l'appareil les seuls résultats précalculés : impossible — les calculs dépendent des réponses saisies
   pendant la visite.
5. Garder ces formulaires en ligne (ADR-0129) : écartée — c'est le reste à faire nommé du critère 6.8.

## Décision

- **Vecteurs** : `telesoin/langage-d-expressions/vecteurs-de-conformite.json`, `versionDuLangage: 1` — 392 expressions
  (dont 76 erreurs d'analyse, arrondis, divisions par zéro, bornes, valeurs absentes, dates et années bissextiles,
  booléens, chaînes, blancs Unicode, listes et agrégats) et 16 formulaires (sections répétées, agrégats, lecture hors
  groupe, conditions déclaratives et simples, validations croisées, âge à la date du jour, clés mal formées).
  `ExpressionsCasPartagesTest` vérifie en plus que chaque fonction et chaque opérateur y figurent, et que la version
  est `Expression.VERSION_DU_LANGAGE`.
- **Appareil** : `telesoin-mobile/src/intervenant/langage/` (`valeurs`, `analyseur`, `expression`, `evaluation`),
  traduction pas à pas du serveur, sans `eval` ni dépendance; `trim`, `isBlank` et `equalsIgnoreCase` de Java
  reproduits. Essai `langage-d-expressions.test.ts` : les mêmes vecteurs, lus dans le même fichier.
- **Ce qui se remplit hors ligne** : `VersionQuestionnaire.seRemplitHorsLigne()` admet calculs, sections répétées,
  conditions déclaratives, validations croisées et règle d'applicabilité; seul le **préremplissage par une donnée du
  dossier** garde le formulaire en ligne (la donnée n'est pas emportée). L'applicabilité est décidée par le serveur en
  composant la tournée (`SaisirUnFormulaire.applicables`) et revérifiée au rejeu : l'appareil n'a rien à en évaluer.
  `TypeQuestion.seSaisitHorsLigne` disparaît (tous les types se remplissent).
- **Version du langage** : `VersionQuestionnaire.versionDuLangageExigee()` (0 sans expression ni section) part dans
  `FormulaireDeTournee.langage`; l'appareil annonce la sienne (`GET /api/terrain/tournee?langage=1`); un appareil qui
  n'annonce rien (toute version antérieure) ou une version plus ancienne reçoit le formulaire **nommé, non
  remplissable** (`FormulaireDeTournee.pourUnAppareil`), et l'écran dit « mettez l'application à jour » quand la version
  exigée dépasse la sienne.
- **Date du jour** : le paquet porte le fuseau de l'établissement (`VuePaquet.fuseau`); l'appareil y lit `aujourdhui()`;
  au rejeu, `RemplirUnFormulaire` évalue au **jour de la saisie au calendrier de l'établissement** (jusqu'ici, le jour
  UTC de l'instant de saisie).
- **Revalidation et divergence** : le serveur recalcule et revalide tout au rejeu, comme avant; de plus,
  `ConcordanceDesCalculs` compare chaque valeur calculée envoyée par l'appareil à celle du serveur : un écart refuse la
  saisie, que la synchronisation garde **en conflit** avec ses réponses (ADR-0084) — l'intervenante a pu agir sur la
  valeur affichée, elle ne doit pas être remplacée en silence.
- **Écran** (`FormulairesDeVisite`) : calcul affiché en direct (région vivante), lignes d'un groupe ajoutées et retirées
  dans la limite de la section, questions posées selon leurs conditions, message d'une validation fausse ou d'une
  réponse illisible sous la question; la fiche mise en file porte les réponses retenues **et** les calculs.

## Comportements du serveur fixés (signalés par les vecteurs)

1. **Ordre des anomalies** : les clés de réponse étaient lues dans l'ordre d'une table sans ordre (`Map.copyOf`) — la
   phrase d'un refus variait d'une exécution à l'autre. Elles sont lues dans l'ordre lexicographique
   (`EvaluateurDeterministeTest`).
2. **Rang à zéro de tête** : « ITEM[007] » comptait pour sept lignes, mais sa réponse, cherchée sous « ITEM[7] », n'était
   jamais lue — elle disparaissait sans anomalie. Elle est désormais refusée (anomalie `INCONNUE`, clé de libellé
   `ecran.evaluation-formulaire.rang-sans-zero`). **Changement de comportement** : une saisie qui l'employait était
   acceptée amputée, elle est refusée.
3. **Jour de `aujourdhui()` au rejeu et à la saisie en ligne** : jour UTC → jour de l'établissement (comme la correction
   d'une fiche le faisait déjà). **Changement de comportement** pour une saisie entre minuit UTC et minuit local.
4. **Navigateur** : `trim()` de JavaScript ôtait l'espace insécable et gardait les caractères de contrôle, à l'inverse de
   Java — « 12 » suivi d'une espace insécable était un nombre à l'écran et une réponse illisible au serveur. Aligné.

## Conséquences

- 6.8 : il ne reste « en ligne seulement » que les formulaires préremplis d'une donnée du dossier (levé depuis par
  ADR-0143 : valeurs emportées au paquet, datées, comparées au rejeu). Restent externes
  (⛔) la démonstration sur appareil physique et la durée maximale de conservation (question 6.8).
- Toute évolution du langage (fonction, borne, arrondi) incrémente `VERSION_DU_LANGAGE` des deux côtés **et** les
  vecteurs; un vecteur ajouté fait échouer l'implémentation qui ne le suit pas. Les appareils non mis à jour cessent de
  remplir hors ligne les formulaires qui en usent, et le disent, au lieu de calculer autre chose.
- Coût : trois implémentations à tenir (Java, navigateur, appareil); les vecteurs rendent cet entretien vérifiable.
- Un écart résiduel (non couvert par un vecteur) ne perd rien : il devient un conflit visible, avec les deux valeurs.
