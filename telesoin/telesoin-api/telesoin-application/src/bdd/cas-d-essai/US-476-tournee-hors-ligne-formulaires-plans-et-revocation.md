# Cas d'essai — US-476 à US-478 : formulaires, preuve et plans emportés hors ligne

- **Exigences** : Devis 6.8, 16.11, 23.9 (US-476), 7.6 (US-477), 4.2 (US-478) — ADR-0118, Liquibase 159.
- **Objets essayés** : `TelechargerLaTournee`, `SynchroniserLesSaisies`, `SaisieRejouable`, `PreuveDeTerrain`,
  `SaisieDeFormulaire` (application, tournée).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/tournee/tournee-hors-ligne-enrichie.feature`.
- **Doubles** : les ports voisins (agenda, dossiers, formulaires, services rendus) comptent ce qu'on leur demande.
- **Autres preuves** : mobile `npm test` (coffre des mesures, révocation, formulaires, confirmation en file);
  `FiltreSessionEnVigueurTest` (code « revocation »); `RemplirUnFormulaireTest` › hors ligne; `TourneeApplicationTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Jeanne a un formulaire simple et un formulaire à calculs; un plan en vigueur | Télécharger la tournée | Le paquet emporte les deux formulaires (le second sans questions), le plan élément par élément et les mécanismes offerts de la visite | 6.8, 4.2, 7.6 : ce que la visite exige, rien de plus |
| CE-02 | Un formulaire rempli hors ligne | Synchroniser | Versé par le module des formulaires, à l'instant de la saisie | 6.8 : formulaires emportés hors ligne |
| CE-03 | Le formulaire a été republié depuis | Synchroniser | En conflit, conservé, une tâche de réconciliation | Conflit conservé, rien n'est perdu |
| CE-04 | Une confirmation signée hors ligne | Synchroniser deux fois | Rejouée une fois, avec sa signature; la seconde est « déjà reçue » | 7.6 : preuve hors ligne, idempotente |
| CE-05 | Une confirmation géolocalisée hors ligne, devancée par un collègue | Synchroniser | En conflit; la saisie conservée dit « position relevée » sans aucune coordonnée | Conflit conservé, coordonnées jamais gardées |
