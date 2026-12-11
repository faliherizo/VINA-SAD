# Cas d'essai — US-617 : avis au partenaire des modifications (application)

- **Exigence** : Devis 8.6 — « La SOLUTION notifie les partenaires des nouvelles demandes, **modifications**,
  échéances et actions requises »; 8.3 — « séparation stricte des données accessibles à chaque partenaire ».
  Revue finale du 2026-12-10, critère 8.6.
- **Objets essayés** : `PortailDuPartenaire` et `InviterLesPartenaires` avec les sources inscrites
  (`AvisDesDemandesConfiees`, `AvisDesPiecesPartagees`, `AvisDesPiecesDeposees`, `AvisDesServicesDeclares`,
  `AvisDesPlansPartages`), sur doubles en mémoire (ADR-0218).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/partenaire/avis-des-modifications.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'EÉSAD a accepté la demande de Louise; Julie y est rattachée | L'équipe Nord rend la demande urgente, partage une pièce et conteste un service déclaré par l'EÉSAD | Le portail de Julie avise la contestation d'abord, puis la pièce partagée et la priorité modifiée, sur le mandat | 8.6 : modifications et actions requises |
| CE-02 | L'EÉSAD et la Résidence du Phare ont chacune un mandat | L'équipe Nord partage une pièce et refuse un dépôt sur le mandat de la Résidence | Le portail de Julie (EÉSAD) n'en avise rien | 8.3 : séparation stricte entre partenaires |
| CE-03 | L'EÉSAD a un accès en vigueur au PSI de Louise | Une nouvelle version du PSI entre en vigueur deux jours plus tard | Le portail de Julie avise le plan partagé modifié, sur l'accès au plan | 8.6 : plan partagé modifié |
