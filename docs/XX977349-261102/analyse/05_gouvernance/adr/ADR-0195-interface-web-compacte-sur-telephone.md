# ADR-0195 — Interface web en fenêtre compacte (téléphone) : barre d'une rangée, menu en tiroir modal, vitrine repliée

- **Statut** : Accepté — intégré dans `telesoin-ui` (coquille, fil d'Ariane, Agenda, Tâches, Connexion, vitrine)
- **Date** : 2026-12-07
- **Exigences** : Devis 23.6; SGQRI 008 3.0 / WCAG 2.2 AA — 1.4.10 (redistribution), 1.4.11, 2.1.1, 2.1.2 (pas de
  piège), 2.4.3 (ordre du focus), 2.4.11 (focus non masqué), 2.5.3 (libellé dans le nom), 2.5.8 (cibles; 44 px
  retenus); règle du projet « aucun élément ne recouvre un autre »
- **Modifie** : ADR-0146 — l'en-tête, décollé sous 1024 px parce qu'il s'enroulait jusqu'à 215 px, redevient collé
  sous 600 px, où il tient désormais en une rangée de 56 px
- **Maquettes** : `analyse/04_maquettes/web-mobile-s21/` (W01 à W06, constat D1 à D6, captures avant et après)

## Contexte et problème

Sur un Samsung Galaxy S21 (fenêtre CSS 360 × 800, densité 3), l'interface web ne débordait pas, mais n'était pas
celle d'un téléphone : l'en-tête enroulait ses commandes sur quatre rangées (27 % de l'écran avant tout contenu), le
menu s'ouvrait dans le flux à côté d'une bande vide sans moyen visible de le refermer, les barres d'outils
s'enroulaient au hasard, la connexion affichait deux marques, et le site vitrine trois rangées d'en-tête encadré.

## Options envisagées

1. **Barre de navigation en bas** (trois à cinq destinations) : le standard des applications natives, mais 10 à 25
   écrans selon le rôle ne s'y réduisent pas sans une seconde navigation; écartée.
2. **Garder l'en-tête enroulé et seulement resserrer les espacements** : moins de travail, mais deux rangées au
   minimum; un en-tête de deux rangées ne peut pas rester collé sans masquer le focus (2.4.11); écartée.
3. **Classe de fenêtre compacte (Material 3, sous 600 px) : barre d'application d'une rangée et tiroir de navigation
   modal** *(retenue)*.
4. **Feuille de styles ou application distincte pour le téléphone** : deux interfaces à tenir accessibles et à
   tester; la vitrine dériverait du produit (même raison que son intégration à l'application); écartée.

## Décision

- **Fenêtre compacte = moins de 600 px** (`max-width: 37.4999rem`), en une seule valeur partout.
- **Barre d'application** : une rangée (`nowrap`), collée en haut, cibles de 44 × 44. Le libellé « Menu », les noms
  « Rechercher », « Tâches », « Messages » et le nom de la personne cèdent la place à une icône SVG `aria-hidden`; le
  texte reste dans le bouton, **visuellement masqué** (`.ts-libelle-large`), et demeure le nom accessible. Le compte
  s'affiche en deux initiales dans l'ordre parlé (« Nom, Prénom » → PN). La langue passe au pied du tiroir.
- **Tiroir** sous 1024 px : superposé (`position: fixed`, `min(20rem, 85vw)`, hauteur `100dvh`), voile cliquable,
  bouton visible « Fermer le menu », Échap; l'en-tête et le contenu reçoivent `inert` pendant l'ouverture, le
  défilement du document est bloqué, et le focus revient à `#bouton-menu` à la fermeture.
- **Focus non masqué** : `scroll-padding-top` suit la hauteur mesurée de la barre (`--ts-hauteur-entete`).
- **Fil d'Ariane** : seul le lien vers le parent reste, précédé de « ‹ »; la page courante, répétée par le `h1`, est
  lue mais non affichée.
- **Motifs d'écran** : navigation de période « ‹ Aujourd'hui › » en un groupe (Agenda); compteurs en bande de trois
  et puces d'état sur une rangée qui défile latéralement, action principale pleine largeur (Tâches); marges des cartes
  réduites; connexion pleine largeur sans carte ni sigle répété.
- **Vitrine** : en-tête d'une rangée (marque, ☰ « Menu », « Se connecter »); les rubriques se replient dans un panneau
  de divulgation (`aria-expanded`, `aria-controls`) qui suit le bouton dans l'ordre de tabulation et se referme au
  choix d'une rubrique; accroche avant l'aperçu décoratif; appels à l'action pleine largeur; plus d'encadrement.

## Conséquences

- **Positives** : 56 px d'en-tête au lieu de 215; aucun défilement latéral ni recouvrement à 360 px; le menu ne
  laisse plus atteindre la page derrière au clavier ni au lecteur d'écran (le défaut relevé par USWDS #3527).
- **Négatives** : les libellés visuels des icônes ne sont plus lus que par les technologies d'assistance; la
  vérification passe donc par le nom accessible, dans les essais. La rangée de puces défilante masque ses dernières
  puces jusqu'au défilement (l'amorce de la puce coupée sert d'indice).
- **Validation** : largeurs 360 × 800 et 800 × 360 ajoutées aux contrôles de bout en bout (débordement, recouvrement,
  cibles, axe-core), tiroir ouvert et fermé.
