# Cas d'essai — US-584 : seuil de durée par type d'absence (domaine)

- **Exigence** : Devis 2.7 — « continuité des suivis lors d'un changement d'intervenant, d'une absence […] sans
  perte des tâches en cours »; 5.5 — réassigner une intervention avec traçabilité; 5.12 — transférer en bloc une
  charge de cas sans perte. Source de l'intention : réponses d'Urgences-santé (26-015-DO), addenda 7 Q7 et addenda 8
  M-12 — « au-delà d'un seuil par code d'absence, remplacement de long terme, sauf la période en cours ».
- **Objet essayé** : `SeuilDeTransfertTemporaire`, `JoursDAbsence`, `PropositionDeContinuite`, et le transfert
  temporaire (`PerimetreDuTransfert.jusquAu`, `TransfertDeCharge.aRendre`) — ADR-0186, sans E/S, jours fixes.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/continuite/seuil-de-duree-par-type-d-absence.feature`.
- **Situation de départ commune** : aujourd'hui lundi 23 novembre 2026; le type d'absence porte un seuil de 5 jours.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Absence du mardi 24 au samedi 28 (5 jours) | Proposition | Réaffectation à l'occurrence du 24 au 28; aucun transfert | Au seuil : pas au-delà (5.5) |
| CE-02 | Absence du 24 novembre au 4 décembre (11 jours) | Proposition | Transfert temporaire du 24 novembre au 4 décembre; rien à l'occurrence | Au-delà du seuil (5.12) |
| CE-03 | Absence du vendredi 20 novembre au 4 décembre, en cours | Proposition | Aujourd'hui (23) à l'occurrence; transfert temporaire du 24 au 4 décembre | Période en cours exclue du transfert (M-12) |
| CE-04 | Absence de 14 jours qui finit aujourd'hui | Proposition | Réaffectation à l'occurrence du seul 23 | Rien à transférer après aujourd'hui |
| CE-05 | Absence terminée hier | Proposition | Refus « terminée » | Pas de proposition rétroactive |
| CE-06 | Seuil saisi à 0 jour | Lecture du seuil | Refus « de 1 à 365 jours » | Seuil borné (DYN-03) |
| CE-07 | Type sans attribut de seuil | Lecture du seuil | 5 jours | Valeur antérieure à l'attribut |
| CE-08 | Transfert temporaire d'inf.a à inf.b du 24 au 28 | Contrôle des occurrences du 28 et du 29 | Seule celle du 28 est visée | Transfert borné à l'absence |
| CE-09 | Transfert temporaire finissant avant sa date d'effet | Création | Refus « au plus tôt » | Période cohérente |
| CE-10 | Transfert temporaire exécuté : une tâche passée, une laissée en place, une visite passée | Retour | Seule la tâche passée est à rendre (la visite reste à qui l'a reçue : un retiré ne revient pas); le retour va d'inf.b à inf.a, sans terme | Rien ne se perd au retour |
| CE-11 | Transfert sans terme | Retour | Refus « temporaire » | Seul un transfert temporaire se rend |
