# ADR-0200 — Modernisation du design de l'interface web : par les jetons, sans changer la marque ni le contraste calculé

- **Statut** : Accepté — intégré
- **Date** : 2026-12-08
- **Exigences** : WCAG 2.2 AA / SGQRI 008 3.0 (1.4.3, 1.4.11, 2.4.7, 2.4.11); ergonomie générale
- **S'appuie sur** : `styles/jetons.css` (jetons `--ts-*`), ADR-0146 (espacements et focus), ADR-0195 (téléphone)

## Contexte et problème

L'interface était propre, mais elle paraissait datée : angles serrés (4 à 12 px), ombres franches, en-tête et rail
lourds, filets sous chaque en-tête de carte, badges rectangulaires. Le rail de navigation s'arrêtait sous sa dernière
rubrique, et laissait un vide sous lui sur les écrans courts. Il fallait moderniser la présentation et les couleurs
sans réécrire les ~250 écrans, et sans perdre les contrastes vérifiés.

## Options envisagées

1. **Une bibliothèque de composants** (Material, PrimeNG…) : réécriture de chaque écran et de leurs essais, perte du
   contrôle des contrastes et des cibles déjà vérifiés.
2. **Une nouvelle teinte d'accent** : diverge de l'application mobile et de ses icônes (`#0d6270`), qui partagent la
   marque VINA Télésoin.
3. **Par les jetons et les classes partagées, marque conservée** (retenue).

## Décision

- **Marque conservée** : l'accent `#0d6270` reste celui du web et du mobile. Une teinte vive `--ts-accent-vif`
  (`#1aa3b8`) s'y ajoute, **décorative seulement** : dégradé du sigle (`--ts-degrade-marque`) et halo du haut de page
  (`--ts-halo`). Elle ne porte jamais de texte et ne sert jamais de limite de composant.
- **Neutres plus froids et plus doux** (fond `#f3f6f9`, bordure `#dbe3ea`; thème sombre `#0c151b` / `#131f27`).
  Le contour des contrôles passe à `#718391` pour tenir 3:1 sur la surface de survol plus foncée.
- **Formes** : angles de 6, 10 et 16 px (badges en pastille); ombres en deux couches, diffuses; cartes et panneaux
  au niveau 2.
- **Composants partagés** : en-tête de carte sans filet, le titre et l'espace suffisent; champs avec un anneau doux
  au focus, qui s'ajoute à l'anneau de focus existant; avis à bord arrondi; cadre de tableau sur surface; titre de
  page plus grand et plus serré.
- **Coquille** : en-tête sans ombre, sur un filet; rail haut d'au moins la fenêtre, toujours collé; rubrique courante
  en gras sur fond d'accent doux, avec son filet; destination active sur fond atténué, soulignée.
- **Typographie** : Inter si le poste l'a, sinon la police du système. **Aucune police téléchargée** : pas de tiers,
  et rien qui manque hors ligne.
- **Contraste calculé, jamais jugé à l'œil.** Toutes les paires texte/surface tiennent 4,5:1 dans les deux thèmes, les
  contours 3:1, y compris au plus fort du halo (5,1:1 en clair, 7,5:1 en sombre).

## Conséquences

- Tous les écrans changent d'apparence d'un coup, sans changement de balisage. Les suites `mise-en-page`,
  `espacements-et-focus` et axe-core, menées dans les deux thèmes, en sont la vérification.
- Un écran qui code encore une couleur ou un rayon en dur ne suit pas : `verifier-jetons` refuse un jeton non défini,
  mais pas une valeur littérale. À corriger écran par écran quand on le croise.
- La teinte vive ne doit jamais servir de couleur de texte ni de limite de composant. Si un besoin apparaît, il faut un
  nouveau jeton calculé.
