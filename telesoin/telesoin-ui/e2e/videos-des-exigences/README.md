# Vidéos de démonstration des exigences fonctionnelles

Décision : [ADR-0147](../../../../docs/XX977349-261102/analyse/05_gouvernance/adr/ADR-0147-videos-de-demonstration-des-exigences-sur-la-vitrine.md)
· stories US-546 (enregistrement, assemblage) et US-547 (vitrine).

Chaque vidéo est **l'enregistrement d'un cas d'essai** de la campagne des exigences fonctionnelles
(`e2e/exigences/fonctionnelles/sections-*.spec.ts`, cas décrits dans `cas-sections-*.md`, données dans
`e2e/exigences/donnees/fonctionnelles-*.json`). Aucun scénario ni aucune donnée n'est propre à la vidéo : c'est la même
campagne, rejouée vidéo activée. Démonstration **sur données d'essai** : l'interface est réelle, les réponses du serveur
sont simulées comme dans l'essai.

- vitesse réelle — aucun `slowMo`, aucune pause ajoutée;
- aucun texte dans l'image — ni sous-titre, ni titre, ni bandeau; ce que montre chaque vidéo est écrit **à côté**, sur
  la vitrine;
- un cas en échec n'a pas de vidéo : il est exclu et signalé; un cas non applicable n'en a pas non plus, et la vitrine
  donne son motif.

## Produire les vidéos

Sur un poste calme (la durée filmée est celle de l'essai), depuis `telesoin/telesoin-ui` :

```bash
rm -rf e2e/resultats/videos-des-exigences          # facultatif : repartir de zéro
E2E_PORT=4347 npm run videos:exigences             # rejoue les cas EF-x.y-n, une vidéo par cas
npm run videos:assembler                           # MP4 + WebM, vignettes, vidéos par critère, film complet, manifeste
```

Rejouer un seul critère complète les résultats sans effacer les autres :
`npm run videos:exigences -- -g "EF-7\.1-"` puis `npm run videos:assembler`.

Sur un poste très chargé, `E2E_DELAI_SERVEUR=900000` laisse au serveur de développement le temps de compiler.

| Étape | Lit | Écrit |
|---|---|---|
| `videos:exigences` (projet Playwright `videos-des-exigences`, rapporteur `rapporteur.ts`) | specs et JSON de la campagne | `e2e/resultats/videos-des-exigences/resultats.json`, `cas/EF-x.y-n.webm` |
| `videos:assembler` (`outils/assembler-videos-des-exigences.mjs`, ffmpeg) | ce qui précède, la matrice (titres des sections) | `src/assets/videos-des-exigences/` |

Essais de l'assemblage : `npm run test:videos`.

## Ce qui est produit

Dans `src/assets/videos-des-exigences/` (ignoré par git) :

| Fichier | Contenu |
|---|---|
| `cas/EF-x.y-n.mp4`, `.webm`, `.jpg` | un cas réussi : H.264 (lu partout), VP9, vignette |
| `criteres/x.y.mp4`, `.webm`, `.jpg` | les cas réussis du critère, bout à bout |
| `film/film-complet.mp4`, `.webm`, `.jpg` | les critères des sections 1 à 12, bout à bout |
| `manifeste.json` | critères, cas, résultats (`reussi`, `echoue`, `non-filme`, `non-applicable`), motifs, durées, fichiers, totaux |

## Publier

- **Par l'interface** : produire les vidéos avant `docker build` — le dossier est dans `src/assets`, il entre dans
  l'image et nginx le sert sous `/assets/videos-des-exigences/`.
- **Par un stockage** (Blob Azure, par exemple) : `npm run videos:assembler -- --base https://<compte>.blob.core.windows.net/videos-des-exigences/`,
  copier le dossier dans le stockage, et le seul `manifeste.json` dans `src/assets/videos-des-exigences/`. Ajouter
  l'origine du stockage à `media-src` et `img-src` de la politique de contenu.

Sans manifeste, la vitrine annonce qu'aucune vidéo n'est disponible.

## Essais de la vitrine

- Karma : `src/app/fonctionnalites/vitrine/vitrine.spec.ts`;
- e2e : `e2e/scenarios/vitrine-demonstration.spec.ts` (cas `vitrine-demonstration.cas.md`, données
  `e2e/donnees/vitrine-videos.json`, une vidéo d'exemple de 4 Ko `e2e/donnees/videos/exemple.mp4`) : axe-core en thème
  clair et sombre dans chaque état — liste, vidéo ouverte, aucune vidéo —, débordement, recouvrement et cibles de 44 px
  à 390, 768, 1280 et 1680 px.
