# Cas d'essai — US-617 : avis au partenaire des modifications (domaine)

- **Exigence** : Devis 8.6 — « La SOLUTION notifie les partenaires des nouvelles demandes, **modifications**,
  échéances et actions requises »; 8.3 — « séparation stricte des données accessibles à chaque partenaire ».
  Revue finale du 2026-12-10, critère 8.6 : « En tant que partenaire, je suis avisé de toute modification de mes
  demandes et mandats (échéance, priorité, pièces, décisions sur mes dépôts et déclarations) ».
- **Objets essayés** : `ModificationAAviser`, `FilDesAvis.modification`, `AvisEtrangerAuPartenaire`,
  `NatureDAvis` (ADR-0218).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/avis-des-modifications.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le fil de l'EÉSAD; une pièce partagée il y a une heure et un dépôt refusé il y a deux heures, sur son mandat | Composer les avis | Le dépôt refusé d'abord, puis la pièce partagée | 8.6 : un refus attend un geste et passe avant |
| CE-02 | Le fil de l'EÉSAD; un plan partagé modifié il y a 31 jours | Composer les avis | Aucun avis | Une modification ne s'avise que pendant la fenêtre de rappel (30 jours) |
| CE-03 | Le fil de l'EÉSAD; une contestation de service qui concerne la RPA | L'ajouter au fil | Refus « autre partenaire », fil vide | 8.3 : un partenaire n'est jamais avisé de ce qui ne le concerne pas |
