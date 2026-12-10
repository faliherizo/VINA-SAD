# Cas d'essai — messages de l'équipe de l'intervenante (US-592)

- **Exigences** : Devis 10.1 (échanges sécurisés entre intervenants), 6.5 (un changement de tournée annoncé par
  l'équipe), 6.8 et 6.9 (hors réseau).
- **Décision** : ADR-0193; maquette M09 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`); fils,
  membres et droits : ADR-0182.
- **Objets essayés** : `src/intervenant/echanges.ts`, `src/intervenant/libelles-des-echanges.ts`, entrée
  `reponsesEnAttente` du coffre (unitaires, `echanges.test.ts`, CE-01 à CE-05); onglet `messages-equipe`, écran
  `src/ecrans/MessagesDeLEquipe.tsx`, par son rendu web (`telesoin-ui/e2e/mobile-natif/messages-de-l-equipe.spec.ts`,
  ME-01 à ME-08, données `donnees/messages-de-l-equipe.json`).
- **Écarts avec la maquette** :
  - *Un fil par dossier* : le serveur connaît trois natures de fil (groupe d'équipe, groupe transverse, fil à deux,
    ADR-0182), pas de fil par dossier. Le téléphone montre ceux-là, l'équipe avant les autres.
  - *Notification sans contenu* : le serveur n'envoie aucune notification pour les échanges; le compte des non-lus est
    sur « Ma journée ». Rien ne paraît donc sur l'écran verrouillé.
  - *Pièces, réactions, appels, groupes* : restent sur le poste; le téléphone lit et répond.

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Fils de natures, dates et non-lus mêlés, un archivé | Non lus en tête, puis équipe, transverse, à deux, puis le plus récent (sans date en dernier); l'archivé n'est pas montré |
| CE-02 | Réponse | Rognée; refusée vide ou au-delà de 4000 caractères |
| CE-03 | Envoi | En ligne : envoyée, rien gardé; sans réseau : gardée au coffre; refus du serveur : pas gardée |
| CE-04 | Réponses en attente | Envoyées dans l'ordre; un refus est retiré; au premier échec réseau la suite attend; rien à réécrire si rien n'a bougé |
| CE-05 | Libellés | Heure du jour ou date; résumé du fil avec « Non lu » écrit; « Vous » pour ses messages; issues; bilan; accords |

## Rendu (ME) — téléphone 390 × 844, axe-core, mise en page et cibles de 44 px dans chaque état

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| ME-01 | Quatre fils, un archivé | Onglet « Messages » | Rappel de confidentialité; trois fils : à deux (2 non lus) en tête, équipe, groupe; « 2 non lus » écrit, dernier message et son auteur |
| ME-02 | Fil à deux | L'ouvrir; « Envoyer » à vide; puis avec texte | Messages, dont un « Message supprimé. »; `…/lecture` envoyé; correction écrite; puis `…/messages` avec `{texte}`, « Réponse envoyée. », champ vidé |
| ME-03 | Groupe sans droit d'écrire | L'ouvrir | « Ce fil se lit seulement… »; aucun bouton « Envoyer » |
| ME-04 | Réseau coupé à l'envoi | Répondre; puis réseau revenu, « Retour aux fils » | « Pas de réseau : la réponse attend… »; témoin « 1 réponse en attente… »; au retour, « 1 réponse en attente envoyée. », témoin retiré, réponse envoyée une fois |
| ME-05 | La liste répond 503 | Onglet « Messages » | « Les messages n'ont pas pu être lus. Ils exigent le réseau. » |
| ME-06 | Journée, 2 non lus | Compteur « Messages : 2 non lus » | L'onglet des messages est choisi |
| ME-07 | Téléphone couché (844 × 390) | Ouvrir un fil | Lisible, sans débordement ni recouvrement |
| ME-08 | Fil long, liste défilée (390 × 300), garde US-610 | Ouvrir le fil | Le fil s'ouvre en haut : son titre et « Retour aux fils » à l'écran |
