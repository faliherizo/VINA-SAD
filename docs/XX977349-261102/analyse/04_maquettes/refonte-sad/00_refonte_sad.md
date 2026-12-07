# Refonte de l'interface web autour des besoins du SAD — principes, architecture d'information et inventaire des écrans

> Révision 2026-12-01. Maquette **cible** de l'interface web (`telesoin/telesoin-ui`) refondue autour des besoins
> fonctionnels du soutien à domicile (Devis, sections 1 à 12; addenda no 1). Elle part des exigences, non des écrans
> existants : chaque écran cité ici dit quelles exigences il sert, et chaque exigence fonctionnelle a son écran.
> L'application mobile (usager, proche, tournée) a sa propre refonte
> ([`../refonte-sad-mobile/00_refonte_sad_mobile.md`](../refonte-sad-mobile/00_refonte_sad_mobile.md)); ses maquettes
> actuelles ([`../maquettes_mobile.md`](../maquettes_mobile.md)) décrivent l'existant.
>
> Documents de la maquette :
>
> | Document | Contenu |
> |---|---|
> | Ce document | Pourquoi refondre, rôles, architecture d'information, système visuel, règles communes, inventaire |
> | [`01_ecrans_dossier_et_demandes.md`](01_ecrans_dossier_et_demandes.md) | E01 à E08 : accueil, demandes, usager, dossier clinique, plans |
> | [`02_ecrans_planification_et_suivi.md`](02_ecrans_planification_et_suivi.md) | E09 à E16 : agenda, horaires et charges, routes, services rendus, partenaires, rapports, paramétrage |
> | [`svg/`](svg/) | Un fichier `.svg` par écran (largeur portable 1280 px), et sa variante téléphone (390 px) quand la disposition change |
> | [`03_validation.md`](03_validation.md) | Traçabilité exigence → écran → composant → essai, écarts avec l'interface actuelle |

## 1. Pourquoi refondre

L'interface actuelle a grandi lot après lot : **102 routes**, une entrée de menu par fonction, chaque écran conçu
pour son critère. Elle est conforme, accessible et essayée — mais elle se lit comme le Devis, non comme une journée de
travail. Trois constats guident la refonte :

1. **Le travail part de la personne suivie**, non du module : l'intervenante qui ouvre un dossier passe aujourd'hui
   par une dizaine d'écrans (fiche, dossier de santé, plans, formulaires, chronologie, pièces jointes, signatures)
   reliés par des liens. La refonte réunit le dossier en **un espace à onglets**, avec un bandeau d'identité et de
   consignes toujours visible.
2. **Chaque rôle a une journée type** : l'accueil devient un **tableau du jour par rôle** (file de demandes pour
   l'accueil-orientation, agenda et tournée pour l'intervenante, tableau des charges et anomalies pour la
   coordination, indicateurs pour le pilotage), au lieu d'un menu commun.
3. **Les fonctions rares quittent la navigation principale** : paramétrage, référentiels, gabarits, exploitation et
   sécurité rejoignent un espace « Administration » distinct.

Rien de ce qui est conforme n'est retiré : la refonte **réorganise** les écrans et leurs composants, elle ne change ni
les règles métier, ni les points d'entrée de l'API, ni les droits.

## 2. Rôles et journées types

| Rôle (`ROLE_TS_…`) | Personne | Ce qu'elle fait d'abord | Écran d'accueil |
|---|---|---|---|
| `INSCRIPTION` | Agente d'accueil et d'orientation | Recevoir, compléter et orienter les demandes; inscrire l'usager | E02 File des demandes |
| `INTERVENANT` | Infirmière, TS, ergothérapeute, ASSS… | Voir sa journée, ouvrir un dossier, documenter, confirmer les services | E01 Ma journée |
| `PILOTAGE` (coordination clinique) | Coordonnatrice, chef d'équipe | Équilibrer les charges, planifier, régler les anomalies, approuver | E01 Tableau de coordination |
| `PILOTAGE` (direction, qualité) | Gestionnaire | Suivre les indicateurs, les cibles, les écarts | E14 Indicateurs |
| `PARTENAIRE` | EÉSAD, RPA, RI, RTF… | Accepter les orientations, confirmer les services, lire le PSI partagé | Portail partenaire (E13) |
| `ADMINISTRATION`, `EXPLOITATION` | Pilote fonctionnel, exploitant | Paramétrer, publier, surveiller | E15 Administration |

Les rôles et leurs écrans d'accueil restent déterminés par le serveur (`/api/navigation`, modules et permissions,
FONC-T06) : la maquette décide de l'**organisation**, le serveur de ce qui est **offert**.

## 3. Architecture d'information

