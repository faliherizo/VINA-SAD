# Cas d'essai — US-488 : dictionnaire de données, gouvernance de l'IA et messages des formulaires dans la langue choisie

- **Exigence** : Devis 1.2 (ADR-0122; WCAG 3.1.2).
- **Objets essayés** : `TraductionParRessources` (`i18n/libelles_<langue>.properties`, sans repli implicite).
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/plateforme/fiches-de-l-ia-dans-la-langue-choisie.feature`.
- **Autres preuves** : `TraductionParRessourcesTest` (chaque rubrique des systèmes d'IA rédigée en anglais),
  `GouvernanceIaApplicationTest` (fiche entière dans la langue, sinon entière en français), Karma
  `gouvernance-ia.spec.ts`, `dictionnaire-de-donnees.spec.ts`, `expressions.spec.ts` (messages du langage et des
  anomalies par clé), e2e `langue-de-l-interface.spec.ts` (CE-17).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Libellés livrés | Lire le nom du système « guide » en anglais | « Application guide » | Fiche rédigée en anglais |
| CE-02 | Libellés livrés | Lire le libellé d'un module en anglais | Rien : il n'est rédigé qu'en français | Aucun repli implicite, l'appelant annonce le français |
| CE-03 | Libellés livrés | Lire le nom du système « guide » en français | « Guide de l'application » | Le français reste la référence |
