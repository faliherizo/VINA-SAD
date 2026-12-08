# ADR-0199 — Mon agenda et Mon horaire en calendrier : grille horaire à la semaine, placement partagé, liste par jour à l'étroit

- **Statut** : Accepté — intégré
- **Date** : 2026-12-08
- **Exigences** : critère 5.1 (horaire de l'intervenant, ADR-0033), planification de l'agenda; WCAG 2.2 AA /
  SGQRI 008 3.0 (1.3.1, 1.3.2, 1.4.1, 1.4.10, 2.1.1, 2.4.7, 2.5.8)
- **S'appuie sur** : ADR-0195 (interface web sur téléphone, 360 px), `GrilleDeLAgenda` et `SemaineDeLIntervenant`
  (données et logique d'états inchangées)

## Contexte et problème

« Mon agenda » montrait les interventions de la semaine en colonnes de cartes empilées, et « Mon horaire »
montrait chaque jour en texte (« Disponible : 08:00 – 12:00, 13:00 – 16:00 »). Ni l'un ni l'autre ne laissait voir
d'un coup d'œil **où** tombent les plages dans la journée, les trous entre elles ni les chevauchements. Les
utilisateurs attendaient un calendrier à la semaine, comme dans leur agenda personnel.

La contrainte est double : une grille horaire de sept colonnes ne se lit pas sur un téléphone de 360 px (ADR-0195),
et une plage de quinze minutes, dessinée à l'échelle, ferait une cible de 16 px.

## Options envisagées

1. **Une bibliothèque de calendrier** (FullCalendar et semblables) : poids notable, thème à réaccorder aux jetons
   `--ts-*`, balisage que l'on ne maîtrise pas pour les lecteurs d'écran, et licences commerciales sur les vues
   avancées.
2. **Une grille horaire seule, avec un défilement latéral sur téléphone** : contraire à 1.4.10 (redistribution),
   et illisible à 45 px par jour.
3. **Un placement partagé et deux mises en page pour un même balisage, choisies par la largeur du calendrier**
   (retenue).

## Décision

- **`partage/calendrier.ts`** calcule tout, en minutes depuis minuit, dans les heures de l'établissement que le
  serveur rend déjà (« 08:30 ») :
  - les **bornes** de la grille : de l'heure entière la plus tôt à la plus tardive de la semaine, jamais moins que
    08:00 – 18:00;
  - les **repères d'heure** de la gouttière;
  - le **placement** de chaque plage : distance au haut, hauteur montrée, voie et nombre de voies de son groupe.
    Les plages qui se chevauchent se rangent **côte à côte**.
  - Une plage brève est montrée plus haute que sa durée : **44 px** pour un bloc qui se choisit (agenda),
    **36 px**, une demi-heure, pour un bloc qui se lit seulement (horaire). C'est la hauteur **montrée**, non la durée, qui décide
    des voies, si bien que deux plages brèves consécutives ne se recouvrent jamais à l'écran.
  - Une plage qui couvre **toute la journée** (00:00 à 24:00, une absence d'une journée) ne se place pas sur la
    grille. Elle va dans la rangée « Toute la journée », sinon elle étirerait la grille sur vingt-quatre heures.
  - Une plage qui passe minuit s'arrête, sur ce jour, à minuit.
- **`partage/styles-du-calendrier.ts`** : deux mises en page, choisies par une **requête de conteneur**
  (`@container (min-width: 52rem)`), non par la largeur de la fenêtre. Le même écran peut être étroit à côté d'un
  panneau ouvert.
  - **À l'étroit** (téléphone, tablette) : un jour sous l'autre, ses plages en liste dans l'ordre de la journée.
    Aucun défilement latéral. Le seuil de 52 rem tient compte des noms : sous lui, sept colonnes font moins de
    100 px, et un nom n'y tient plus.
  - **Au large** : la gouttière des heures, puis une colonne par jour. Une heure fait 72 px : un bloc de trois
    quarts d'heure tient trois lignes. Une colonne où des interventions se chevauchent réserve **7,5 rem par
    voie**; si la place manque, le calendrier défile de côté en lui-même, jamais la page. Les colonnes partagent les rangées de la
    grille (**sous-grille**), si bien que l'en-tête d'un jour plus long à écrire ne décale pas les heures.
    Un bloc montre l'heure et le nom; le détail se lit au panneau de l'intervention, et toujours par les lecteurs
    d'écran. La durée fixe la **hauteur minimale** d'un bloc, non sa hauteur : sous un espacement de texte agrandi
    (1.4.12), un nom trop long passe à la ligne et le bloc s'allonge, au lieu d'être rogné ou réduit à des points
    de suspension. Un bloc allongé passe devant ses voisins au survol et au focus.
- **Le sens ne tient jamais à la seule couleur** (1.4.1) : une absence a sa bordure double et le mot « Absence »;
  une intervention non assignée a un trait tireté; une intervention annulée est barrée, et son état reste écrit.
- **Accessibilité du balisage** :
  - l'agenda est un groupe nommé, avec une `section` et un titre par jour. Chaque intervention est un bouton,
    l'intervention choisie est marquée par `aria-current`;
  - l'horaire est une liste ordonnée des jours, chaque jour titré par sa date, son statut et ses heures
    disponibles. La gouttière est masquée aux lecteurs d'écran, et l'heure de chaque plage leur est dite « 09:00
    à 10:00 », plutôt que lue sur un tiret;
  - ce qui est masqué à l'œil au large (heure d'un bloc bref, heures disponibles répétées dans l'en-tête, « Aucune
    intervention ») reste dans l'arbre d'accessibilité.
- **Données et logique inchangées** : mêmes appels au serveur, mêmes états (assignée, non assignée, annulée),
  même choix d'intervention. Seul le rendu change. La vue de la semaine d'un intervenant par un gestionnaire
  (`horaires.ts`) bénéficie du même composant que « Mon horaire ».

## Conséquences

- Tout nouveau calendrier à la semaine réutilise `placer()` et `STYLES_DU_CALENDRIER`, et ne fait que choisir sa
  hauteur minimale (cible ou lecture).
- Une plage plus brève qu'une demi-heure, dans l'horaire, est montrée plus longue que sa durée. Son heure exacte
  reste écrite dans le bloc, ou dite aux lecteurs d'écran quand le bloc n'a la place que d'une ligne.
- Les vérifications de bout en bout (`agenda-en-calendrier`, `horaires-et-disponibilites`) contrôlent, de 360 à
  1680 px, l'alignement d'un bloc sur son repère d'heure, les blocs qui se chevauchent côte à côte, les cibles de
  44 px, l'absence de recouvrement et de débordement, et axe-core.
- Écartés pour ce lot : la vue au mois, et le glisser-déposer pour déplacer une intervention. Le déplacement reste
  au panneau de l'intervention, ce qui garde une alternative au clavier (2.5.7) sans rien ajouter.
