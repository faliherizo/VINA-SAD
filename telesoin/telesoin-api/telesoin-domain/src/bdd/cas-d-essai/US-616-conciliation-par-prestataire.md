# Cas d'essai — US-616 : ne concilier que le réalisé sous le mandat du prestataire qui facture

- **Exigence** : Devis 9.1 — les services facturés concordent avec les services **autorisés et réalisés**; revue
  finale du 2026-12-10, écart 9.1 (un service rendu par le CLSC faisait concorder la ligne du prestataire).
- **Objets essayés** : `RapprochementDeFacture`, `FaitsDuPrestataire.Realise` et `FaitsDuPrestataire.RenduPar`
  (domaine, facturation); `FaitsDeFacturationJdbc` (qui a rendu le service, lu de la base).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/facturation/conciliation-par-prestataire.feature`.
- **Autres preuves** : `FacturationTest` › conciliation par prestataire; `FacturationSurPostgresTest` › une visite du
  CLSC ne concorde plus; Karma `factures-des-prestataires.spec.ts` (libellé traduit de l'écart).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Mandat du prestataire en cours; l'aide à domicile de ce jour rendue par le prestataire | Rapprocher la ligne du prestataire | La ligne concorde | 9.1 : le réalisé du prestataire, sous son mandat, fait concorder |
| CE-02 | Même mandat; l'aide de ce jour rendue par le CLSC seulement | Rapprocher | Écart « réalisé hors mandat du prestataire »; pas « non réalisé » | 9.1 : le réalisé d'un autre ne compte pas pour le prestataire qui facture |
| CE-03 | Même mandat; une heure rendue par le prestataire et une heure par le CLSC | Rapprocher une ligne de deux heures | Écart « quantité excédentaire » | 9.1 : seule la quantité réalisée par le prestataire compte |
| CE-04 | Aucun mandat ce jour-là; l'aide rendue par le prestataire | Rapprocher | Écarts « non autorisé » et « réalisé hors mandat du prestataire » | 9.1 : hors de la période du mandat, le réalisé ne compte pas |
| CE-05 | Mandat en cours; aucun service rendu ce jour-là | Rapprocher | Écart « non réalisé » seulement | Comportement d'avant conservé |
