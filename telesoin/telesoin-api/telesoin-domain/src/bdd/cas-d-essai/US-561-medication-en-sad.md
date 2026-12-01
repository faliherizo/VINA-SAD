# Cas d'essai — US-561 : médication en SAD — administration consignée, adhésion, effets observés et suite (domaine)

- **Exigence** : Devis 4.1 (« chaque catégorie d'intervenants autorisés documente les observations, évaluations,
  interventions, notes et suivis relevant de son rôle et de son **champ d'exercice** ») et 3.2 (allergies à la fiche),
  précisés par l'addenda 1 — Q40 : le **circuit pharmaceutique complet est exclu** (validation, préparation,
  distribution); sont **inclus** la documentation des soins et des **actes délégués liés à l'administration** des
  médicaments, et le **suivi infirmier de la médication** (adhésion à la prise, effets secondaires, réactions ou
  allergies observées, interventions et suivis qui en découlent). Q31 : la médication est saisie dans la solution.
- **Objet essayé** : `AdministrationDeMedicament`, `HistoriqueDesAdministrations`, `ObservationDeLaMedication`,
  `HistoriqueDesObservations`, `AddendumDeCorrection`, `AllergieOuIntolerance.designeLaMemeSubstance` (ADR-0176).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/sante/medication-en-sad.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Metoprolol prévu à 8 h, 1 comprimé, voie orale | Consigner la prise donnée à 8 h qui la documente | La prise prévue est « réalisée », la prise donnée « consignée » | Une prise prévue se réalise par l'administration qui la documente |
| CE-02 | — | Consigner une prise non donnée sans motif | **Refus** : « Une prise non donnée dit pourquoi; elle n'a pas d'heure d'administration. » | Le motif de non-administration est exigé |
| CE-03 | — | Consigner une prise donnée sans dose | **Refus** : « Une prise donnée dit à quelle heure et quelle dose ont été administrées. » | Dose et heure exigées d'un acte |
| CE-04 | Une prise donnée consignée par erreur | Un addendum « non donnée — refus » la corrige, puis un second addendum vise la même prise | La prise donnée est « corrigée », l'addendum « consigné »; le second : **refus** « Cette administration est déjà corrigée : corrigez l'addendum le plus récent. » | Correction par addendum, une seule fois, sans effacer |
| CE-05 | Metoprolol prévu à 8 h, déjà documenté | Documenter de nouveau la même prise | **Refus** : « Cette prise n'est plus à faire : elle est déjà documentée, ou corrigée. » | Une prise ne se documente qu'une fois |
| CE-06 | Adhésion observée « Refus de la personne » (écart) | Consigner le suivi sans intervention, puis avec « Appel au médecin traitant » | **Refus** : « Un écart d'adhésion, un effet ou une réaction observés appellent une intervention : dites ce qui a été fait. »; accepté avec l'intervention | L'écart appelle une intervention, décidé par l'attribut de la liste |
| CE-07 | Adhésion « Prise conforme », effet secondaire « Somnolence » | Consigner le suivi sans intervention | **Refus** (même message) | Un effet observé appelle une intervention |
| CE-08 | Allergie « Pénicilline » confirmée au volet | Réaction observée à « penicilline » | La même substance est reconnue : l'allergie connue est reprise, non doublée | Versée à la fiche sans écraser l'existant |
| CE-09 | — | Lire les champs d'une administration | Aucun ne porte de validation, de préparation ni de distribution pharmaceutiques | Q40 : le circuit pharmaceutique est hors périmètre |
