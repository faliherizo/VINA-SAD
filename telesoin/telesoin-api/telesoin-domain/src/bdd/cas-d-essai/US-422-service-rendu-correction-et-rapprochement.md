# Cas d'essai — US-422 : service rendu, correction approuvée et rapprochement (domaine)

- **Exigences** : Devis 7.1 — « confirmer le début, la fin, la durée, le lieu, le service et les tâches
  réalisées »; 7.2 — « distingue les services réalisés, partiellement réalisés, non réalisés, refusés,
  annulés, reportés et remplacés »; 7.3 — « une justification est requise lorsque le service n'est pas
  entièrement réalisé, selon des règles configurables »; 7.4 — « compare le service autorisé, planifié,
  rendu […] et signale les écarts »; 7.5 — « toute correction […] est soumise au flux d'approbation ».
- **Objets essayés** : `ConstatDuService`, `RegleDeJustification`, `ServiceRendu` (proposer, décider,
  en vigueur), `Rapprochement.ecarts` (ADR-0043).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/servicerendu/service-rendu.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Statut « réalisé », de 9 h à 9 h 50, 50 minutes, à domicile | Constater | Constat accepté, sans justification | 7.1 : un service rendu dit quand, combien de temps et où |
| CE-02 | Statut « réalisé », sans période | Constater | Refus : « même en partie » | 7.1 : la réalisation est obligatoire si le service a eu lieu |
| CE-03 | Statut « non réalisé », avec une période | Constater | Refus : « n'a pas eu lieu » | 7.2 : un service qui n'a pas eu lieu ne porte ni période ni durée |
| CE-04 | Statut « refusé », sans motif, règle par défaut | Vérifier la justification | Refus : « choisissez le motif » | 7.3 : ce qui n'est pas entièrement réalisé se justifie |
| CE-05 | Statut « reporté », sans motif, règle qui n'exige rien pour « reporté » | Vérifier la justification | Acceptée | 7.3 : la règle est configurable |
| CE-06 | Service confirmé par l'intervenante; correction proposée par elle | Elle décide de sa propre correction | Refus : « propre correction » | 7.5 : une autre personne approuve |
| CE-07 | Correction proposée par l'intervenante | Le pilotage l'approuve | La correction vaut; la confirmation est remplacée | 7.5 : approuvée, la correction fait foi |
| CE-08 | Correction proposée | Le pilotage la refuse sans motif | Refus : « pourquoi » | 7.5 : un refus se motive |
| CE-09 | Occurrence passée, autorisée, non confirmée | Rapprocher | Écart NON_CONFIRME | 7.4 : ce qui n'est pas confirmé fait écart |
| CE-10 | Service rendu de 40 minutes sur 60 planifiées, tolérance 15 minutes | Rapprocher | Écart DUREE_DIFFERENTE_DU_PLANIFIE | 7.4 : la tolérance est celle de l'établissement |
| CE-11 | Intervention auprès d'un usager, aucune autorisation accordée | Rapprocher | Écart SANS_AUTORISATION | 7.4 : le service autorisé est comparé |
