# Cas d'essai — tâches de l'intervenante sur le téléphone (US-589)

- **Exigences** : Devis 5.6 (suivre les tâches planifiées, réalisées, partiellement réalisées, refusées, reportées),
  5.7 (ajouter une tâche ponctuelle, son échéance, documenter sa réalisation).
- **Décision** : ADR-0193; maquette M08 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`).
- **Objets essayés** : `src/intervenant/taches.ts`, `src/intervenant/libelles-des-taches.ts` (unitaires, `taches.test.ts`,
  CE-01 à CE-06); écran `src/ecrans/TachesDeLIntervenante.tsx` par son rendu web
  (`telesoin-ui/e2e/mobile-natif/taches-de-l-intervenante.spec.ts`, TA-01 à TA-09, données
  `donnees/taches-de-l-intervenante.json`).
- **Hors de portée** : TalkBack et VoiceOver sur appareil; le serveur réel (cycle de vie, autorisations), éprouvé par
  les essais BDD et d'intégration des tâches (US-208, DYN-08).

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Tâches en retard, du jour, des jours suivants, dans le désordre | Trois groupes dans cet ordre, chacun par échéance; « en retard » est le jugement du serveur; « aujourd'hui » au calendrier de l'établissement; aucun groupe vide |
| CE-02 | Transition qui exige un motif, une réalisation, ou rien | Motif exigé, constat exigé, durée en chiffres; rien d'autre n'est envoyé que ce que la transition demande |
| CE-03 | Tâche ponctuelle | Assignée à soi, échéance 17 h du jour choisi; personne, description, date mal formée, invalide ou passée refusées en désignant le champ |
| CE-04 | Lecture de sa file | Un appel par état ouvert (`A_FAIRE`, `EN_COURS`), à son nom; pages réunies |
| CE-05 | Libellés | Chaque groupe nommé; chaque champ a sa correction; échéance du jour avec l'heure, autre jour avec la date |
| CE-06 | Personnes de la tournée | Une fois chacune, par nom; aucune sans tournée |

## Rendu (TA) — téléphone 390 × 844, axe-core et mise en page dans chaque état

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| TA-01 | Intervenante; le serveur offre `taches-intervenante` | Ouvrir l'onglet « Tâches » | Groupes « En retard (1) », « Aujourd'hui (1) », « Plus tard (1) »; chaque tâche avec la personne, l'échéance et l'état; aucune violation, aucun recouvrement ni débordement, cibles ≥ 44 px |
| TA-02 | Le serveur n'offre pas `taches-intervenante` | Se connecter | Aucun onglet « Tâches » |
| TA-03 | Tâche ouverte | « Changer l'état » | Les états proposés sont ceux que le serveur rend pour cette tâche, et eux seuls |
| TA-04 | État qui exige un motif | « Enregistrer l'état » sans motif, puis avec | D'abord la correction écrite sous le champ, rien d'envoyé; puis l'envoi porte le motif seul, « État enregistré. » est annoncé et la file relue |
| TA-05 | État qui achève la tâche | Durée « vingt », puis constat et 20 | Correction de la durée; puis l'envoi porte `realisation` (constat, 20 min) |
| TA-06 | Le serveur refuse (409, `detail`) | Enregistrer | Le motif du serveur est affiché, la saisie reste |
| TA-07 | Serveur injoignable (503) | Ouvrir l'onglet, puis « Réessayer » serveur revenu | Message d'échec et « Réessayer »; puis la file |
| TA-08 | Aucune tâche ouverte | Ouvrir l'onglet | « Aucune tâche ouverte à votre nom. » |
| TA-09 | Personnes de la tournée | « Ajouter une tâche », envoyer vide, puis remplir | Corrections écrites; puis l'envoi porte la personne choisie, la description, l'échéance et `assigneA` = soi; « Tâche ajoutée. » annoncé |
