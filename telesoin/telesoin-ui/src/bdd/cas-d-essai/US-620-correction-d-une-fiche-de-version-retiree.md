# Cas d'essai — US-620 : correction à l'écran d'une fiche d'une version retirée (interface)

- **Exigence** : Devis 4.6 — « notes tardives, addendas et corrections sans masquer ni remplacer le contenu
  original ». Revue finale du 2026-12-10 : la fiche d'une version retirée ne se corrigeait que par l'API.
- **Décision** : aucune nouvelle; ADR-0039 (correction par fiche nouvelle liée) et `RemplirUnFormulaire.corriger`
  (une version retirée se corrige encore). L'écran lit la version d'alors par
  `GET /api/formulaires/usagers/{usager}/fiches/{fiche}/version` (mêmes droits et même règle de consignation que la
  correction).
- **Objet essayé** : `FormulairesCliniques` (`fonctionnalites/dossier-usager/formulaires-cliniques.ts`).
- **Logique serveur** : `points-d-entree-de-la-consignation.feature` CE-45, CE-46 (telesoin-bootstrap);
  `RemplirUnFormulaireTest` (telesoin-application).
- **Preuves** : Karma `formulaires-cliniques.spec.ts`.

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Fiche remplie sur une version encore offerte | « Corriger cette fiche » ouvre la correction sans lecture au serveur (inchangé) |
| CE-02 | Fiche remplie sur une version qui n'est plus offerte | Le bouton est offert; l'ouvrir lit la version au serveur, puis ouvre la correction sur ses questions |
| CE-03 | Correction ouverte sur une version retirée | La mention dit la version et qu'elle n'est plus offerte; les libellés de la fiche sont ceux de cette version |
| CE-04 | Enregistrement | `POST …/correction` avec les réponses et le motif : la correction garde la version d'origine, l'originale demeure lisible |
| CE-05 | Autre fiche de la même version | La version déjà lue sert, sans nouvelle lecture |
| CE-06 | Lecture refusée (champ d'exercice, fiche introuvable) | La correction reste fermée; l'intercepteur dit le refus |
| CE-07 | Fiche déjà corrigée | Aucun bouton de correction |
