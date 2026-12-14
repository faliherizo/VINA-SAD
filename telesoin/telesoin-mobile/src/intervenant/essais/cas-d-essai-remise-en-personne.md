# Cas d'essai — remise de l'invitation au portail en personne, depuis l'application (US-644)

- **Exigences** : Devis 18.13, 16.15; étude `docs/XX977349-261102/analyse/compte-de-l-usager.md` (remise en personne,
  code QR depuis l'application de l'intervenante).
- **Décisions** : ADR-0244 (règle des deux canaux : en main propre, le lien emporte son code), ADR-0265.
- **Objets essayés** : `src/intervenant/remise-en-personne.ts` et `libelles-de-la-remise.ts` (unitaires,
  `remise-en-personne.test.ts`); écran `src/ecrans/RemiseEnPersonne.tsx`, composants `CodeQr.tsx` (vues, Maestro
  `19-remise-de-l-invitation-en-personne.yaml`, `20-remise-hors-ligne.yaml`) et `CodeQr.web.tsx` (SVG, Playwright
  `telesoin-ui/e2e/mobile-natif/remise-en-personne-mobile.spec.ts`).

| Cas | Situation | Résultat attendu |
|---|---|---|
| RP-01 | État du portail | Jamais invité, invitation échue ou compte inactif sans suspension : inviter; invitation active ou compte ouvert : réémettre; compte suspendu : aucune remise |
| RP-02 | Demande | Lien et code `EN_PERSONNE`, langue de l'écran |
| RP-03 | Code QR | Calculé sur l'appareil, correction M; chaque rangée couvre le côté; zone de silence de 4 modules; motif de repérage après elle; déterministe; tracé SVG d'un rectangle par segment sombre; module ≥ 3 points, symbole ≤ 320 points |
| RP-04 | Lien | Relatif : complété sur l'origine de la racine de la plateforme; https exigé, http seulement sur `localhost`, `127.0.0.1`, `10.0.2.2`; tout autre chemin que `/activation#jeton=` refusé |
| RP-05 | Code | Huit caractères en deux groupes de quatre |
| RP-06 | Remise | Lire, puis inviter ou réémettre; code, lien, code QR, échéance montrés; compte suspendu : rien n'est émis |
| RP-07 | Réponse incomplète ou lien étranger | Rien n'est montré, « lien refusé » |
| RP-08 | Échecs | Refus du serveur rendu tel quel; échec réseau ou sans message : « sans réseau » |
| RP-09 | Arrière-plan | Ce qui est montré s'efface dès que l'application quitte le premier plan |
| RP-10 | Langues | fr-CA et en-CA aux mêmes libellés; langue de l'appareil; échéance au fuseau de l'établissement |
