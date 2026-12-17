# Cas d'essai — la visite en écran poussé (US-593, seconde partie)

- **Exigences** : Devis 3.5 (consignes mises en évidence), 7.1 (début et fin du service), 4.2 (plan en vigueur),
  6.8 (hors ligne).
- **Décision** : ADR-0193; maquette M04 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`).
- **Objets essayés** : `src/intervenant/visite-en-cours.ts`, entrée `visitesEnCours` du coffre (unitaires,
  `visite-en-cours.test.ts`, CE-01 à CE-04); `src/ecrans/MaTournee.tsx` (visite poussée, `SurPlace`, `AFaire`) par son
  rendu web (`telesoin-ui/e2e/mobile-natif/visite-de-l-intervenante.spec.ts`, VI-01 à VI-06, données
  `donnees/visite-de-l-intervenante.json`); les parcours existants (`confirmer-avec-preuve`, `exigences-fonctionnelles-
  mobiles`, `parcours-a-z-mobile*`) passent par l'écran poussé.
- **Écarts avec la maquette** :
  - *Allergies et dernière note* (M04 ① et ④) : le paquet de tournée ne les emporte pas — il est minimisé (nom,
    adresse, consignes, plans; ADR-0050). Les ajouter élargit ce que l'appareil garde : story serveur et revue de la
    vie privée à décider, rien n'est inventé ici (écart E-M7).
  - *« Je suis arrivée »* devient « Je suis sur place », formulation neutre.
  - *Tâches réalisées de M06* : la confirmation ne porte pas de liste d'interventions; les interventions cochées se
    reprennent dans la note, d'un geste.
  - *M05 et M06 en écrans à eux* : la note, les formulaires et la confirmation restent dans la visite, sous ses zones,
    tels qu'ils étaient — mêmes champs, mêmes contrôles, mêmes essais.

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Plans de la personne | Une intervention par élément : ses moyens, à défaut son objectif; rien sans plan |
| CE-02 | « Sur place » | Noté une fois, au coffre jusqu'à l'échéance du paquet; chaque visite pour soi |
| CE-03 | Interventions | Cochées sans doublon, décochées; phrase dans l'ordre du plan; rien si aucune |
| CE-04 | Début proposé | L'arrivée à l'heure de l'établissement, « AAAA-MM-JJTHH:MM » |

## Rendu (VI) — téléphone 390 × 844, axe-core, mise en page et cibles de 44 px dans chaque état

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| VI-01 | Tournée | Ouvrir la fiche, puis « Retour à ma tournée » | Écran « Visite — Tremblay, Louise »; consigne au-dessus de « Je suis sur place »; « À faire pendant la visite »; retour à la tournée |
| VI-02 | Visite ouverte | « Je suis sur place », puis « Réalisé » | « Sur place depuis … »; le début proposé est aujourd'hui |
| VI-03 | Visite ouverte | Cocher une intervention, revenir, rouvrir | Toujours cochée; l'autre non |
| VI-04 | Deux interventions cochées, note commencée | « Ajouter les interventions cochées à la note » | La phrase s'ajoute à la note, dans l'ordre du plan; le bouton disparaît |
| VI-05 | Téléphone couché (844 × 390) | Ouvrir, cocher | Lisible, sans débordement ni recouvrement |
| VI-06 | Tournée défilée vers le bas (390 × 520), constat US-610 sur OVH | Ouvrir la visite | La fiche s'ouvre en haut : titre « Visite — … » et « Retour à ma tournée » à l'écran |
| VI-07 | Visite annulée d'une personne qui a une autre visite dans la tournée (son dossier est donc sur l'appareil) | Ouvrir la fiche | « Visite annulée »; ni « Je suis sur place », ni confirmation, ni note : rien à saisir |
