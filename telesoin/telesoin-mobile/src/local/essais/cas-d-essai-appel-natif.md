# Cas d'essai — appel vidéo natif de l'usager (US-634, ADR-0251)

- **Exigence** : critères 7.x et 18.x du Devis (appel audio et vidéo au domicile; accessibilité mobile WCAG 2.2 AA).
- **Objets essayés** : `src/local/sonnerie-poussee.ts` (lecture de la poussée d'appel, inscription de l'appareil),
  `src/local/deroulement-de-l-appel.ts` (explication, permissions, repli audio, reconnexion),
  `src/local/appel-de-l-equipe.ts` (répondre sur l'application installée).
- **Essais** : `sonnerie-poussee.test.ts`, `deroulement-de-l-appel.test.ts`, `appel-de-l-equipe.test.ts` (Node,
  `npm test`); parcours Maestro 13 et 14 sur émulateur (`.maestro/`).
- **Hors de portée** : la réception réelle d'une poussée PushKit ou FCM (compte Apple Developer, projet Firebase).

| Cas | Situation | Geste | Résultat attendu |
|---|---|---|---|
| SP-01 | Poussée `{type: appel, appel, geste, video, expireA}` | La lire | Signal lu, sans aucun champ clinique |
| SP-02 | Poussée d'un autre sujet ou mal formée | La lire | Rien ne sonne |
| SP-03 | Signal SONNER / TAIRE / échu / déjà écarté | Décider | Relever les appels ouverts / taire / ignorer |
| SP-04 | Voie et jeton présents | Ouvrir la session | Appareil inscrit pour la personne suivie |
| SP-05 | Sans voie, sans jeton, serveur injoignable | Ouvrir la session | Rien d'inscrit, rien ne casse (la voie individuelle demeure) |
| SP-06 | Appareil inscrit | Se déconnecter | Jeton retiré; un échec n'empêche pas la déconnexion |
| DA-01 | Premier appel | Répondre | L'explication précède la demande du système |
| DA-02 | Appel vidéo, caméra refusée | Continuer | Appel en audio, et c'est dit |
| DA-03 | Tout accordé | Continuer | Caméra et micro publiés, aucun avis |
| DA-04 | Micro refusé | Continuer | « Micro refusé : votre équipe ne vous entendra pas » |
| DA-05 | Caméra en panne pendant l'appel | — | Bascule en audio |
| DA-06 | Salle jointe | Équipe absente, arrive, part | En attente / en cours / en attente |
| DA-07 | Appel en cours | Réseau coupé puis rétabli | « Réseau perdu : reconnexion… » puis reprise |
| DA-08 | Échec, puis fin | — | Une fois fini, rien ne rouvre l'appel |
| DA-09 | Chaque phase | — | Un libellé annoncé au lecteur d'écran |
| DA-10 | Appel audio | — | Jamais d'avis sur la caméra |
| AE-02 | Application installée avec module média natif | Sonnerie | « Répondre » offert (sans le module : renvoi au poste) |
