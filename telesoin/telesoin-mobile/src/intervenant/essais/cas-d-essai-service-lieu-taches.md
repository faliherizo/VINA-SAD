# Cas d'essai — US-620 : confirmation mobile avec le service, le lieu et les tâches réalisées

- **Exigence** : Devis 7.1 — « confirmer le début, la fin, la durée, le lieu, le service et les tâches réalisées ».
  Revue finale du 2026-12-10 : l'écran web le permettait, l'application mobile n'envoyait ni service, ni lieu, ni
  tâches.
- **Objets essayés** : `construireConfirmation`, `basculerLaTache` (`saisie.ts`); `recapitulatif`,
  `commandeEnLigne` (`preuves.ts`); `libelles.servicePlanifie`.
- **Serveur** : le paquet emporte les services offerts et les tâches réalisées actifs (`ListesDeSaisie`); la
  synchronisation et la réconciliation les rejouent (`SaisieDeConfirmation`, `SaisieRejouable`); application BDD
  `synchronisation-des-saisies.feature` CE-07, CE-08; `TourneeSurPostgresTest.serviceLieuEtTachesHorsLigne`.
- **Preuves** : `saisie.test.ts`, `preuves.test.ts`.

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Service choisi, lieu saisi avec espaces, tâches cochées (dont une retirée, une en double) | Le service, le lieu nettoyé, les tâches connues une fois chacune, dans l'ordre de la liste |
| CE-02 | Rien de saisi | `service` et `lieu` à `null` (ceux du planifié au serveur), aucune tâche |
| CE-03 | Service hors de la liste, ou paquet d'un serveur antérieur sans liste | Refus en clair, rien n'est mis en file |
| CE-04 | Lieu de 301 caractères / de 300 | Refus / accepté |
| CE-05 | Service non réalisé | Le service part; ni lieu ni tâches (comme à l'écran web) |
| CE-06 | Aucune tâche proposée | Aucune tâche ne part |
| CE-07 | Récapitulatif avant signature | Service, lieu et tâches par leurs libellés; un identifiant inconnu reste lisible |
| CE-08 | Confirmation en ligne avec preuve | La commande porte le service, le lieu et les tâches du constat |
| CE-09 | Option « Service planifié » | Elle nomme le service du paquet quand il le connaît |
