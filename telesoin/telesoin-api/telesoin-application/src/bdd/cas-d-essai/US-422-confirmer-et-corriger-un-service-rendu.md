# Cas d'essai — US-422 : confirmer et corriger un service rendu selon ses droits (application)

- **Exigences** : Devis 7.5 — « toute correction d'un service rendu est journalisée et soumise au flux
  d'approbation »; 7.6 — « plusieurs mécanismes de confirmation du service selon les profils d'accès
  autorisés, sans imposer un mécanisme unique »; 2.3 — délai jusqu'à la première intervention.
- **Objets essayés** : `ConfirmerLesServicesRendus`, `CorrigerLesServicesRendus` (ADR-0043), avec des
  doublures en mémoire des ports (occurrences prévues, autorisations, première intervention).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/servicerendu/confirmer-et-corriger.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite d'hier, de la demande D, assignée à inf.a | inf.a la confirme « réalisée » par son mécanisme | Service rendu en vigueur; première intervention signalée à la demande D | 7.6 et 2.3 |
| CE-02 | Même visite | inf.b, non assignée, la confirme par le mécanisme de l'intervenant | Refus d'accès | 7.6 : on ne confirme pas la visite d'un autre |
| CE-03 | Même visite | inf.a la confirme par la saisie administrative | Refus d'accès | 7.6 : le mécanisme dépend du profil |
| CE-04 | Établissement qui n'offre que la saisie administrative | inf.a la confirme par son mécanisme | Refus : « n'est pas offert » | 7.6 : l'établissement choisit ses mécanismes |
| CE-05 | Service confirmé; correction proposée par inf.a | Le pilotage l'approuve | La correction est en vigueur | 7.5 : flux d'approbation |
