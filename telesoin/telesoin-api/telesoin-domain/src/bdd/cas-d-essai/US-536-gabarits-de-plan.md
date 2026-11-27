# Cas d'essai — US-536 : gabarits de plan administrables par type (domaine)

- **Exigence** : Devis 4.2 — produire et suivre les plans requis au SAD (PTI, plans de soins, PI, PII, PSI et plans
  propres aux professions) : problématiques, moyens, échéanciers, résultats, mises à jour, historique conservé.
  Point ambigu 4.2 : formats normés du PTI (OIIQ) et des PI/PII/PSI (cadre ministériel).
- **Décision** : ADR-0142 — l'organisme adopte un gabarit normé **sans développement** : il l'importe, le relit, puis
  l'active pour un type de plan. Rien n'est imposé ni semé.
- **Objets essayés** : `GabaritDePlan`, `SectionDuGabarit`, `ChampDuGabarit`, `EntreeDeRegistre`,
  `RegistresDeLaVersion`, `PlanDIntervention` (ouverture et révision selon un `Cadre`), `ComparaisonDeVersions`.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/plan/gabarits-de-plan.feature`.

Le gabarit d'essai « pti » a deux rubriques en registre : « Constats d'évaluation » (obligatoire, champ « Problème ou
besoin prioritaire » obligatoire, clôture « Résolu / satisfait ») et « Directives infirmières » (champ « Directive »
obligatoire, clôture « Cessée »). Il ne prévoit pas d'éléments. Le gabarit « pii » n'a qu'une section d'éléments, qui
exige les responsables et l'échéance.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Gabarit « pti » | Version 1 avec le constat 1 et la directive 1 | Plan ouvert; la version cite « pti » v1; constat n° 1, directive n° 1 | Les rubriques du gabarit portent le plan |
| CE-02 | Gabarit « pti » | Version 1 avec une directive seulement | Refus « Constats d'évaluation » est obligatoire | Rubrique obligatoire |
| CE-03 | Gabarit « pti » | Constat sans « Problème ou besoin prioritaire » | Refus nommant le champ et la rubrique | Champ obligatoire |
| CE-04 | Gabarit « pti » | Inscription dans une rubrique « notes » | Refus « n'existe pas dans ce gabarit » | Structure fermée |
| CE-05 | Gabarit « pti » | Version 1 portant un objectif (élément) | Refus « ne prévoit pas d'objectifs » | Sections du gabarit seulement |
| CE-06 | Plan « pti » v1 avec le constat 1 | Révision : le constat 1 est résolu, daté et paraphé, le constat 2 s'ajoute | Version 2; comparaison : constat 1 « Close », constat 2 « Inscrite » | Historique, clôture datée et paraphée |
| CE-07 | Plan « pti » v1 avec le constat 1 | Révision où le constat 1 disparaît | Refus « ne se retire ni ne se réécrit » | Rien ne s'efface |
| CE-08 | Plan « pti » v1 avec le constat 1 | Révision où le texte du constat 1 change | Même refus | Une inscription ne se réécrit pas |
| CE-09 | Plan « pti » v2, constat 1 résolu | Révision qui rouvre le constat 1 | Même refus | Une clôture est définitive |
| CE-10 | Gabarit « pii » | Élément sans responsable | Refus « Le gabarit exige « Responsables » » | Obligation d'un champ d'élément |
| CE-11 | Gabarit « pti » v1 | L'établissement importe une nouvelle définition du même code | Version 2 du gabarit; la version 1 reste lisible | Gabarits versionnés en ajout seul |
| CE-12 | — | Gabarit avec deux sections d'éléments, ou un champ d'élément inconnu | Refus à l'import | Le gabarit est vérifié avant d'exister |
| CE-13 | Plan sans gabarit | Révision comme avant | Version 2, aucune rubrique | Les plans existants ne changent pas |
