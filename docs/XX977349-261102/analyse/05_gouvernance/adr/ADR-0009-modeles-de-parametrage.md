# ADR-0009 — Modèles de paramétrage plutôt que données de référence en migration

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-106

## Contexte et problème

DYN-SA-07, DYN-TX-03. Écart **G-08** : les données de référence et de démonstration sont insérées par
Liquibase (`telesoin-bootstrap/src/main/resources/db/changelog/003-donnees-reference.sql` : règles
d'alerte, questionnaires; `004`, `014`, `019`, `020`, `022`, `024`, `026` : démonstration). Tout nouveau
tenant hérite du même contenu figé, et la démonstration est mêlée au schéma de production.

## Facteurs de décision

- Ouvrir un tenant prêt à l'emploi sans migration.
- Divergence libre du tenant après ouverture.
- Aucune donnée de démonstration en production.
- Rejouable (idempotent) et traçable.

## Options envisagées

1. **Modèles versionnés (`modele_parametrage`, contenu JSON) gérés par le super-admin, appliqués de façon idempotente** (retenue).
2. Garder les migrations Liquibase avec contextes (`demo`, `prod`).
3. Cloner un tenant de référence.
4. Laisser chaque tenant partir de zéro.

## Décision

Option 1 ([06 §6.8](../../02_architecture/06_modele_dynamique_parametrage.md)). Les migrations ne
contiennent plus que du schéma. Les modèles initiaux : `sad-quebec-base` (référentiels SAD usuels,
rôles de départ, paramètres), `telesurveillance-base`, `demonstration` (jamais applicable à un tenant
dont l'état a l'attribut `production = true`). Application par `(type, code)`, sans écrasement sauf
option « aligner »; rapport d'application conservé.

Option 3 écartée : copie aussi des données sensibles par erreur. Option 4 : coût d'implantation
reporté sur l'établissement.

## Conséquences

**Positives** : ouverture d'un tenant en une action; démonstration isolée.
**Négatives** : reprise des 8 changelogs de données en modèles; les tests d'intégration appliquent
un modèle au lieu de compter sur Liquibase.

## Conformité

- Test : les changelogs ne contiennent aucun `insert` (hors tables vides du catalogue).
- Test : appliquer deux fois le même modèle ne change rien (idempotence).
- Test : le modèle `demonstration` est refusé pour un tenant en production.

## Complément (2026-11-17) — formulaires, cycles de vie, inscription

Décisions prises en livrant le reste de DYN-06 :

- **Volets tenus par leur module** (`VoletDeModele<E>`, port du domaine `plateforme`). Le module
  socle `modele` ne dépend pas du module optionnel `questionnaires` : c'est ce dernier qui capture et
  applique les formulaires (`FormulairesDansLesModeles`), la plateforme les cycles de vie
  (`CyclesDeVieDansLesModeles`). Un même contrat (idempotence, respect de l'existant, refus en ligne
  de rapport) est vérifié contre chaque implémentation. Écartée : faire dépendre `modele` de
  `questionnaires`, qui aurait rendu un socle tributaire d'un module désactivable.
- **Document propre au modèle pour les formulaires** (`FormulaireDeModele`), non les types du moteur :
  un modèle capturé doit se relire après une évolution du moteur. Les cycles réutilisent
  `DefinitionDeCycleDeVie.Contenu`, du même module que le modèle.
- **Formulaires : la dernière version publiée est capturée, un brouillon est créé dans la cible.**
  La version publiée est l'instrument éprouvé; le brouillon du pilote peut être une refonte
  inachevée. Publier reste un geste du pilotage clinique de la cible (et la vérification du droit
  d'usage a lieu à la publication). La provenance suit, **jamais la confirmation du droit d'usage**,
  qui n'engage que l'établissement qui l'a obtenue. Écartée : publier dans la cible (publication
  silencieuse d'un instrument présenté à des usagers).
- **Cycles de vie : seuls les cycles que le pilote a publiés sont capturés; l'application publie**
  une nouvelle version, validée par le moteur, si la cible suit encore le cycle par défaut — sinon
  la cible garde le sien, sauf « aligner ». Le défaut n'est pas capturé : il est déjà partout.
- **Modèle choisi à l'inscription** (`InscrireSelonUnModele`, `POST
  /api/exploitation/modeles-de-parametrage/{modele}/inscriptions`) : le modèle est vérifié avant
  l'inscription; l'application **aligne**, l'établissement neuf n'ayant encore rien choisi. Pas de
  transaction englobante : une application interrompue se reprend en réappliquant (idempotente).
- **Refus du modèle `demonstration` en production : non fondable aujourd'hui.** Aucune donnée
  existante ne distingue un établissement de démonstration d'un établissement de production (l'état
  du locataire est `EN_PREPARATION`, `ACTIF`, `SUSPENDU`, `EN_CLOTURE`, `CLOTURE`), ni un modèle de
  démonstration d'un autre. Ajouter l'attribut serait une décision de données à part entière ; la
  troisième règle de conformité ci-dessus reste donc à livrer.

## Complément (2026-11-24, US-453) — la définition enrichie des formulaires voyage

- **Le document du modèle s'étend, sans casser les modèles déjà capturés** : `FormulaireDeModele` porte les
  sections, les propriétés de chaque champ (section, condition et calcul **sous leur texte source**, source de
  préremplissage), les validations croisées et la règle d'applicabilité (ADR-0032). Un modèle capturé avant se
  relit sans eux (aucune section, aucune propriété, applicabilité universelle) : le document JSON relu de la base
  y supplée par des valeurs vides.
- **Les expressions voyagent en texte et sont analysées de nouveau à l'application**, par le même langage borné
  (`Expression.analyser` : aucun `eval`, grammaire fermée, fonctions énumérées). Écartée : transporter un arbre
  déjà analysé — un modèle doit se relire après une évolution du moteur, et l'analyse est la frontière de
  validation.
- **L'application rejoue les vérifications de la conception avant d'écrire** : structure qu'une publication
  accepterait (essai sans enregistrement), sources déclarées au catalogue de la cible, codes d'applicabilité
  connus de la cible (`DimensionsDeCiblage`, comme `PUT …/applicabilite`). Un refus est une ligne motivée du
  rapport; rien de partiel n'est écrit. Sans annuaire, seule une applicabilité universelle s'applique (refus par
  défaut).
- **Idempotence et alignement** comparent aussi la définition enrichie : un formulaire identique est « déjà
  présent », un formulaire dont la définition diffère s'aligne sur demande.
- **Réimport à l'identique** : appliqué puis publié dans la cible, le formulaire se recapture égal au modèle
  (`FormulairesEnrichisDansLesModelesSurPostgresTest`, BDD `US-453`).

## Liens

ADR-0006, ADR-0007 · US-106.
