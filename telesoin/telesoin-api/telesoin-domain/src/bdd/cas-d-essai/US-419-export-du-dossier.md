# Cas d'essai — US-419 (lot B4) : dossier exporté (domaine)

- **Exigence** : Devis 3.8 — « La SOLUTION permet l'export complet du dossier selon les droits, les formats et
  les règles d'archivage de l'ÉTABLISSEMENT. »
- **Objet essayé** : `DossierExporte` et son `Assemblage`, `RubriqueExclue`, `RaisonDExclusion` (paquet
  `domain.chronologie`, ADR-0054), sans entrée-sortie.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/chronologie/export-du-dossier.feature`.

Instants fixes, à midi UTC du jour cité.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une note du 5 et une du 3 novembre; un problème de santé du 4 | Assembler le dossier | Rubriques dans l'ordre du dossier (note, puis problème); dans chacune, du plus ancien au plus récent | Ordre d'archive |
| CE-02 | Une rubrique lue, sans élément | Assembler le dossier | La rubrique est incluse, vide | Une rubrique lue vide n'est pas une rubrique exclue |
| CE-03 | Les notes lues, puis leur historique refusé faute de droit | Assembler le dossier | Les notes exclues, raison « droit manquant »; aucune note dans l'archive | Tout ou rien par rubrique |
| CE-04 | Les demandes d'un module inactif, puis refusées faute de droit | Assembler le dossier | Les demandes exclues, raison « module inactif » | La première raison l'emporte |
| CE-05 | Aucune pièce jointe tenue par l'application | Assembler le dossier | Les pièces jointes figurent toujours parmi les exclusions, raison « non tenue » | Absence dite, non tue (lot B3) |
