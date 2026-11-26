# Cas d'essai — US-479 : repousser une anomalie de planification revenue à l'identique

- **Exigence** : Devis 6.7 — les interventions non assignées ou en chevauchement sont signalées aux responsables.
- **Objets essayés** : `AnomalieRelevee` (domaine), `VeillerSurLaPlanification` (application) — ADR-0117, Liquibase 158.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/notification/veille-et-recus-de-livraison.feature` (US-479).
- **Doubles** : `AnomaliesReleveesEnMemoire`, sous `ContratDesAnomaliesRelevees` (mémoire et PostgreSQL).
- **Autres preuves** : `AnomalieReleveeTest`; `RoutesApplicationTest` › veille; `VeilleDeLaPlanificationSurPostgresTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une visite de demain sans intervenant, signalée; confiée, la veille passe | L'intervenant est retiré, la veille passe | Une seconde notification | Revenue à l'identique, l'anomalie se repousse |
| CE-02 | CE-01 | La veille passe deux fois encore | Toujours deux notifications | Aucune répétition tant qu'elle dure |
| CE-03 | Une visite laissée par le plan du jour (signalée à son calcul), confiée, puis retirée | La veille passe | Une notification de la veille | Un signalement d'avant la résolution ne vaut pas pour le retour |
