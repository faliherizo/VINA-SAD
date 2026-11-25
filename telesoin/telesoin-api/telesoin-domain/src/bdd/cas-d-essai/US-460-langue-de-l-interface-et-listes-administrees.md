# Cas d'essai — US-460 : l'interface servie en anglais, et les dernières listes codées administrées

- **Exigence** : Devis 1.2 — les libellés et les listes de valeurs se configurent par des administrateurs
  autorisés de l'établissement, sans développement du fournisseur; FONC-T03 — aucune liste métier en dur.
- **Objets essayés** : `CatalogueDesLibelles`, `SurchargesDeLibelles` (libellés, repli sur le français);
  `RolesDEtablissement` (renommage d'un rôle de départ); `Alerte` (escalade selon le délai de l'établissement) —
  ADR-0108.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/libelle/langue-de-l-interface.feature`.
- **Autres preuves** : `CatalogueDesLibellesTest`, `CatalogueDesLibellesParRessourcesTest`,
  `LibellesDesEcransTest`, `ListesMetierArchitectureTest`, `RolesDEtablissementTest`, `AlerteTest`,
  `DelaisDePriseEnChargeTest`, `ConsulterFileAlertesDelaisTest`, Karma `libelles.spec.ts`, `langues.spec.ts`,
  `badge-niveau.spec.ts`, `roles.spec.ts`, e2e `langue-de-l-interface.spec.ts`; vérificateur
  `outils/verifier-libelles.mjs` (plafond des textes en dur par écran).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le titre de l'accueil est livré en français et en anglais | La personne lit l'interface en anglais | « Hello » | Les libellés anglais sont servis |
| CE-02 | Une clé est livrée en français et pas encore en anglais | La personne lit l'interface en anglais | La valeur française | Repli sur le français |
| CE-03 | Une clé est livrée en français seulement | L'administration la surcharge en anglais | La surcharge anglaise s'affiche en anglais, le français reste livré | Surcharge par langue, même sans traduction livrée |
| CE-04 | Le fichier anglais déclare une clé que le français ignore | Le catalogue se constitue | Refus au démarrage | Une langue ne déclare que des clés du français |
| CE-05 | Le rôle de départ « Intervenant » | L'administration le renomme « Soins à domicile » sans toucher ses permissions | Le rôle s'appelle « Soins à domicile »; permissions et rôle codé inchangés | Libellé d'un rôle de départ administré |
| CE-06 | Le rôle de départ « Intervenant » | L'administration le renomme en lui retirant une permission | Refus : ses permissions restent celles du modèle | Les décisions d'autorisation codées ne s'affaiblissent pas |
| CE-07 | Une alerte urgente générée il y a 3 heures (délai livré : 4 heures) | L'établissement fixe le délai des alertes urgentes à 2 heures | L'escalade est requise | Délai de prise en charge administré |
| CE-08 | Une alerte urgente générée il y a 3 heures | Aucun délai fixé par l'établissement | Aucune escalade | Le délai livré du niveau vaut par défaut |
| CE-09 | Un texte à paramètre (« {{jour}} — {{nombre}} intervention(s) ») | Sa traduction anglaise livrée perd un paramètre | Refus au démarrage : la traduction n'a pas les paramètres du français | Aucune donnée ne disparaît d'un écran traduit |
| CE-10 | Écran passé aux clés (agenda, routes, tâches, dossier) | La personne choisit l'anglais | Titres, boutons, messages et listes rédigées à l'écran se lisent en anglais; `<main lang>` et l'élément de l'écran annoncent `en` | Essai de bout en bout et Karma |
| CE-11 | Écran dont l'essentiel est un document servi en français (mode d'emploi) | La personne choisit l'anglais | L'écran s'affiche et s'annonce tout entier en français | Aucune traduction à moitié |
| CE-12 | Page en anglais | Le réseau, une garde ou le serveur refuse un geste | Titre d'onglet, message réseau et garde en anglais; le refus rédigé par le serveur annonce `lang="fr"` | WCAG 3.1.2 (bout en bout) |
