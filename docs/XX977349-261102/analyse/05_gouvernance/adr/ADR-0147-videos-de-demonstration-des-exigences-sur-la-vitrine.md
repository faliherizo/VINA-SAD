# ADR-0147 — Vidéos de démonstration des exigences fonctionnelles, enregistrées par la campagne e2e et montrées sur la vitrine

- **Statut** : Accepté
- **Date** : 2026-11-27
- **Exigences** : démonstration des critères fonctionnels 1.1 à 12.x (Partie A de la matrice `10_exigences_du_devis.md`,
  colonne « Mode de vérification » : « Démonstration »); accessibilité SGQRI 008 3.0 / WCAG 2.2 AA (1.2.1, 1.4.3,
  1.4.11, 2.1.1, 2.5.8, 3.1.2, 4.1.2)
- **S'appuie sur** : ADR-0108 (libellés des écrans par clé), ADR-0122 (texte d'une autre langue annoncé), ADR-0061 et
  ADR-0133 (stockage Blob sur Azure)
- **Migration** : aucune
- **Stories** : US-546 (enregistrement et assemblage des vidéos), US-547 (section « Démonstration » de la vitrine)
- **Livrables** : projet Playwright `videos-des-exigences` (`telesoin-ui/playwright.config.ts`), rapporteur
  `telesoin-ui/e2e/videos-des-exigences/rapporteur.ts`, assemblage `telesoin-ui/outils/assembler-videos-des-exigences.mjs`
  et `outils/videos-des-exigences/catalogue.mjs` (essais `catalogue.test.mjs`), page `UI/vitrine/` (`vitrine.ts`,
  `videos-des-exigences.ts`, `vitrine.spec.ts`), e2e `e2e/scenarios/vitrine-demonstration.spec.ts` et son `.cas.md`,
  mode d'emploi `telesoin-ui/e2e/videos-des-exigences/README.md`

## Contexte et problème

La vitrine (page publique `/`) montrait un film commenté : des segments joués sur la pile en conteneurs, ralentis
(`slowMo: 220`), une voix de synthèse et un sous-titrage actif d'emblée, plus quatre-vingt-cinq chapitres transcrits.
Ce film ne couvrait qu'un parcours choisi, et pesait 35 Mo dans le dépôt.

La demande est autre : **une démonstration de toutes les exigences fonctionnelles du client**, **générée à partir des
essais e2e**, à **vitesse normale**, **sans texte en sous-titre**, et qui montre réellement chaque fonction en la
testant **avec les données JSON des cas d'essai**, au plus petit niveau de fonctionnalité.

Ces essais existent : la campagne `e2e/exigences/fonctionnelles/sections-*.spec.ts` joue 264 cas `EF-x.y-n` (sections
1 à 12), décrits en `.md` et pilotés par `e2e/exigences/donnees/fonctionnelles-*.json`, contre l'interface servie par
le serveur de développement, les réponses du serveur étant simulées (`api-simulee.ts` et les doublures par section).

## Facteurs de décision

- Une vidéo ne montre que ce qu'un essai a **réussi** : l'enregistrement d'un cas en échec n'est pas une démonstration.
- Aucune donnée, aucun scénario propres à la vidéo : la démonstration ne peut pas dériver des essais.
- Vitesse réelle, image du navigateur seule : rien n'est accéléré, ralenti, titré ni incrusté.
- Une vidéo muette préenregistrée exige une alternative textuelle (WCAG 1.2.1) : elle est écrite **à côté** de la
  vidéo, dans la page, jamais dans l'image.
- Les vidéos lourdes ne vont pas dans git.
- La vitrine reste légère : soixante-dix vidéos ne se téléchargent pas à l'ouverture de la page.

## Options envisagées

1. **Rejouer la campagne existante avec la vidéo activée** (retenue).
2. Écrire des scénarios de démonstration dédiés, avec leurs propres données.
3. Garder le film commenté et sous-titré, en l'allongeant.
4. Incruster le titre de chaque cas dans l'image (bandeau injecté dans la page, ou titre ajouté au montage).
5. Montrer sur la page une vidéo par cas (264 lecteurs).
6. Versionner les vidéos (dépôt ou Git LFS).

## Décision

### Enregistrement (US-546)

Un projet Playwright **`videos-des-exigences`** rejoue les spécifications de la campagne telles quelles
(`testDir: e2e/exigences/fonctionnelles`, `grep: /EF-\d+\.\d+-\d+/` — le contrôle de cohérence avec la matrice ne filme
rien), vidéo **activée pour chaque cas** à 1280 × 800, **sans `slowMo`** ni pause ajoutée, sans trace. Les cas
non applicables ne lancent pas de navigateur : ils n'ont pas de vidéo, et sont listés avec leur motif, repris des
données. Les contrôles d'état de la campagne (axe-core, mise en page à 1280 puis 390 px) restent dans l'essai : ils
font partie de ce qui est éprouvé, et la vidéo les montre tels quels.

Un **rapporteur** (`--reporter=list,./e2e/videos-des-exigences/rapporteur.ts`) note pour chaque cas son résultat et sa
durée, et copie à la fin de la passe la **plus longue** de ses vidéos sous `cas/EF-x.y-n.webm` (une page ouverte un
instant pour la connexion a la sienne, presque vide). Une passe partielle complète `resultats.json` sans effacer les
autres cas. Le même projet retire aussi le ralenti du film de la pile (`demonstration`).

