# Cas d'essai — documents à signer de l'intervenante (US-591)

- **Exigences** : Devis 4.8 (signature, cosignature, approbation des documents cliniques), 4.2 (PTI cosigné).
- **Décision** : ADR-0193; maquette M07 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`); circuit et
  preuve d'identité par acte : ADR-0041, ADR-0173, ADR-0025.
- **Objets essayés** : `src/intervenant/signatures.ts`, `src/intervenant/libelles-des-signatures.ts` (unitaires,
  `signatures.test.ts`, CE-01 à CE-05); écran `src/ecrans/DocumentsASigner.tsx`, atteint par le compteur « À signer »
  de « Ma journée », par son rendu web (`telesoin-ui/e2e/mobile-natif/documents-a-signer.spec.ts`, SI-01 à SI-09,
  données `donnees/documents-a-signer.json`).
- **Écarts avec la maquette et la story** :
  - *Hors réseau* : la story prévoyait une signature gardée sur l'appareil et envoyée au retour. Le serveur exige,
    pour chaque acte, une preuve d'identité fraîche qu'il vérifie et consomme (ADR-0041) : une signature différée ne
    prouverait pas qui l'a donnée. Sans réseau, l'écran le dit et rien n'est gardé. La note de visite, elle, se signe
    hors ligne sur l'appareil (ADR-0171).
  - *Lecture du document* : l'API des signatures donne le titre, l'auteur, l'empreinte, l'intégrité et les actes, pas
    le contenu du plan ou de la fiche, comme sur le poste. Le contenu se lit depuis son module.
  - *« Lire et signer »* : la file du serveur (`/api/signatures/a-traiter`) ne contient que les cosignatures et les
    approbations; la signature de l'auteur se fait là où le document est rédigé.
  - *Signature personnelle* (ADR-0126) : elle s'ouvre chez le fournisseur, sur le poste; le téléphone le dit.

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Actions du serveur | Un geste par action; un refus suit la cosignature et l'approbation, jamais la signature; aucun geste si la signature personnelle est exigée |
| CE-02 | Saisie | Refusée sans « J'ai lu », sans mot de passe, ou (refus) sans motif ou au-delà de 1000 caractères; code du second facteur rogné, omis s'il est vide; motif envoyé seulement pour un refus |
| CE-03 | Geste valide | Réauthentification d'abord, puis l'acte (`cosignature`…) ou le refus (étape et motif) |
| CE-04 | Échecs | Preuve refusée : aucun acte envoyé; 409 → document changé; 5xx → indisponible; sans code HTTP → hors réseau; 401/403 à l'acte → identité; autre → refusé |
| CE-05 | Libellés | Étape attendue avec son rang, geste, correction de chaque champ, phrase de chaque échec |

## Rendu (SI) — téléphone 390 × 844, axe-core, mise en page et cibles de 44 px dans chaque état

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| SI-01 | Deux documents en attente | Compteur « À signer », puis « Retour à ma journée » | La file : étape attendue (rang), titre, type et personne, auteur et date, rôle attendu; retour à la journée |
| SI-02 | PTI à cosigner | Lire; confirmer sans lecture, puis sans mot de passe; puis avec | Empreinte, intégrité, acte de l'autrice; deux corrections écrites, rien d'envoyé; puis réauthentification et `…/cosignature`, « c'est fait », file vide |
| SI-03 | PTI à cosigner | « Refuser la cosignature » sans motif, puis avec | Correction du motif; puis `…/refus` avec `{etape: COSIGNATURE, motif}` |
| SI-04 | Mot de passe refusé (401) | Confirmer | « Identité non confirmée… »; aucun acte envoyé; mot de passe effacé |
| SI-05 | Le serveur répond 409 à l'acte | Confirmer | « Le document a changé depuis son ouverture : relisez-le avant de décider. » |
| SI-06 | Fiche à signature personnelle exigée | Lire | « …ouvrez-le sur le poste pour le signer »; aucun bouton « Confirmer » |
| SI-07 | File vide | Compteur « À signer : Rien à signer » | « Aucun document en attente de votre signature. » |
| SI-08 | Réseau coupé | Revenir à la file; puis « Réessayer » réseau revenu | « …Ils exigent le réseau. »; la file se relit |
| SI-09 | Téléphone couché (844 × 390) | Lire, choisir le refus | Lisible, sans débordement ni recouvrement |
