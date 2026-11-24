# Cas d'essai — US-430 : relier un appel à l'occurrence planifiée qu'il réalise

- **Exigence** : Devis 5.8 — planifier **et suivre** les visites, appels, téléconsultations… dans un même agenda.
- **Objets essayés** : `AppelTenu.conversation`, `LienDAppel.exigerCompatible` (domaine); `RelierLesAppels`
  (application), lisant les appels par le port `AppelsTenus` — ADR-0074.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/servicerendu/appels-relies.feature`.
- **Autres preuves** : `AppelsDesOccurrencesTest`, `ServicesRendusApplicationTest` › appels,
  `AppelsDesOccurrencesSurPostgresTest`, Karma `appels-de-l-occurrence.spec.ts`, e2e `services-rendus.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Appel avec Louise le jour de l'occurrence, conversation de 09:03 à 09:28 | Relier | Relié; la conversation dure 25 minutes | 5.8 : l'appel planifié se suit jusqu'au réalisé |
| CE-02 | Appel avec Louise la veille | Relier | Refus : pas le jour de l'occurrence | 5.8 : on ne relie que l'appel du jour |
| CE-03 | Appel avec un autre usager | Relier | Refus : pas l'usager de l'occurrence | Vie privée : rien n'est rattaché au mauvais dossier |
| CE-04 | Appel sans réponse | Lire | Aucune conversation, donc aucune heure à reprendre | 5.8 : seul le réalisé se reprend |
| CE-05 | Consultation close avec Louise le jour de l'occurrence | Relier | Reliée | 5.8 (ADR-0076) : la consultation consignée réalise l'occurrence |
| CE-06 | Consultation avec Louise la veille | Relier | Refus : pas le jour de l'occurrence | 5.8 : on ne relie que la consultation du jour |