```
┌─ Barre supérieure ────────────────────────────────────────────────────────────────────────────┐
│ VINA TÉLÉSOIN · établissement │ Recherche d'usager (Ctrl+K) │ Tâches (3) │ Messages (1) │ FR/EN │ Compte │
├─ Navigation (rail gauche, 5 à 7 entrées selon le rôle) ─┬─ Contenu ─────────────────────────────┤
│ ▸ Ma journée / Coordination                              │ Fil d'Ariane                          │
│   Demandes                                               │ Titre de la page + actions primaires  │
│   Usagers                                                │ ───────────────────────────────────── │
│   Agenda et tournées                                     │ Contenu                               │
│   Services rendus                                        │                                       │
│   Partenaires                                            │                                       │
│   Indicateurs                                            │                                       │
│   ─────────                                              │                                       │
│   Administration (si permis)                             │                                       │
└──────────────────────────────────────────────────────────┴───────────────────────────────────────┘
```

**Espace Usager** (le cœur) : un **bandeau** fixe sous la barre (nom, âge, NAM masqué, programme, milieu de vie,
**consignes de sécurité** en évidence, allergies), puis des **onglets** : Aperçu · Fiche · Chronologie · Santé
(problèmes, allergies, médication) · Plans · Formulaires et évaluations · Services et rendez-vous · Documents ·
Partenaires · Historique. Chaque onglet a sa propre adresse (`/usagers/{id}/plans`), pour le lien direct et le
retour arrière.

Règles de navigation :

- **Au plus 7 entrées** dans le rail; les fonctions rares sont dans « Administration ».
- **Recherche d'usager globale** dans la barre (nom, date de naissance, NAM, numéro de dossier — 3.3), clavier
  (`Ctrl+K`) et bouton.
- **Fil d'Ariane** sur toute page de second niveau; le titre de la page est le premier `h1`.
- Sous **1024 px**, le rail devient un menu repliable (bouton « Menu », `aria-expanded`); sous **600 px**, les onglets
  de l'espace usager deviennent une liste déroulante nommée « Section du dossier ».

## 4. Système visuel

La refonte **reprend les jetons existants** (`src/styles/jetons.css`) — leurs contrastes sont déjà calculés pour les
deux thèmes — et en précise l'usage :

| Rôle | Jeton | Clair | Sombre | Contraste vérifié |
|---|---|---|---|---|
| Fond de page | `--ts-fond` | `#f5f7f9` | `#101b21` | — |
| Surface (cartes) | `--ts-surface` | `#ffffff` | `#16242c` | — |
| Texte courant | `--ts-texte` | `#16242e` | (thème sombre) | ≥ 4,5:1 sur fond et surface |
| Texte secondaire | `--ts-texte-attenue` | `#4d626f` | (thème sombre) | ≥ 4,5:1 sur surface |
| Action, lien, onglet actif | `--ts-accent` | `#0d6270` | (thème sombre) | ≥ 4,5:1 (texte) et 3:1 (limite) |
| Limite de composant | `--ts-bordure-forte` | `#7b8c99` | (thème sombre) | ≥ 3:1 (WCAG 1.4.11) |
| États | `--ts-succes`, `--ts-vigilance`, `--ts-urgente`, `--ts-critique` (+ `-fond`) | | | texte ≥ 4,5:1 sur leur fond |

- **Typographie** : police système (`--ts-police`), corps `--ts-taille-m` (15 px), titres `--ts-taille-xl/xxl`;
  chiffres tabulaires pour les heures et les durées (`--ts-police-chiffres`).
- **Espacement** : grille de 8 px (`--ts-espace-*`); marges de page 24 px (portable), 16 px (téléphone).
- **Cibles** : **44 px au moins** (`--ts-cible-min`) pour tout contrôle — au-delà des 24 px de WCAG 2.5.8, parce que
  l'interface sert aussi des personnes âgées et des postes partagés en déplacement.
- **Couleur jamais seule** : chaque état porte un mot et, au besoin, une icône (« ⚠ Consigne », « En retard »).
- **Densité** : deux réglages, « Confortable » (défaut) et « Compact » pour la coordination (tableaux), mémorisés au
  profil — jamais au-dessous de 44 px de cible.

## 5. Règles communes à tous les écrans (non négociables)

1. **WCAG 2.2 AA et SGQRI 008 3.0** : axe-core sans violation **dans chaque état** (chargement, vide, rempli, erreur,
   formulaire ouvert, menu déplié); focus visible et jamais piégé; ordre de tabulation = ordre de lecture; libellés qui
   disent l'action; messages d'erreur qui disent quoi corriger; texte espacé (1.4.12) sans perte.
2. **Aucune superposition** : aucun élément n'en recouvre un autre, à aucune des largeurs 390, 768, 1280, 1680 px, en
   aucun état; aucun débordement horizontal; les éléments d'une même rangée s'alignent.
