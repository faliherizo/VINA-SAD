# Cas d'essai — tâches de l'intervenante sur le téléphone (US-589, US-597)

- **Exigences** : Devis 5.6 (suivre les tâches planifiées, réalisées, partiellement réalisées, refusées, reportées),
  5.7 (ajouter une tâche ponctuelle, son échéance, documenter sa réalisation); 6.8 et addenda 2, Q10 (« consulter et
  mettre à jour les tâches et leur statut en contexte de mobilité […] y compris en mode hors ligne », US-597).
- **Décision** : ADR-0193; maquette M08 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`).
- **Objets essayés** : `src/intervenant/taches.ts`, `src/intervenant/libelles-des-taches.ts` (unitaires, `taches.test.ts`,
  CE-01 à CE-06); `src/intervenant/taches-hors-ligne.ts` (unitaires, `taches-hors-ligne.test.ts`, HL-01 à HL-06); écran `src/ecrans/TachesDeLIntervenante.tsx` par son rendu web
  (`telesoin-ui/e2e/mobile-natif/taches-de-l-intervenante.spec.ts`, TA-01 à TA-12, données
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

## Unitaires hors ligne (HL, US-597)

| Cas | Situation | Résultat attendu |
|---|---|---|
| HL-01 | Réseau présent | Le changement d'état part; rien ne reste au coffre |
| HL-02 | Réseau absent (erreur sans code HTTP), deux changements | Les deux se gardent au coffre chiffré de la tournée, dans l'ordre des demandes |
| HL-03 | Le serveur refuse (409) | Le refus est rendu tel quel; rien n'est gardé : le renvoyer n'y changerait rien |
| HL-04 | Trois changements en attente, le deuxième refusé au retour du réseau | Envoyés dans l'ordre; deux envoyés, le refusé rendu avec le libellé de sa tâche, aucun renvoi; coffre vide |
| HL-05 | Trois en attente, le réseau retombe après le premier | Un envoyé, les deux suivants restent dans leur ordre; file vide : rien d'écrit au coffre |
| HL-06 | Lecture gardée; changements en attente sur une tâche | La lecture se relit avec son heure; la tâche en attente montre le dernier changement demandé et n'offre plus de transition |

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
| TA-10 | File lue en ligne, puis réseau coupé (requête sans réponse) | Changer d'onglet aller-retour; reporter « Rappeler la pharmacie » avec un motif | « Hors ligne : vos tâches telles que lues à … » en alerte; la tâche reste dans sa file; « Changement gardé sur l’appareil… » annoncé, « En attente d’envoi : Reportée » sur la carte, aucune transition offerte; rien d'envoyé; aucune violation, aucun recouvrement |
| TA-11 | Le changement de TA-10 en attente | Réseau rétabli; relire la file, puis la relire encore | « 1 changement fait hors ligne a été envoyé. »; « À jour à … »; un seul envoi, avec le motif; rien renvoyé à la lecture suivante |
| TA-12 | Le changement de TA-10 en attente; le serveur le refuse (409) | Réseau rétabli; relire la file, puis la relire encore | « Refusé par le serveur : « Reportée » pour « Rappeler la pharmacie ». … » en alerte; plus d'attente sur la carte; un seul envoi, jamais renvoyé |

Sur l'appareil : TH-01 à TH-03 (`.maestro/cas-d-essai/US-597-taches-hors-ligne-sur-appareil.md`).
