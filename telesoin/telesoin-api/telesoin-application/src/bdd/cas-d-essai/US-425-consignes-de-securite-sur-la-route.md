# Cas d'essai — US-425 : les consignes de sécurité en vigueur accompagnent chaque étape de la route

- **Exigence** : Devis 3.5 — « met en évidence les consignes ou interventions particulières », jusque sur la
  **route** de l'intervenant.
- **Objets essayés** : `PlanifierLesRoutes.optimiser` et `PlanifierLesRoutes.lire` (application), lisant les
  consignes par le port `ConsignesEnVigueur` (adaptateur `ConsignesEnVigueurDeLaFiche`) — ADR-0051, ADR-0062.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/consignes-sur-la-route.feature`.
- **Autres preuves** : `RoutesApplicationTest` › optimiser; Karma `routes.spec.ts`; e2e `routes.spec.ts`
  (étape encadrée « Attention — consignes de sécurité en vigueur »).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Louise a la consigne « Risque au domicile » : « Chien à attacher »; une visite chez elle mardi | Le pilotage optimise les routes de mardi | L'étape chez Louise porte « Risque au domicile » : « Chien à attacher » | 3.5 : la consigne suit la visite sur la route |
| CE-02 | Même consigne, puis retirée | Le pilotage optimise les routes de mardi | L'étape chez Louise ne porte aucune consigne | 3.5 : seules les consignes **en vigueur** sont signalées |
| CE-03 | Une consigne qui n'entre en vigueur que la semaine prochaine | Le pilotage optimise les routes de mardi | L'étape chez Louise ne porte aucune consigne | 3.5 : une consigne future n'est pas encore en vigueur |
| CE-04 | CE-01, plan déjà optimisé | Le pilotage relit le plan de mardi | La relecture porte la même consigne | 3.5 : la consigne se lit à chaque lecture, pas une copie figée dans le plan |