### Assemblage (US-546)

`outils/assembler-videos-des-exigences.mjs` (ffmpeg et ffprobe du poste, outils et non dépendances livrées) :

- chaque cas **réussi** en **MP4 H.264** (`yuv420p`, `+faststart`, CRF 28) et en **WebM VP9**, à 25 images/s, sans
  piste audio, nommé par son identifiant, avec sa **vignette** prise aux trois cinquièmes;
- **une vidéo par critère** (ses cas réussis bout à bout, sans réencodage) et **un film complet** (les critères des
  sections 1 à 12 bout à bout), à vitesse 1×, sans titre;
- un **manifeste** `manifeste.json` : critères (section, titre, statut de la matrice), cas (titre, profil, résultat
  `reussi`/`echoue`/`non-filme`/`non-applicable`, motif, fichiers, durée), totaux, adresse de base des fichiers.

Un cas **en échec** est exclu, signalé par l'assemblage et par la vitrine sous son critère. Les fonctions de catalogue
sont pures et éprouvées (`node --test`).

### Hébergement

Les fichiers sont écrits dans `telesoin-ui/src/assets/videos-des-exigences/`, **ignoré par git** : quand ils sont
produits avant la construction de l'image, l'interface les sert elle-même (`/assets/videos-des-exigences/…`, même
origine, `media-src 'self'` suffit). Pour un stockage (Blob Azure, ADR-0061/0133), `--base <adresse>` inscrit
l'adresse publique dans le manifeste, et la page lit les fichiers là; la politique de contenu doit alors autoriser
cette origine dans `media-src` et `img-src`. Le film commenté de la pile et ses quatre fichiers sortent du dépôt :
son montage écrit désormais dans `e2e/resultats/film-commente/`.

### Vitrine (US-547)

La section « Démonstration » lit le manifeste (`VideosDesExigences`) et présente trois états : **chargement**
(annoncé), **aucune vidéo disponible** (annoncé, sans lecteur ni liste inventés), **disponible** :

- « Démonstration sur données d'essai », ce que sont les vidéos, et le bilan réel (cas filmés et réussis, applicables,
  critères, non applicables; échecs exclus s'il y en a);
- le **film complet** : `<video controls preload="none" playsinline poster>`, MP4 puis WebM, aucune piste de
  sous-titres, aucune lecture automatique; **à côté**, sa durée et ce qu'il montre, relié par `aria-describedby`;
- les **critères par section**, chacun un bouton de divulgation (`aria-expanded`, `aria-controls`) portant son
  identifiant, son titre, son statut écrit (Conforme / Partiel) et sa durée; ouvert, la vidéo du critère et, à côté,
  **ses cas dans l'ordre où la vidéo les montre**, chacun avec le lien vers sa vidéo seule, puis les cas sans vidéo et
  leur raison (non applicable : motif; en échec : vidéo exclue; pas encore filmé);
- textes venus des données annoncés `lang="fr"` (ADR-0122), libellés de l'écran par clé en français et en anglais
  (ADR-0108), cibles de 44 px, thème clair et sombre par les jetons de l'interface.

## Conséquences

- **Positives** : la démonstration couvre chaque cas applicable des sections 1 à 12 et se refait par deux commandes
  (`npm run videos:exigences`, `npm run videos:assembler`); elle ne peut pas montrer ce qui ne passe pas; elle ne
  vieillit pas en silence; le dépôt perd 35 Mo; la page ne télécharge aucune vidéo avant qu'on la demande.
- **Négatives** : la démonstration est faite **sur données d'essai**, réponses du serveur simulées — elle montre
  l'interface et ses règles, non la pile déployée (ce que fait toujours le film de la pile, `npm run demonstration`);
  la page le dit. Les contrôles d'accessibilité de la campagne passent la fenêtre à 390 px : la vidéo montre ces
  instants au format téléphone. La durée d'un cas dépend de la charge du poste qui enregistre : on enregistre sur un
  poste calme. Les vidéos d'une image de production doivent être produites avant sa construction, ou servies par un
  stockage. ffmpeg est requis sur le poste qui assemble.
- **Hors champ** : narration et sous-titres (refusés par la demande, et sans objet pour une vidéo muette); audiodescription
  (WCAG 1.2.5, niveau AA, ne vise que les médias synchronisés avec son — l'alternative textuelle de 1.2.1 couvre la
  vidéo seule).

## Options écartées

- **Scénarios dédiés (2)** : une seconde source de vérité, avec ses données, qui dériverait de la campagne — la vidéo
  montrerait ce qu'aucun essai ne vérifie.
- **Film commenté prolongé (3)** : la demande exclut le texte en sous-titre, et une voix impose un sous-titrage
  (WCAG 1.2.2); le ralenti exigé par la voix contredit la vitesse normale.
- **Titres incrustés (4)** : texte dans l'image, illisible par une technologie d'aide, intraduisible, et explicitement
  exclu; un bandeau injecté modifierait de surcroît la page éprouvée.
- **Une vidéo par cas sur la page (5)** : 264 lecteurs et vignettes pour une page publique; la vidéo par critère, ses
  cas décrits à côté et un lien vers chaque cas seul donnent le même accès.
- **Vidéos versionnées (6)** : plusieurs centaines de mégaoctets réécrits à chaque passe; Git LFS ajoute un service à
  exploiter pour un artefact qui se reproduit en une commande.
