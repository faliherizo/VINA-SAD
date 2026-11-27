# Cas e2e — conservation par catégorie de pièce et durée et lieu d'archivage (Devis 3.7, 3.8; US-528, US-529, ADR-0138)

Scénarios ajoutés à `scenarios/conservation.spec.ts`; données dans `donnees/conservation-archivage.json`. L'API est
simulée par `librairie/conservation-simulee.ts` selon la forme de `GET /api/conservation/calendrier` (champ
`archivage`, champ `lEmporteSurLeDossier` de chaque catégorie) et de `GET /api/conservation/archives` (champ
`conservation`); aucune adresse nouvelle. Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2
AA), aucun débordement ni recouvrement, cibles ≥ 24 px (écran d'administration, non grand public; les cibles propres
à l'écran à 44 px), aux quatre largeurs (390, 768, 1280, 1680).

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Catégorie « Photos cliniques » (PHOTO_CLINIQUE) à fixer | Consigner 120 mois après le dépôt | La catégorie dit « Cette règle l'emporte sur celle du dossier… »; avant la règle, elle ne le dit pas |
| CE-E2 | Réglages déclarés : 120 mois, remise hors plateforme à « BAnQ — versement »; un dossier archivé | Ouvrir l'écran | Section « Réglages d'archivage » : durée, lieu, destination, « L'archivage d'un dossier inscrira… », lien vers `/parametres`; l'archive listée dit « Archive conservée 120 mois, jusqu'au 2036-11-18 · … · BAnQ — versement » |
| CE-E3 | Réglages non déclarés (défaut) | Ouvrir l'écran, puis consigner une version du dossier « archiver » | « Non déclaré »; « L'archivage est refusé tant que ces réglages manquent : … »; la version est refusée, le refus affiché (« réglages d'archivage de l'établissement sont incomplets ») |
