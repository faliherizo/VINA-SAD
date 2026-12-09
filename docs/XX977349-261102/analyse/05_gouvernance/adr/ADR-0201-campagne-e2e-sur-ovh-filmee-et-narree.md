# ADR-0201 — Campagne e2e sur la démonstration OVH, filmée et narrée en français

- **Statut** : Accepté — réalisé le 2026-12-09 : 100 cas, 93 joués avec succès d'un trait (exécution ZQ7, section 7
  rejouée en QV4), 6 exclus (6.1 à 6.6, cartographie absente d'OVH); film complet de 34 min 32 s
- **Date** : 2026-12-08
- **Exigences** : toutes les exigences fonctionnelles du Devis (sections 1 à 12); WCAG 2.2 AA / SGQRI 008 3.0
- **S'appuie sur** : ADR-0147 (vidéos des exigences), `e2e/ovh/campagne-ovh.md` (cas), ADR-0198 (pagination)

## Contexte et problème

Les essais de bout en bout existants tournent contre une API simulée (`simulerLApi`) ou un serveur local. Ils ne
prouvent pas que la démonstration publiée (https://telesoin.vinaitsolution.com) fait ce que le Devis exige, avec
ses vraies données, son vrai réseau et ses vrais comptes. Il fallait aussi des vidéos de vitrine d'une heure et plus,
à vitesse réelle, avec une voix qui dit ce qui se passe, sans texte incrusté dans l'image.

## Options envisagées

1. **Rejouer la suite locale contre OVH** : ses cas dépendent des données simulées (noms, nombres exacts), et une
   partie modifie l'état sans le rétablir.
2. **Vidéos narrées à la main** : non reproductibles; elles divergent de l'application à la première livraison.
3. **Une campagne propre à OVH** : cas décrits en `.md`, données et narration en JSON, projet Playwright `ovh`,
   rapporteur dédié et montage automatique (retenue).

## Décision

- **Projet Playwright `ovh`** (`E2E_OVH=1 npm run e2e:ovh`) : aucun serveur local, un seul exécutant (le domaine
  verrouille un compte après cinq échecs), une reprise au plus (le réseau), vidéo de chaque cas à 1280 × 800.
- **Cas décrits** dans `e2e/ovh/campagne-ovh.md`; **données et narration** dans `e2e/ovh/donnees/section-NN.json`;
  chaque cas se déclare par `casOvh(donnees, id, corps)`, qui contrôle aussi, à la fin de chaque cas : aucune
  réponse 5xx de l'API, aucune valeur brute affichée (`NaN`, `undefined`), axe-core sans violation.
- **Démonstration préservée** : ce qu'un cas crée porte le suffixe de l'exécution; ce qu'il modifie (libellé,
  paramètre, valeur de liste) est rétabli dans un `finally`. Aucune suppression des données de démonstration.
- **Montage** (`npm run videos:ovh`, `outils/assembler-videos-ovh.mjs`) : la narration est lue par la voix
  française du système (`say`, Amélie, fr_CA), posée à 0,6 s; si elle dépasse l'essai, la dernière image est tenue.
  Rien n'est accéléré ni incrusté. Sorties : un MP4 par cas, par critère, le film complet, et `manifeste.json` qui
  porte la description écrite de chaque vidéo. Les décisions du montage sont pures et éprouvées
  (`outils/videos-ovh/montage.mjs`, 100 % des lignes et des branches).
- **Dépendances externes** (⛔ E-02, E-03 : I-CLSC, flux ADT) : le cas montre l'écran réel et son état, sans rien
  inventer; il est marqué ⛔ dans la campagne.

## Conséquences

- La campagne a déjà relevé, sur la démonstration, des défauts que la suite simulée ne voyait pas : « NaN j NaN h »
  pour un jalon non atteint (l'API omet un champ nul), deux fils d'Ariane sur la page d'une demande et sur
  l'historique de la fiche, « Demandes › Demandes » dans le fil de la coquille, et « Urgente · priorité Urgente ».
  Tous corrigés dans le même changement, avec leurs essais.
- Une exécution laisse des données suffixées sur la démonstration (demandes, valeurs de liste désactivées) : c'est
  voulu (rejouable, traçable), et elles ne heurtent pas l'exécution suivante.
- Le montage exige macOS (`say`) et ffmpeg; les vidéos produites ne sont jamais versionnées (`src/assets/videos-ovh/`).
