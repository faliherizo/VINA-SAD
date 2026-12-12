# Cas e2e — enrôlement guidé du second facteur d'un partenaire (Devis 8.2, 8.3; addenda 3, Q16; US-624, ADR-0234)

Scénarios de `scenarios/second-facteur-des-partenaires.spec.ts`; données dans
`donnees/second-facteur-des-partenaires.json`. L'API est simulée selon la forme de `GET/POST /api/second-facteur` et
`POST /api/second-facteur/confirmation` : le facteur devient actif à la confirmation d'un code accepté, un code refusé
rend 422. Le compte est celui de Julie (EÉSAD, `ROLE_TS_PARTENAIRE`), qu'aucune règle n'exempte du second facteur.

Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), focus clavier visible, aucun
débordement ni recouvrement, **cibles ≥ 44 px** (écran destiné à des personnes hors de l'établissement, souvent
novices), à toutes les largeurs de référence (320 à 1680, dont 360, 390, 768, 1280 et 1680).

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Julie se connecte sans second facteur actif; la session est limitée à l'enrôlement | Ouvrir `/second-facteur-requis` | Titre « Activez votre second facteur »; l'obligation dite au partenaire (« Votre compte de partenaire est géré par l'établissement… »); quatre étapes numérotées; aucun « Continuer » mais l'avis qu'il apparaîtra une fois le facteur actif; aucun bouton « Retirer » |
| CE-E2 | Idem | « Activer le second facteur », saisir un code refusé, « Confirmer » | La clé à recopier s'affiche; le refus dit quoi corriger (« Vérifiez l'heure de votre appareil, puis reprenez le code affiché »); toujours pas de « Continuer » |
| CE-E3 | Clé affichée | Saisir le code accepté, « Confirmer » | Les codes de secours s'affichent une fois; « Continuer » reste absent tant qu'ils ne sont pas notés; le facteur est dit actif; aucun bouton « Retirer le second facteur » |
| CE-E4 | Codes affichés | « Je les ai notés » | « Continuer vers l'application » paraît, seul chemin vers la suite |
