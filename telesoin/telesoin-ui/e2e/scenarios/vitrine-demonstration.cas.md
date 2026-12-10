# Cas e2e — démonstration filmée des exigences fonctionnelles sur la vitrine (ADR-0147, US-547)

- **Spécification** : `e2e/scenarios/vitrine-demonstration.spec.ts`
- **Données** : `e2e/donnees/vitrine-videos.json` (manifeste d'essai : 3 critères de 3 sections, 3 cas réussis, 1 en
  échec, 1 non filmé, 2 non applicables) et **une seule vidéo légère**, `e2e/donnees/videos/exemple.mp4` (2 s, 4 Ko) avec
  sa vignette `exemple.jpg`, servies à la place de chaque fichier du manifeste.
- **Doublure** : les adresses `assets/videos-des-exigences/**` sont interceptées; aucune vidéo réelle n'est lue.
- **Chaque état** (liste, vidéo ouverte, aucune vidéo disponible) est éprouvé : axe-core sans violation (SGQRI 008 3.0
  / WCAG 2.2 AA) en thème clair et en thème sombre, aucun débordement, aucun recouvrement, cibles d'au moins 44 px
  (page grand public), aux largeurs 390, 768, 1280 et 1680.

| Cas | Gestes | Attendu |
|---|---|---|
| E2E-VID-1 | Ouvrir `/` sans session, aller à « Démonstration » | « Démonstration sur données d'essai »; bilan « 3 cas filmés et réussis sur 5 cas applicables »; ligne des échecs exclus; film complet avec contrôles, `preload="none"`, vignette, aucune piste de sous-titres, décrit à côté par l'élément que nomme `aria-describedby`; sections 1, 5 et 7; critères repliés; aucune vidéo téléchargée |
| E2E-VID-2 | Au clavier : tabuler jusqu'au critère 1.1, Entrée | `aria-expanded="true"`; la vidéo du critère et, à côté, ses deux cas dans l'ordre avec le lien « Vidéo du cas EF-1.1-1 seul (0:02) »; le cas non applicable avec son motif |
| E2E-VID-3 | Lire la vidéo du critère ouvert (`play()`) | La vidéo avance (temps > 0), à vitesse 1 (`playbackRate` = 1), sans son ni texte ajouté |
| E2E-VID-4 | Ouvrir le critère 5.4 (sans vidéo) | « Aucune vidéo pour ce critère »; « En échec à l'enregistrement : vidéo exclue. »; « Pas encore filmé. »; motif QR-24 |
| E2E-VID-6 | Ouvrir le critère 7.1, filmé comme la campagne OVH (narré, MP4 seul) | Une seule source `video/mp4`; à côté de la vidéo, la narration écrite du cas EF-7.1-1 |
| E2E-VID-5 | Manifeste absent (404) | « Aucune vidéo n'est disponible sur cet environnement. » annoncé (`role="status"`); aucun lecteur, aucun critère |
