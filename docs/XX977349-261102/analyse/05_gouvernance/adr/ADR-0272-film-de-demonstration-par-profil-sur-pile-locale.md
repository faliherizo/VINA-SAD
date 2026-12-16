# ADR-0272 — Film de démonstration par profil, tourné d'un trait sur une pile locale

- **Statut** : Accepté
- **Date** : 2026-12-15
- **Exigences** : les 70 critères fonctionnels de la grille; WCAG 2.2 AA / SGQRI 008 3.0
- **Modifie** : ADR-0147 (vidéos des exigences) et ADR-0201 (campagne filmée sur OVH), pour le film seulement : la
  campagne par cas demeure
- **S'appuie sur** : ADR-0234 (second facteur des partenaires), `telesoin-ui/e2e/demonstration/README.md`

## Contexte et problème

Les vidéos d'ADR-0201 montrent un cas chacune : on y voit une connexion, un geste, une fin, cent fois. Un comité qui
évalue une solution veut suivre une personne dans son travail. Il faut un film par profil, composé comme une
présentation, où chaque exigence est nommée avant d'être montrée, où l'on ajoute, modifie, cherche, assigne et refuse
pour vrai, à vitesse réelle.

Tourner ce film sur la démonstration OVH demande plus de deux heures pendant lesquelles rien ne peut y être livré, y
laisse des données d'essai, et dépend du réseau : une image figée au mauvais moment perd la prise.

## Options envisagées

1. **Assembler les vidéos par cas d'ADR-0201** : chaque cas repart de la connexion; le récit est haché.
2. **Filmer sur OVH** : preuve la plus directe, mais gèle les livraisons et charge un petit serveur partagé.
3. **Filmer sur une pile locale faite des mêmes images qu'OVH, puis contrôler OVH à part** (retenue).

## Décision

- **Pile de tournage** (`deploiement/pile-de-tournage.sh`) : les services de la démonstration OVH, dans les versions
  livrées, sur le poste. Ses secrets sont générés au premier lancement et restent hors du dépôt.
- **Un contexte de navigateur par profil et par surface**, enregistré d'un seul tenant : les diapositives s'enchaînent
  par la navigation de l'application. La session se renouvelle hors champ.
- **Un carton-titre par diapositive** nomme l'exigence. C'est le seul texte ajouté à l'image, par exception à
  ADR-0201. Il porte un repère de couleur que le montage retrouve dans l'image : il y coupe, et y cale la voix.
- **Une diapositive manquée se retourne seule** : le montage retient la dernière prise réussie de chacune.
- **Les préalables d'un autre profil** se font par l'API, sous le compte de ce profil, hors champ. Rien n'est simulé.
- **Scénario en données** : `donnees/profil-*.json` fait foi; les fiches `.md` en sont la lecture.
- **Contrôles à la fin de chaque diapositive** : axe-core, débordement horizontal, aucune valeur brute, aucune réponse
  5xx imprévue, et, quand l'écran dit qu'un accès est fermé, le refus du serveur lui-même.

## Conséquences

- Le film prouve la version livrée, non l'hébergement : la démonstration OVH se contrôle à part, après le tournage.
- Le film dépend de macOS (`say`) et de ffmpeg; il n'est jamais versionné.
- Répéter sans filmer (`npm run film:repeter`) joue les mêmes gestes en quelques minutes : un écran qui change y
  échoue avant le tournage.
- Les données s'accumulent d'une répétition à l'autre. Le film définitif se tourne donc sur une pile neuve, ce qui
  permet aussi d'écarter tout suffixe d'exécution de l'image (`FILM_SANS_SUFFIXE=1`).
