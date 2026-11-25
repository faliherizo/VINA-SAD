# Cas d'essai — US-453 : la définition enrichie d'un formulaire voyage dans les modèles de paramétrage (application)

- **Exigences** : Devis 1.2 (règles et formulaires configurés sans développement) et DYN-06 (modèles de
  paramétrage : le paramétrage d'un pilote se propage, idempotent, et se réimporte à l'identique).
- **Objet essayé** : `FormulairesDansLesModeles` (capture et application, `Verifications` : catalogue des sources,
  dimensions de ciblage), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/plateforme/formulaires-enrichis-dans-les-modeles.feature`.

Établissement pilote « SQ-GIM » : évaluation « EVAL » publiée pour l'intervenant — section « IDENTITE »,
date de naissance préremplie de la fiche, âge calculé (`annees(NAISSANCE, aujourdhui())`), tuteur affiché si
`AGE < 18`, validation `NAISSANCE <= aujourdhui()`, applicable à la profession « INFIRMIERE ». Établissement cible
« SQ-BSL » vierge.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CM-01 | Évaluation publiée au pilote | Capture | Le modèle porte la section, les propriétés des trois champs, la validation et l'applicabilité | La définition enrichie voyage |
| CM-02 | Modèle capturé | Application à la cible, publication, nouvelle capture | Ajouté; recapturé égal au modèle | Réimport à l'identique |
| CM-03 | Modèle appliqué | Seconde application, en alignant | Déjà présent | Idempotence |
| CM-04 | Modèle dont une validation porte `System.exit(0)` | Application | Refusé au rapport; aucun brouillon dans la cible | Langage d'expressions borné |
| CM-05 | Modèle dont l'applicabilité nomme le territoire « T-INCONNU » | Application | Refusé : « T-INCONNU » | Codes vérifiés dans la cible |
