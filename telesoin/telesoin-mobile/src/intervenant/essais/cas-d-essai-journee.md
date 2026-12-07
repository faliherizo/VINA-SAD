# Cas d'essai — « Ma journée » de l'intervenante (US-590)

- **Exigences** : Devis 6.4 (horaire et renseignements transmis), 6.5 (réaffectation rapide visible de l'intervenante),
  6.9 (lisible hors réseau), 5.6 (tâches), 4.8 (documents à signer), 10.1 (messages).
- **Décision** : ADR-0193; maquette M01 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`).
- **Objets essayés** : `src/intervenant/journee.ts`, `src/intervenant/libelles-de-la-journee.ts`, entrée `repereDuJour`
  du coffre (unitaires, `journee.test.ts`, CE-01 à CE-06); écran `src/ecrans/JourneeDeLIntervenante.tsx` par son rendu
  web (`telesoin-ui/e2e/mobile-natif/journee-de-l-intervenante.spec.ts`, JO-01 à JO-07, données
  `donnees/journee-de-l-intervenante.json`).
- **Écart avec la maquette** : le compteur des visites dit « à venir » et non « faites » : une visite passée n'est pas
  une visite faite, et l'état « faite » relève de la confirmation (M06, US-593). Le témoin des envois (M10) et
  l'itinéraire viennent avec US-593.

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Instant et fuseau de l'établissement | Jour et heure au fuseau du paquet; repli sur l'heure de l'appareil sans fuseau ou avec un fuseau inconnu |
| CE-02 | Visites du jour, une annulée, une finie, une le lendemain | Prochaine visite : en cours ou suivante, jamais annulée ni finie; compte des visites maintenues et à venir; nom de la personne ou aucun |
| CE-03 | Repère du matin, puis paquet modifié | Rien sans repère ou avec celui d'un autre jour; ajout, retrait, déplacement (heure d'avant), annulation, dans l'ordre de l'horaire |
| CE-04 | Coffre chiffré | Le repère du premier paquet du jour est gardé tel quel; celui d'un autre jour est remplacé; il échoit avec le paquet et part à l'effacement complet |
| CE-05 | Compteurs du serveur | Les trois lus; un compteur en panne vaut `null` sans masquer les autres |
| CE-06 | Libellés | Heure dite (« 9 h », « 10 h 40 »), changement en une ligne, accords (document·s, non lu·s) |

## Rendu (JO) — téléphone 390 × 844, axe-core et mise en page dans chaque état

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| JO-01 | Intervenante, paquet du matin | Se connecter | « Ma journée » est l'onglet choisi; prochaine visite avec personne, service, adresse et consigne écrite; compteurs Visites, Tâches, À signer, Messages; « Aucun changement… » |
| JO-02 | Journée ouverte | « Ouvrir la tournée », puis les compteurs « Tâches » et « Visites » | L'onglet correspondant est choisi (le compteur « À signer » ouvre M07 : SI-01) |
| JO-03 | Le serveur sert le paquet de l'après-midi | Quitter puis revenir à la journée | Trois lignes dans l'ordre de l'horaire : annulée (Tremblay), ajoutée (Côté), déplacée avec l'heure d'avant (Gagnon) |
| JO-04 | Les signatures répondent 503 | Se connecter | « À signer : Non lu : réseau ou serveur indisponible »; les autres compteurs lus |
| JO-05 | Réseau coupé après la connexion | Revenir à la journée | « Hors ligne : la journée vient de la tournée gardée sur l'appareil. »; prochaine visite lisible; compteurs dits indisponibles |
| JO-06 | Seule une visite passée | Se connecter | « Aucune visite à venir aujourd'hui. » |
| JO-07 | Téléphone couché (844 × 390) | Se connecter | Lisible, sans débordement ni recouvrement |
