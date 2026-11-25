# Cas d'essai — US-438 : les libellés de l'interface surchargés par l'établissement

- **Exigence** : Devis 1.2 — les libellés (écrans, menus) se configurent par des administrateurs autorisés de
  l'établissement, sans développement du fournisseur.
- **Objets essayés** : `CatalogueDesLibelles`, `SurchargesDeLibelles`, `SurchargeDeLibelle` (domaine);
  `GererLesLibellesDeLInterface` (application) — ADR-0087.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/libelle/libelles-de-l-interface.feature`.
- **Autres preuves** : `CatalogueDesLibellesTest`, `SurchargesDeLibellesTest`, `GererLesLibellesDeLInterfaceTest`,
  `CatalogueDesLibellesParRessourcesTest`, `LibellesDeLInterfaceControllerTest`, `LibellesSurPostgresTest`,
  `LibellesDuPlanDeNavigationTest`, `DestructionSurPostgresTest`, Karma `libelles-de-l-interface.spec.ts` et
  `libelles.spec.ts`, e2e `libelles-de-l-interface.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le menu « Administration » est livré tel quel | L'administration le renomme « Gestion » en français | Le menu affiche « Gestion » en français, « Administration » reste en anglais | 1.2 : surcharge par clé et par langue |
| CE-02 | Le menu est renommé « Gestion » | L'administration revient au libellé livré | Le menu affiche « Administration »; l'historique garde les deux gestes | Ajout seul : revenir est une surcharge sans valeur |
| CE-03 | Le menu est livré tel quel | L'administration revient au libellé livré | Refus : rien à rétablir | Un retour sans surcharge n'a pas de sens |
| CE-04 | Le bandeau livré porte le paramètre `{{environnement}}` | L'administration propose un texte sans ce paramètre | Refus : paramètres à conserver | Les paramètres d'interpolation sont conservés |
| CE-05 | Le menu est livré tel quel | L'administration propose `<b>Gestion</b>` | Refus : texte seul | Aucun HTML |
| CE-06 | Aucun libellé ne porte la clé `navigation.inconnue` | L'administration la surcharge | Refus : clé inconnue | Clé existante seulement |
| CE-07 | Le menu est livré tel quel | L'administration propose un texte de 1001 caractères | Refus : 1000 au plus | Longueur bornée |
