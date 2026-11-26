# Cas d'essai — US-466 : interroger l'index patient à l'inscription (application)

- **Exigences** : Devis 19.9 — « rechercher, créer ou rapprocher l'identité de l'usager » auprès de l'index patient
  maître; interrogation QBP^Q22, réponse RSP^K22.
- **Objets essayés** : `InterrogerLIndexPatient`, `InterrogationQbp` (ADR-0111), index simulé.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/interfacage/interrogation-index-patient.feature`.
- **Règle** : la personne choisit parmi les réponses; aucune fusion, aucune mise à jour d'office.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'index connaît deux personnes du nom demandé | Chercher par nom et prénom | Deux réponses à choisir; rien n'est inscrit | Choix humain |
| CE-02 | Réponse « nouvelle » de CE-01 | Retenir la première | Fiche créée avec l'identité de l'index et son identifiant | Créer |
| CE-03 | La personne est au registre avec un autre téléphone | Retenir la réponse | Refus « diffère »; la fiche est inchangée | Aucun écrasement |
| CE-04 | La personne est au registre, identique | Retenir la réponse | L'identifiant de l'index est porté à la fiche; aucune seconde fiche | Rapprocher |
| CE-05 | L'index ne connaît personne (QAK « NF ») | Chercher | Aucune réponse, dit tel quel | Réponse vide |
| CE-06 | L'index refuse (AE) | Chercher | Refus avec l'explication; interrogation consignée en erreur | Réponse en erreur |
| CE-07 | L'index ne répond pas dans le délai | Chercher | Refus « ne répond pas »; interrogation consignée en erreur | Délai |
| CE-08 | Un compte sans droit d'inscrire | Chercher | Refus d'accès; rien n'est émis | Refus par défaut |