3. **États déclarés** pour chaque écran : chargement (squelette ou « … », jamais une page blanche), vide (une phrase qui
   dit pourquoi), erreur (ce qu'il faut faire, saisie conservée), refus (le motif du serveur, dans la langue choisie).
4. **Langue** : tout texte visible vient des clés de libellés (critère 1.2); le schéma de chaque écran est rédigé en
   français, la version anglaise suit les mêmes clés.
5. **Journalisation visible** : toute action qui écrit au dossier dit « consigné par … le … » après coup.

## 6. Conventions des schémas SVG

- Un fichier par écran : `svg/Exx-nom.svg`, cadre **1280 × 800** (portable); une variante `svg/Exx-nom-390.svg`
  (**390 × 844**) quand la disposition du téléphone diffère au-delà de l'empilement.
- **Fil de fer annoté** : formes simples, textes réels en français (pas de « lorem »), couleurs des jetons ci-dessus
  (clair), police `system-ui`. Les annotations (numéros ① ② … renvoyant au texte du document) sont en
  `--ts-accent` sur pastille blanche.
- Le SVG porte `role="img"`, un `<title>` et une `<desc>` qui résument l'écran — il doit être lisible par un lecteur
  d'écran dans la documentation.
- Valide (`xmllint --noout`), sans script, sans police distante, sans image externe.

## 7. Inventaire des écrans et des exigences servies

| Écran | Rôles | Exigences du Devis (et addenda) | Écrans actuels réunis |
|---|---|---|---|
| **E01** Ma journée / Tableau de coordination | Intervenant, Coordination | 5.6, 5.7, 5.9, 6.7, 2.1 (résumé), 10.1 | accueil, tâches, anomalies |
| **E02** File des demandes | Accueil, Coordination | 2.1, 2.2, 2.3, 2.5, 3.1 (rapprochement) | demandes, listes d'attente |
| **E03** Demande — détail, orientation, priorité | Accueil, Coordination | 2.2, 2.3, 2.4, 2.6, 8.4, 8.6 | demande, orientations |
| **E04** Recherche et inscription d'usager | Accueil | 3.1, 3.3, 3.4 | registre, recherche détaillée, doublons |
| **E05** Espace usager — Aperçu et Fiche | Tous (selon droits) | 3.2, 3.4, 3.5, 1.3, Q15 (milieu de vie), Q27 (heures CES/AAD), Q13 (RSIPA) | fiche, consignes, milieu de vie |
| **E06** Espace usager — Chronologie et Documents | Intervenant | 3.6, 3.7, 3.8, 4.6, 4.7 | chronologie, pièces jointes, export |
| **E07** Espace usager — Santé, Formulaires et notes | Intervenant | 4.1, 4.3, 4.4, 4.5, 4.9, 4.10 (lecture), Q40 (médication) | dossier de santé, formulaires, notes |
| **E08** Espace usager — Plans | Intervenant, Coordination | 4.2, 4.8, 4.11, Q18, Q19, Q25 | plans, signatures, PSI partagé, remise PDF |
| **E09** Agenda et planification | Intervenant, Coordination | 5.2, 5.3, 5.4, 5.5, 5.8, 5.11 | agenda, interventions |
| **E10** Horaires, charges et continuité | Coordination | 5.1, 5.9, 5.10, 5.12, 2.7 | horaires, charges, transferts |
| **E11** Routes et carte | Coordination (répartiteur) | 6.1, 6.2, 6.3, 6.5, 6.6, 6.7 | routes, carte |
| **E12** Services rendus et conciliation | Intervenant, Coordination | 7.1 à 7.6, 9.1, Q27 | services rendus, corrections, factures |
| **E13** Partenaires et portail | Coordination, Partenaire | 8.1 à 8.6, Q18 (PSI), Q37 | répertoire, ententes, portail |
| **E14** Indicateurs et rapports | Pilotage | 11.1, 11.2, 11.3, Q33 (cibles) | rapports, vues, dictionnaire |
| **E15** Administration et paramétrage | Administration | 1.2, 1.3, 4.10, 11.4, 12.1, 12.2 | référentiels, modèles, formulaires, gabarits, modules |
| **E16** Messages et notifications | Tous | 10.1, 8.6 | messagerie, avis |

La tournée de l'intervenante (6.4, 6.8, 6.9) est servie par l'application mobile (refonte : M01 à M10); la maquette
web n'en donne que la vue de suivi (E09 et E11).

## 8. Suite

1. Écrans E01 à E16 (documents 01 et 02, avec leurs SVG), puis validation (document 03).
2. **Plan de refonte** : un ADR (choix de l'architecture d'information, de la navigation et de la migration écran par
   écran, sans toucher à l'API) et ses stories, une par écran ou groupe d'écrans, chacune avec ses essais e2e
   (accessibilité, superposition, quatre largeurs).
3. **Intégration** dans `telesoin-ui`, écran par écran, derrière les mêmes adresses quand c'est possible (redirections
   sinon), chaque étape vérifiée par la passe complète.
