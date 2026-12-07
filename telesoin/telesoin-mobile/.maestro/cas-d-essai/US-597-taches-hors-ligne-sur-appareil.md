# Cas d'essai — les tâches de l'intervenante hors ligne, sur l'appareil (US-597)

- **Exigences** : Devis 5.6, 6.8; addenda 2, Q10 (« consulter et mettre à jour les tâches et leur statut en contexte
  de mobilité, selon leurs droits d'accès, y compris en mode hors ligne »).
- **Parcours** : `.maestro/11-taches-hors-ligne.yaml` puis `.maestro/12-taches-au-retour-du-reseau.yaml`, joués par
  `outils/demontrer-sur-appareils.sh` juste après le parcours 10 (qui a lu « Mes tâches » en ligne). Entre les deux, le
  script coupe puis rétablit la doublure (`POST /__controle/hors-ligne`) : la requête reste sans réponse, comme en mode
  avion, sur Android comme sur iOS, dont le simulateur ne sait pas couper son réseau. Le script contrôle ensuite qu'un
  seul changement est arrivé, avec son motif (TH-03).
- **Données** : `.maestro/donnees/demonstration.json` — `equipe.taches` (« Rappeler la pharmacie », transition
  `reporter` à motif exigé) et `marqueurs.motifHorsLigne`.
- **Non éprouvé ici** : le refus du serveur au retour du réseau (rendu web TA-12, unitaire HL-04); la vraie API.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| TH-01 | File lue en ligne au parcours 10; doublure coupée | « Mes tâches » | « Hors ligne : vos tâches telles que lues à … »; « Rappeler la pharmacie » paraît |
| TH-02 | TH-01 | « Changer l'état : Rappeler la pharmacie », « Reportée », motif, « Enregistrer l'état » | « En attente d’envoi : Reportée » sur la carte; « Changement gardé sur l’appareil : il partira au retour du réseau. » |
| TH-03 | Doublure rétablie | « Messages de l'équipe », puis « Mes tâches » | « 1 changement fait hors ligne a été envoyé. », « À jour à … », plus d'attente; la doublure a reçu **un seul** `reporter` pour `t-retard`, avec le motif |
