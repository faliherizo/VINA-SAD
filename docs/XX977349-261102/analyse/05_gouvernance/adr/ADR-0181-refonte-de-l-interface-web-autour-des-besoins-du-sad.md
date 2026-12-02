# ADR-0181 — Refonte de l'interface web autour des besoins du SAD

- **Statut** : Accepté (2026-12-01); intégration à faire, story par story (US-568 à US-580).
- **Date** : 2026-12-01
- **Exigences** : Devis, sections 1 à 12 (toutes), 1.1 et 1.2 (langue), règles d'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA
- **Maquette** : [`04_maquettes/refonte-sad/`](../../04_maquettes/refonte-sad/00_refonte_sad.md) — principes, 16 écrans,
  27 schémas SVG, validation exigence → écran → essai
- **S'appuie sur** : ADR-0108 (libellés), ADR-0123 (langue), ADR-0149 (maquettes mobiles), FONC-T06 (navigation
  calculée par le serveur)

## Contexte et problème

L'interface web a grandi lot après lot : 102 routes, une entrée de menu par fonction, chaque écran conçu pour son
critère. Elle est conforme, accessible et éprouvée, mais elle se lit comme le Devis, non comme une journée de travail :
l'intervenante traverse une dizaine d'écrans pour un même usager, et la coordination assemble elle-même sa vue du jour.
Une fois les exigences fonctionnelles conformes, l'utilisateur a demandé une maquette des besoins du SAD puis
l'intégration de la refonte qui en découle.

## Options envisagées

1. **Habiller l'interface actuelle** (thème, menus regroupés). Écartée : la navigation par fonction reste, et avec elle
   le parcours en dix écrans; le gain serait cosmétique.
2. **Réécrire l'interface d'un bloc** (nouvelle application, bascule unique). Écartée : 1 900 essais Karma et 1 650
   scénarios e2e éprouvent l'interface actuelle; une bascule unique les invaliderait tous à la fois, et une régression
   d'accessibilité passerait inaperçue dans la masse.
3. **Refonte par écran, dans la même application** (retenue) : nouvelle coquille (barre, rail, espace usager à
   onglets), puis chaque écran de la maquette remplace les écrans qu'il réunit, l'un après l'autre; les anciennes
   adresses redirigent vers les nouvelles; les essais d'exigence (EF-x.y-n) sont repris contre le nouvel écran.

## Décision

1. **Architecture d'information** : barre supérieure (recherche d'usager globale, tâches, messages, langue, compte),
   rail de 7 entrées au plus selon le rôle, **espace usager** à bandeau d'identité et de consignes et à onglets, espace
   **Administration** distinct; accueil par rôle (journée, coordination, file des demandes, indicateurs, portail).
2. **Rien ne change côté serveur** sauf les quatre ajouts nommés par la maquette (Q-E01-1, Q-E01-2, Q-E02-1, Q-E05-2),
   chacun dans sa story, avec ses essais; les règles, les droits et les points d'entrée restent.
3. **Système visuel** : les jetons existants (`jetons.css`), cibles de 44 px, deux densités, aucune fenêtre superposée
   hors la confirmation native de sortie d'une saisie.
4. **Ordre d'intégration** : coquille et navigation (US-568), espace usager (US-569 à US-572), accueil et demandes
   (US-573, US-574), planification (US-575, US-576), services rendus et partenaires (US-577, US-578), indicateurs et
   administration (US-579), messages (US-580). Chaque story : cas e2e en `.md` + données JSON d'abord, axe-core dans
   chaque état, aucune superposition aux quatre largeurs, essais d'exigence repris, Karma ≥ 96 % par fichier.
5. **Adresses** : les anciennes routes restent valides par redirection jusqu'à la fin de la refonte; l'aide et le
   guide du formateur suivent chaque écran dans la même story.

## Conséquences

- La refonte se mesure écran par écran; à tout moment l'application est livrable.
- Les essais e2e changent de sélecteurs, non d'assertions : une exigence éprouvée le reste.
- Trois questions restent à l'organisme ou au responsable du produit (Q-E16-2 : échanges entre intervenants, Q35;
  Q-E09-1 : routes visibles de l'intervenante; Q-E12-1 : place des formats de factures) — elles ne bloquent pas
  l'intégration.
