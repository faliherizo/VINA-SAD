# Cas e2e — US-579 : indicateurs et rapports (E14), administration et paramétrage (E15)

- **Exigence** : Devis 11.1 à 11.4, 1.2, 4.10, 12.1, 12.2; addenda Q33 (cibles); maquettes E14 et E15; ADR-0181,
  note 12.
- **Écrans** : `/rapports/cibles` (nouvelle adresse, sous la permission des rapports), `/rapports`,
  `/constructeur-de-rapports`, `/tableaux-de-bord`, `/dictionnaire-de-donnees`, `/extraction`, `/utilisation`
  (rubrique « Indicateurs »); `/rubriques/administration` (espace « Administration », en bas du rail);
  `/parametrage/types-de-plan` (nouvelle adresse); `/plans-d-intervention`. Comptes « pilote » et « administration ».
- **Données** : `e2e/donnees/indicateurs-et-administration.json`; cibles et rapports de la doublure
  `librairie/cibles-simulees.ts` (aucune cible livrée : chaque indicateur est « à fixer »), navigation et écrans de
  `librairie/api-simulee.ts` (aucun point d'entrée nouveau).
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; statut et écart d'un indicateur écrits en mots,
  jamais portés par la seule couleur; un seul `h1` par page.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-579-01 | Compte « pilote », accueil | « Indicateurs » dans le rail | adresse `/rapports/cibles`; `h1` « Cibles de Santé Québec »; navigation « Indicateurs et rapports » : « Cibles de Santé Québec » (`aria-current="page"`), « Rapports », « Constructeur », « Tableaux de bord », « Dictionnaire », « Extraction », « Utilisation », chacune à son adresse |
| CE-579-02 | CE-579-01 | — | trois cartes d'indicateur (`h3`) : « Usagers en attente d'un premier service », « Attente en cours à la date », « Attente écoulée jusqu'au premier service (30 derniers jours) »; chacune dit Mesure, Cible « À fixer par l'établissement », Écart « Aucun écart : la cible est à fixer par l'établissement », Statut « À fixer par l'établissement » |
| CE-579-03 | CE-579-02 | « Déclarer une cible » : usagers en attente, l'établissement, valeur 1, valide du 2026-11-01 | « Cible déclarée. »; la première carte dit « 1 usager(s) au-dessus de la cible » et « Cible non atteinte »; la version paraît dans « Versions des cibles » |
| CE-579-04 | CE-579-03 | « Ouvrir les rapports » | adresse `/rapports`; un seul `h1` « Rapports »; la vue « Rapports » porte `aria-current="page"`; aucune carte de cibles au pied de l'écran |
| CE-579-05 | Chaque vue de la barre | — | un seul `h1`, celui de l'écran réuni; la vue courante marquée |
| CE-579-06 | Compte « administration » | « Administration », en bas du rail | adresse `/rubriques/administration`; `h1` « Administration »; navigation « Écrans de l'administration » : familles en boutons `aria-expanded="true"` (« Établissement », « Listes et libellés », « Accès et partenaires », « Données et conformité », « Exploitation » selon l'offre); chaque réglage avec sa phrase |
| CE-579-07 | CE-579-06 | « Rechercher un réglage » : « role » | annonce « n réglage(s) correspondent. » en `role="status"`; « Rôles » reste offert, sa famille « Accès et partenaires » dépliée; les familles sans réglage correspondant disparaissent |
| CE-579-08 | CE-579-07 | « zzz » | « Aucun réglage ne correspond à « zzz ». Retirez un mot pour élargir. »; aucune famille |
| CE-579-09 | CE-579-06, recherche vide | bouton de la famille « Établissement » | `aria-expanded="false"`, sa liste masquée; au clavier (Espace) elle se déplie de nouveau |
| CE-579-10 | Compte « pilote », `/plans-d-intervention` | « Configurer les types et les gabarits de plan » | adresse `/parametrage/types-de-plan`; `h1` « Types et gabarits de plan »; régions « Ciblage des types de plan » et « Gabarits de plan »; fil d'Ariane « Administration › Types et gabarits de plan » |
| CE-579-11 | Compte « pilote », `/rubriques/administration` | — | famille « Outils cliniques » avec « Types et gabarits de plan » |
