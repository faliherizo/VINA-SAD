import { appendFileSync } from 'node:fs';

import AxeBuilder from '@axe-core/playwright';
import { Page, expect } from '@playwright/test';

import exceptions from '../donnees/exceptions-d-espacement.json' with { type: 'json' };

/**
 * Contrôles visuels que ni axe-core ni les contrôles de recouvrement ne voient (ADR-0146).
 *
 * <p>Tous portent sur <strong>chaque élément visible</strong> de la page, jamais sur une liste de
 * sélecteurs propre à un écran : un écran ajouté demain hérite des mêmes règles sans que personne
 * n'ait à les lui déclarer.
 *
 * <ul>
 *   <li><strong>éléments collés</strong> — deux contrôles voisins à moins de 8 px; un bouton collé à
 *       un libellé, à un titre ou au bord de sa boîte. Ce n'est pas un recouvrement (les boîtes ne se
 *       croisent pas), et c'est pourtant ce que l'œil lit comme deux éléments qui se chevauchent;</li>
 *   <li><strong>espacement des petites cibles</strong> — WCAG 2.2, 2.5.8, exception d'espacement;</li>
 *   <li><strong>focus visible, contrasté, non rogné, non masqué</strong> — 2.4.7, 2.4.11, 1.4.11;</li>
 *   <li><strong>contraste des limites</strong> des champs et des boutons — 1.4.11, calculé;</li>
 *   <li><strong>texte espacé</strong> — 1.4.12 : rien ne déborde, ne se recouvre ni n'est rogné.</li>
 * </ul>
 *
 * <p>Le code mesuré dans la page y est installé une fois par contrôle ({@link installer}) : il ne
 * peut pas fermer sur des fonctions de ce module, Playwright ne transmet que le texte de la fonction.
 */

/** Écart minimal entre deux contrôles voisins, et entre un bouton et ce qui l'entoure. */
export const ECART_MINIMAL = 8;

/** Contraste minimal d'une limite de composant et d'un indicateur de focus (1.4.11). */
export const CONTRASTE_MINIMAL_DES_LIMITES = 3;

/** Groupes segmentés voulus : leurs contrôles se touchent à dessein (voir le fichier JSON). */
const GROUPES_SEGMENTES: readonly string[] = exceptions.groupesSegmentes.map((exception) => {
  if (!exception.justification || exception.justification.trim().length < 20) {
    throw new Error(`Exception d'espacement sans justification : ${exception.groupe}`);
  }
  return exception.groupe;
});

/** Feuille de style imposée par le critère 1.4.12 (espacement du texte). */
export const ESPACEMENT_DU_TEXTE_1_4_12 = `
  *, *::before, *::after {
    line-height: 1.5 !important;
    letter-spacing: 0.12em !important;
    word-spacing: 0.16em !important;
  }
  p { margin-bottom: 2em !important; }
`;

declare global {
  interface Window {
    __tsMesures?: ReturnType<typeof outilsDeMesure>;
  }
}

/**
 * Les mesures exécutées dans la page.
 *
 * <p>Cette fonction est sérialisée telle quelle par Playwright : elle ne référence rien hors
 * d'elle-même.
 */
function outilsDeMesure(groupesSegmentes: readonly string[]) {
  type Rgba = { r: number; g: number; b: number; a: number };
  type Boite = { left: number; right: number; top: number; bottom: number };

  const SELECTEUR_CIBLES = [
    'button',
    'a[href]',
    'input:not([type="hidden"])',
    'select',
    'textarea',
    'summary',
    '[role="button"]',
    '[role="tab"]',
    '[role="menuitem"]',
    '[role="checkbox"]',
    '[role="switch"]',
    '[role="link"]',
    '[tabindex]:not([tabindex="-1"])',
  ].join(', ');

  const style = (element: Element) => getComputedStyle(element);

  const estVisible = (element: Element): boolean => {
    const boite = element.getBoundingClientRect();
    if (boite.width < 1 || boite.height < 1) return false;
    if (element.closest('.ts-lecteur-ecran, svg, [aria-hidden="true"]')) return false;
    for (let courant: Element | null = element; courant; courant = courant.parentElement) {
      const s = style(courant);
      if (s.visibility === 'hidden' || s.opacity === '0' || s.display === 'none') return false;
    }
    return true;
  };

  /* Un lien inséré dans une phrase suit la ligne du texte : il relève de l'exception « en ligne »
     de 2.5.8, et il n'est pas un contrôle posé à côté d'un autre. */
  const estEnLigne = (element: Element) => style(element).display === 'inline';

  /**
   * La part réellement peinte d'un élément : sa boîte, rognée par chaque ancêtre qui masque ce qui le
   * déborde (cadre défilant). Un contrôle sorti d'une liste qui défile garde sa géométrie très au-delà
   * de ce qui se voit — sous la barre d'onglets du mobile, par exemple — et n'y touche rien.
   */
  const rognees = new Map<Element, DOMRect | null>();
  const partVisible = (element: Element): DOMRect | null => {
    if (rognees.has(element)) return rognees.get(element) ?? null;
    let visible: DOMRect | null = element.getBoundingClientRect();
    for (let courant = element.parentElement; courant && visible; courant = courant.parentElement) {
      if (courant.matches(':modal, :popover-open')) break;
      const s = style(courant);
      if (s.overflowX === 'visible' && s.overflowY === 'visible' && !s.contain.includes('paint')) continue;
      const cadre = courant.getBoundingClientRect();
      const gauche = Math.max(visible.left, cadre.left);
      const droite = Math.min(visible.right, cadre.right);
      const haut = Math.max(visible.top, cadre.top);
      const bas = Math.min(visible.bottom, cadre.bottom);
      visible = droite - gauche < 1 || bas - haut < 1 ? null : new DOMRect(gauche, haut, droite - gauche, bas - haut);
    }
    rognees.set(element, visible);
    return visible;
  };

  const cibles = (): Element[] =>
    [...document.querySelectorAll(SELECTEUR_CIBLES)].filter(
      (element) => estVisible(element) && !estEnLigne(element) && partVisible(element) !== null,
    );

  const estBouton = (element: Element) =>
    element.matches(
      'button, input[type="button"], input[type="submit"], input[type="reset"], [role="button"], a.ts-bouton',
    );

  /**
   * Couche de rendu : la plus proche couche posée par-dessus la page — fixe (dialogue, pile d'avis)
   * ou positionnée avec un ordre d'empilement (menu déroulant) —, sinon la page. Un menu ouvert
   * recouvre à dessein le contenu qu'il survole : ses entrées ne se comparent qu'entre elles.
   */
  const couches = new Map<Element, Element | null>();
  const couche = (element: Element): Element | null => {
    const connue = couches.get(element);
    if (connue !== undefined) return connue;
    let trouvee: Element | null = null;
    for (let courant: Element | null = element; courant; courant = courant.parentElement) {
      const s = style(courant);
      /*
       * Un en-tête collé (« sticky ») est aussi une couche : dès qu'on défile, il passe par-dessus
       * le contenu, à dessein. Son écart avec le contenu, page en haut, est tenu par la marge du
       * contenu, non par lui.
       */
      if (s.position === 'fixed' || s.position === 'sticky') { trouvee = courant; break; }
      if (s.position === 'absolute' && s.zIndex !== 'auto') { trouvee = courant; break; }
    }
    couches.set(element, trouvee);
    return trouvee;
  };

  const nommer = (element: Element) => {
    const classes =
      typeof element.className === 'string' && element.className.trim()
        ? '.' + element.className.trim().split(/\s+/).slice(0, 2).join('.')
        : '';
    const texte = (element.getAttribute('aria-label') ?? element.textContent ?? '')
      .trim()
      .replace(/\s+/g, ' ')
      .slice(0, 24);
    return `${element.tagName.toLowerCase()}${classes}${texte ? ` « ${texte} »` : ''}`;
  };

  const memeGroupeSegmente = (a: Element, b: Element) =>
    groupesSegmentes.some((groupe) => {
      const conteneur = a.closest(groupe);
      return conteneur !== null && conteneur === b.closest(groupe);
    });

  /* ------------------------------------------------------------------ couleurs */

  const lireCouleur = (texte: string): Rgba | null => {
    const trouve = texte.match(/rgba?\(([^)]+)\)/);
    if (!trouve) return null;
    const parts = trouve[1]
      .split(/[\s,/]+/)
      .filter(Boolean)
      .map((partie) => (partie.endsWith('%') ? Number.parseFloat(partie) / 100 : Number.parseFloat(partie)));
    return { r: parts[0], g: parts[1], b: parts[2], a: parts.length > 3 ? parts[3] : 1 };
  };

  const superposer = (dessus: Rgba, dessous: Rgba): Rgba => ({
    r: dessus.r * dessus.a + dessous.r * (1 - dessus.a),
    g: dessus.g * dessus.a + dessous.g * (1 - dessus.a),
    b: dessus.b * dessus.a + dessous.b * (1 - dessus.a),
    a: 1,
  });

  /** Fond réellement peint derrière un élément : les couches semi-transparentes sont composées. */
  const fonds = new Map<Element | null, Rgba>();
  const fondEffectif = (element: Element | null): Rgba => {
    const connu = fonds.get(element);
    if (connu) return connu;
    const resultat = composerLeFond(element);
    fonds.set(element, resultat);
    return resultat;
  };
  const composerLeFond = (element: Element | null): Rgba => {
    const couches: Rgba[] = [];
    for (let courant = element; courant; courant = courant.parentElement) {
      const couleur = lireCouleur(style(courant).backgroundColor);
      if (couleur && couleur.a > 0) {
        couches.push(couleur);
        if (couleur.a >= 1) break;
      }
    }
    return couches.reverse().reduce((dessous, dessus) => superposer(dessus, dessous), {
      r: 255,
      g: 255,
      b: 255,
      a: 1,
    } as Rgba);
  };

  const luminance = (couleur: Rgba) => {
    const canal = (valeur: number) => {
      const v = valeur / 255;
      return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4;
    };
    return 0.2126 * canal(couleur.r) + 0.7152 * canal(couleur.g) + 0.0722 * canal(couleur.b);
  };

  const contraste = (a: Rgba, b: Rgba) => {
    const [clair, fonce] = [luminance(a), luminance(b)].sort((x, y) => y - x);
    return (clair + 0.05) / (fonce + 0.05);
  };

  /* ------------------------------------------------------------------ géométrie */

  const bordures = (element: Element) => {
    const s = style(element);
    return ['Top', 'Right', 'Bottom', 'Left'].map((cote) => ({
      largeur: Number.parseFloat(s.getPropertyValue(`border-${cote.toLowerCase()}-width`)) || 0,
      couleur: lireCouleur(s.getPropertyValue(`border-${cote.toLowerCase()}-color`)),
    }));
  };

  const aUneLimiteVisible = (element: Element) => {
    const s = style(element);
    const fond = lireCouleur(s.backgroundColor);
    const fondDistinct =
      fond !== null && fond.a > 0 && contraste(fondEffectif(element), fondEffectif(element.parentElement)) > 1.01;
    const bordureVisible = bordures(element).some((b) => b.largeur >= 1 && b.couleur !== null && b.couleur.a > 0);
    return fondDistinct || bordureVisible;
  };

  /**
   * La boîte que l'œil voit : la boîte de bordure si le contrôle a une limite (fond ou trait), sinon
   * celle de son contenu — un bouton « discret » sans fond ni trait n'est vu que par son texte.
   */
  const boitesVues = new Map<Element, Boite>();
  const boiteVue = (element: Element): Boite => {
    const connue = boitesVues.get(element);
    if (connue) return connue;
    const resultat = mesurerLaBoiteVue(element);
    boitesVues.set(element, resultat);
    return resultat;
  };
  const mesurerLaBoiteVue = (element: Element): Boite => {
    const boite = element.getBoundingClientRect();
    if (aUneLimiteVisible(element)) return boite;
    const s = style(element);
    const retrait = (propriete: string) => Number.parseFloat(s.getPropertyValue(propriete)) || 0;
    return {
      left: boite.left + retrait('padding-left') + retrait('border-left-width'),
      right: boite.right - retrait('padding-right') - retrait('border-right-width'),
      top: boite.top + retrait('padding-top') + retrait('border-top-width'),
      bottom: boite.bottom - retrait('padding-bottom') - retrait('border-bottom-width'),
    };
  };

  /** Étendue du texte d'un élément, et non de sa boîte (un titre en bloc occupe toute la ligne). */
  const boiteDuTexte = (element: Element): Boite | null => {
    const plage = document.createRange();
    plage.selectNodeContents(element);
    const boite = plage.getBoundingClientRect();
    return boite.width < 1 || boite.height < 1 ? null : boite;
  };

  /** Écart horizontal et vertical entre deux boîtes; négatif quand leurs projections se croisent. */
  const ecarts = (a: Boite, b: Boite) => ({
    horizontal: Math.max(a.left, b.left) - Math.min(a.right, b.right),
    vertical: Math.max(a.top, b.top) - Math.min(a.bottom, b.bottom),
  });

  /** Deux boîtes voisines, côte à côte ou l'une sous l'autre, à moins de « seuil » px. */
  const tropProches = (a: Boite, b: Boite, seuil: number): number | null => {
    const { horizontal, vertical } = ecarts(a, b);
    // Tolérance d'un demi-pixel : les arrondis de rendu ne sont pas un défaut d'espacement.
    if (vertical < 0 && horizontal < seuil - 0.5) return Math.max(0, horizontal);
    if (horizontal < 0 && vertical < seuil - 0.5) return Math.max(0, vertical);
    return null;
  };

  const imbriques = (a: Element, b: Element) => a.contains(b) || b.contains(a);

  /* ------------------------------------------------------------------ règles */

  /** Deux contrôles voisins dont les boîtes se touchent ou sont à moins de « seuil » px. */
  const controlesColles = (seuil: number): string[] => {
    const elements = cibles();
    const rectangles = elements.map((element) => partVisible(element) as DOMRect);
    const trouves: string[] = [];
    for (let i = 0; i < elements.length; i++) {
      for (let j = i + 1; j < elements.length; j++) {
        const [a, b] = [elements[i], elements[j]];
        // Les boîtes d'abord : la comparaison est quadratique, les calculs de style ne le sont pas.
        if (tropProches(rectangles[i], rectangles[j], seuil) === null) continue;
        if (imbriques(a, b) || couche(a) !== couche(b) || memeGroupeSegmente(a, b)) continue;
        // Un contrôle et son libellé englobant (case à cocher dans son label) ne font qu'un.
        if (a.closest('label') !== null && a.closest('label') === b.closest('label')) continue;
        const ecart = tropProches(rectangles[i], rectangles[j], seuil);
        if (ecart !== null) {
          trouves.push(`${nommer(a)} ↔ ${nommer(b)} (écart ${Math.round(ecart)} px)`);
        }
      }
    }
    return [...new Set(trouves)];
  };

  /*
   * Un bouton collé au contenu voisin : paragraphe, élément de liste, cellule, légende de tableau, message d'état,
   * carte, tableau ou image. Le texte est mesuré par l'étendue de ses caractères, non par sa boîte : un bloc vide
   * ou une marge intérieure ne cachent pas un bouton posé contre les mots. Le cas d'origine : « Actualiser », à
   * « /interpretations », posé sans écart au-dessus de la file des lectures.
   */
  const CONTENU_TEXTUEL = 'p, li, dd, dt, td, th, caption, blockquote, pre, [role="status"], [role="alert"]';
  const CONTENU_EN_BOITE = 'table, article, .ts-carte, img, figure';
  const boutonsCollesAuContenu = (seuil: number): string[] => {
    const boutons = cibles().filter(estBouton);
    const contenus = [
      ...[...document.querySelectorAll(CONTENU_TEXTUEL)].map((element) => ({ element, etendue: boiteDuTexte(element) })),
      ...[...document.querySelectorAll(CONTENU_EN_BOITE)].map((element) => ({ element, etendue: partVisible(element) })),
    ]
      // Le texte réservé aux lecteurs d'écran (en-tête d'un tableau devenu cartes sur téléphone) n'est pas vu :
      // un bouton n'y touche rien.
      .filter(({ element, etendue }) => etendue !== null && estVisible(element) && !estReserveAuxLecteursDEcran(element));
    const trouves: string[] = [];
    for (const bouton of boutons) {
      for (const { element: contenu, etendue } of contenus) {
        const ecart = tropProches(boiteVue(bouton), etendue!, seuil);
        if (ecart === null || imbriques(bouton, contenu) || couche(bouton) !== couche(contenu)) continue;
        trouves.push(`${nommer(bouton)} ↔ ${nommer(contenu)} (écart ${Math.round(ecart)} px)`);
      }
    }
    return [...new Set(trouves)];
  };

  /** Un bouton collé à un libellé, à un titre ou à une légende. */
  const boutonsCollesAuTexte = (seuil: number): string[] => {
    const boutons = cibles().filter(estBouton);
    const textes = [...document.querySelectorAll('label, legend, h1, h2, h3, h4, h5, h6')]
      .filter(estVisible)
      .map((element) => ({ element, etendue: boiteDuTexte(element) }));
    const trouves: string[] = [];
    for (const bouton of boutons) {
      for (const { element: texte, etendue } of textes) {
        if (!etendue) continue;
        const ecart = tropProches(boiteVue(bouton), etendue, seuil);
        if (ecart === null || imbriques(bouton, texte) || couche(bouton) !== couche(texte)) continue;
        trouves.push(`${nommer(bouton)} ↔ ${nommer(texte)} (écart ${Math.round(ecart)} px)`);
      }
    }
    return [...new Set(trouves)];
  };

  /**
   * La boîte qui contient un élément : le plus proche ancêtre qui a un fond distinct de ce qui
   * l'entoure, ou un cadre sur ses quatre côtés. Une cellule de tableau n'en est pas une : son fond
   * ne change qu'au survol de la rangée.
   */
  const boiteEnglobante = (element: Element): Element | null => {
    for (let courant = element.parentElement; courant && courant !== document.body; courant = courant.parentElement) {
      if (courant.matches('td, th, tr, tbody, thead, table')) continue;
      const fond = lireCouleur(style(courant).backgroundColor);
      const fondDistinct =
        fond !== null &&
        fond.a > 0 &&
        contraste(fondEffectif(courant), fondEffectif(courant.parentElement)) > 1.01;
      const cadre = bordures(courant).every((b) => b.largeur >= 1 && b.couleur !== null && b.couleur.a > 0);
      if (fondDistinct || cadre) return courant;
    }
    return null;
  };

  /** Un bouton à moins de « seuil » px du bord intérieur de sa boîte. */
  const boutonsCollesAuBord = (seuil: number): string[] => {
    const trouves: string[] = [];
    for (const bouton of cibles().filter(estBouton)) {
      const boite = boiteEnglobante(bouton);
      if (!boite) continue;
      if (groupesSegmentes.some((groupe) => boite.matches(groupe))) continue;
      const cadre = boite.getBoundingClientRect();
      const [haut, droite, bas, gauche] = bordures(boite).map((b) => b.largeur);
      const vue = boiteVue(bouton);
      const marges = {
        gauche: vue.left - (cadre.left + gauche),
        droite: cadre.right - droite - vue.right,
        haut: vue.top - (cadre.top + haut),
        bas: cadre.bottom - bas - vue.bottom,
      };
      const collees = Object.entries(marges).filter(([, marge]) => marge >= -1 && marge < seuil - 0.5);
      if (collees.length > 0) {
        trouves.push(
          `${nommer(bouton)} dans ${nommer(boite).split(' « ')[0]} — ` +
            collees.map(([cote, marge]) => `${cote} ${Math.round(marge)} px`).join(', '),
        );
      }
    }
    return [...new Set(trouves)];
  };

  /**
   * WCAG 2.5.8, exception d'espacement : une cible plus petite que « diametre » px n'est conforme que
   * si le cercle de ce diamètre centré sur elle ne touche aucune autre cible ni le cercle d'une autre
   * petite cible.
   */
  const petitesCiblesTropProches = (diametre: number): string[] => {
    const elements = cibles();
    const rectangles = new Map(elements.map((element) => [element, partVisible(element) as DOMRect]));
    const rayon = diametre / 2;
    const centre = (element: Element) => {
      const b = rectangles.get(element) as DOMRect;
      return { x: b.left + b.width / 2, y: b.top + b.height / 2 };
    };
    // La taille est celle de la cible entière : la rognure d'un cadre défilant n'en fait pas une petite cible.
    const petite = (element: Element) => {
      const b = element.getBoundingClientRect();
      return b.width < diametre - 0.5 || b.height < diametre - 0.5;
    };
    const distanceAuRectangle = (point: { x: number; y: number }, boite: DOMRect) => {
      const dx = Math.max(boite.left - point.x, 0, point.x - boite.right);
      const dy = Math.max(boite.top - point.y, 0, point.y - boite.bottom);
      return Math.hypot(dx, dy);
    };
    const trouves: string[] = [];
    for (const cible of elements.filter(petite)) {
      const c = centre(cible);
      for (const autre of elements) {
        if (autre === cible || imbriques(cible, autre) || couche(cible) !== couche(autre)) continue;
        const touche =
          distanceAuRectangle(c, rectangles.get(autre) as DOMRect) < rayon - 0.5 ||
          (petite(autre) && Math.hypot(c.x - centre(autre).x, c.y - centre(autre).y) < diametre - 0.5);
        if (touche) {
          const b = cible.getBoundingClientRect();
          trouves.push(
            `${nommer(cible)} (${Math.round(b.width)} × ${Math.round(b.height)} px) trop près de ${nommer(autre)}`,
          );
        }
      }
    }
    return [...new Set(trouves)];
  };

  /**
   * Limites des champs et des boutons (1.4.11) : le trait ou le fond du contrôle se distingue à 3:1
   * de ce qui l'entoure. Un bouton sans fond ni trait (« discret ») n'a pas de limite à contraster :
   * son texte le désigne, et ce texte relève du contraste du texte (1.4.3, axe-core). Un contrôle
   * inactif est exempté par la norme.
   */
  const limitesPeuContrastees = (minimum: number): string[] => {
    const champs = cibles().filter(
      (element) =>
        element.matches('input, select, textarea') &&
        !element.matches('[type="checkbox"], [type="radio"], [type="range"], [type="color"], [type="file"], [role="switch"]'),
    );
    /*
     * Un bouton n'est retenu que s'il trace un trait : c'est alors ce trait qui le délimite, et il
     * doit se voir. Un simple fond pâle (bouton de menu, filtre) n'est qu'un ornement — le texte du
     * bouton le désigne, ce que la note de compréhension de 1.4.11 admet expressément.
     */
    const traceUnTrait = (element: Element) => {
      const fond = fondEffectif(element);
      return bordures(element).some(
        (b) => b.largeur >= 1 && b.couleur !== null && b.couleur.a > 0 && contraste(superposer(b.couleur, fond), fond) > 1.01,
      );
    };
    const boutons = cibles().filter((element) => estBouton(element) && traceUnTrait(element));
    const trouves: string[] = [];
    for (const controle of [...champs, ...boutons]) {
      if ((controle as HTMLButtonElement).disabled || controle.getAttribute('aria-disabled') === 'true') continue;
      const autour = fondEffectif(controle.parentElement);
      const fond = fondEffectif(controle);
      const contrasteDuFond = contraste(fond, autour);
      const contrasteDuTrait = Math.max(
        0,
        ...bordures(controle)
          .filter((b) => b.largeur >= 1 && b.couleur !== null && b.couleur.a > 0)
          .map((b) => contraste(superposer(b.couleur as Rgba, autour), autour)),
      );
      const meilleur = Math.max(contrasteDuFond, contrasteDuTrait);
      if (meilleur < minimum) {
        trouves.push(`${nommer(controle)} — limite à ${meilleur.toFixed(2)}:1`);
      }
    }
    return [...new Set(trouves)];
  };

  /**
   * Focus au clavier de chaque contrôle (2.4.7, 2.4.11, 1.4.11) : un anneau existe, il se distingue à
   * 3:1 du fond qui l'entoure, aucun ancêtre défilant ne le rogne, et aucune couche fixe ou collante
   * (en-tête, barre, pile d'avis) ne recouvre le contrôle.
   *
   * <p>Le focus est donné par programme après une première tabulation : le navigateur conserve alors
   * la modalité clavier, et « :focus-visible » s'applique exactement comme à la tabulation.
   */
  const focusDefaillants = (minimum: number): string[] => {
    const trouves: string[] = [];
    const focalisables = cibles().filter(
      (element) =>
        !(element as HTMLButtonElement).disabled &&
        element.getAttribute('tabindex') !== '-1' &&
        !element.closest('[inert]'),
    );
    for (const element of focalisables) {
      (element as HTMLElement).focus();
      if (document.activeElement !== element) continue;
      const s = style(element);
      const largeurDuTrait = Number.parseFloat(s.outlineWidth) || 0;
      const avecTrait = s.outlineStyle !== 'none' && largeurDuTrait >= 1;
      const avecOmbre = s.boxShadow !== 'none';
      if (!avecTrait && !avecOmbre) {
        trouves.push(`${nommer(element)} — aucun indicateur de focus`);
        continue;
      }
      const decalage = avecTrait ? Number.parseFloat(s.outlineOffset) || 0 : 0;
      const couleurDuTrait = avecTrait ? lireCouleur(s.outlineColor) : lireCouleur(s.boxShadow);
      const derriere = decalage >= 0 ? fondEffectif(element.parentElement) : fondEffectif(element);
      if (couleurDuTrait && s.outlineStyle !== 'auto') {
        const rapport = contraste(superposer(couleurDuTrait, derriere), derriere);
        if (rapport < minimum) {
          trouves.push(`${nommer(element)} — anneau de focus à ${rapport.toFixed(2)}:1`);
        }
      }

      const etendue = avecTrait ? Math.max(0, decalage + largeurDuTrait) : 2;
      const b = element.getBoundingClientRect();
      const anneau = {
        left: b.left - etendue,
        right: b.right + etendue,
        top: b.top - etendue,
        bottom: b.bottom + etendue,
      };
      for (let ancetre = element.parentElement; ancetre; ancetre = ancetre.parentElement) {
        if (ancetre === document.body || ancetre === document.documentElement) break;
        // Un dialogue modal vit dans la couche supérieure : ce qui l'englobe dans le document ne le rogne pas.
        if (ancetre.matches(':modal, :popover-open')) break;
        const sa = style(ancetre);
        const rogneX = sa.overflowX !== 'visible';
        const rogneY = sa.overflowY !== 'visible';
        if (!rogneX && !rogneY) continue;
        const cadre = ancetre.getBoundingClientRect();
        const [haut, droite, bas, gauche] = bordures(ancetre).map((x) => x.largeur);
        const depasse =
          (rogneX && (anneau.left < cadre.left + gauche - 0.5 || anneau.right > cadre.right - droite + 0.5)) ||
          (rogneY && (anneau.top < cadre.top + haut - 0.5 || anneau.bottom > cadre.bottom - bas + 0.5));
        if (depasse) {
          trouves.push(`${nommer(element)} — anneau de focus rogné par ${nommer(ancetre).split(' « ')[0]}`);
          break;
        }
      }

      const x = Math.min(Math.max(b.left + b.width / 2, 1), window.innerWidth - 1);
      const y = Math.min(Math.max(b.top + b.height / 2, 1), window.innerHeight - 1);
      const touche = document.elementFromPoint(x, y);
      if (touche && touche !== element && !element.contains(touche) && !touche.contains(element)) {
        for (let courant: Element | null = touche; courant; courant = courant.parentElement) {
          const position = style(courant).position;
          if ((position === 'fixed' || position === 'sticky') && !courant.contains(element)) {
            trouves.push(`${nommer(element)} — masqué au focus par ${nommer(courant).split(' « ')[0]}`);
            break;
          }
        }
      }
    }
    (document.activeElement as HTMLElement | null)?.blur();
    window.scrollTo(0, 0);
    return [...new Set(trouves)];
  };

  /*
   * Le motif « réservé aux lecteurs d'écran » (boîte d'un pixel, découpe nulle) : l'en-tête d'un tableau qui devient
   * des cartes sur téléphone, par exemple. Son texte n'est pas rogné, il n'est pas destiné à la vue — c'est le motif
   * de `.ts-lecteur-ecran`, que l'écran déclare parfois dans sa propre feuille, sous une requête de média.
   */
  const estReserveAuxLecteursDEcran = (element: Element): boolean => {
    for (let courant: Element | null = element; courant; courant = courant.parentElement) {
      const s = style(courant);
      const boite = courant.getBoundingClientRect();
      if (s.clip === 'rect(0px, 0px, 0px, 0px)' && boite.width <= 1 && boite.height <= 1) return true;
    }
    return false;
  };

  /** Texte rogné par un conteneur qui masque ce qui dépasse (1.4.12 : rien ne doit se perdre). */
  const texteRogne = (): string[] => {
    const trouves: string[] = [];
    for (const element of document.querySelectorAll('body *')) {
      if (!estVisible(element) || element.matches('input, select, textarea')) continue;
      if (estReserveAuxLecteursDEcran(element)) continue;
      const s = style(element);
      const masqueX = s.overflowX === 'hidden' || s.overflowX === 'clip';
      const masqueY = s.overflowY === 'hidden' || s.overflowY === 'clip';
      if (!masqueX && !masqueY) continue;
      if (!(element.textContent ?? '').trim()) continue;
      const depasse =
        (masqueX && element.scrollWidth > element.clientWidth + 1) ||
        (masqueY && element.scrollHeight > element.clientHeight + 1);
      if (depasse) {
        trouves.push(
          `${nommer(element)} — ${element.scrollWidth}×${element.scrollHeight} px de contenu pour ` +
            `${element.clientWidth}×${element.clientHeight} px visibles`,
        );
      }
    }
    return [...new Set(trouves)];
  };

  return {
    controlesColles,
    boutonsCollesAuTexte,
    boutonsCollesAuContenu,
    boutonsCollesAuBord,
    petitesCiblesTropProches,
    limitesPeuContrastees,
    focusDefaillants,
    texteRogne,
  };
}

/**
 * Constat d'une règle sur un écran : assertion douce (les autres règles de l'écran sont tout de même
 * mesurées, et le rapport les donne toutes), et, si « ESPACEMENTS_INVENTAIRE » nomme un fichier, une
 * ligne JSON par constat — c'est ce qui permet de compter les défauts par règle et par écran.
 */
function constater(regle: string, ecran: string, trouves: readonly string[]): void {
  const inventaire = process.env['ESPACEMENTS_INVENTAIRE'];
  if (inventaire) {
    appendFileSync(inventaire, JSON.stringify({ regle, ecran, nombre: trouves.length, trouves }) + '\n');
  }
  expect.soft(trouves, `${regle} sur « ${ecran} »`).toEqual([]);
}

async function installer(page: Page): Promise<void> {
  await page.evaluate(
    ({ source, groupes }) => {
      // eslint-disable-next-line no-new-func -- la fonction vient de ce module, sérialisée par Playwright.
      const fabrique = new Function(`return (${source})`)() as (g: readonly string[]) => Window['__tsMesures'];
      window.__tsMesures = fabrique(groupes);
    },
    { source: outilsDeMesure.toString(), groupes: GROUPES_SEGMENTES },
  );
  // Le pointeur posé sur un contrôle change son fond (survol) : on l'écarte de la page.
  await page.mouse.move(0, 0);
  await page.evaluate(() => {
    window.scrollTo(0, 0);
    /*
     * On mesure l'état atteint, non le chemin : sans cela, le lien d'évitement focalisé se mesurait
     * au premier instant de sa transition, encore hors de l'écran et sous l'en-tête.
     */
    if (!document.getElementById('ts-mesure-sans-transition')) {
      const feuille = document.createElement('style');
      feuille.id = 'ts-mesure-sans-transition';
      feuille.textContent = '*, *::before, *::after { transition: none !important; animation: none !important; }';
      document.head.append(feuille);
    }
  });
}

/**
 * Aucun contrôle collé : ni à son voisin, ni — pour un bouton — à un libellé, à un titre, au contenu voisin
 * (paragraphe, liste, tableau, carte) ou au bord de sa boîte. Seuil : {@link ECART_MINIMAL}.
 */
export async function verifierAucunElementColle(page: Page, ecran: string): Promise<void> {
  await installer(page);
  const resultat = await page.evaluate((seuil) => {
    const m = window.__tsMesures!;
    return {
      voisins: m.controlesColles(seuil),
      texte: m.boutonsCollesAuTexte(seuil),
      contenu: m.boutonsCollesAuContenu(seuil),
      bord: m.boutonsCollesAuBord(seuil),
    };
  }, ECART_MINIMAL);
  constater("Contrôles collés l'un à l'autre", ecran, resultat.voisins);
  constater('Boutons collés à un libellé ou à un titre', ecran, resultat.texte);
  constater('Boutons collés au contenu voisin', ecran, resultat.contenu);
  constater('Boutons collés au bord de leur boîte', ecran, resultat.bord);
}

/** WCAG 2.5.8 : toute cible sous le diamètre exigé dispose d'un cercle libre de ce diamètre. */
export async function verifierEspacementDesPetitesCibles(page: Page, ecran: string, diametre = 24): Promise<void> {
  await installer(page);
  const trouves = await page.evaluate((d) => window.__tsMesures!.petitesCiblesTropProches(d), diametre);
  constater(`Petites cibles sans cercle libre de ${diametre} px (2.5.8)`, ecran, trouves);
}

/** 1.4.11 : limites des champs et des boutons à 3:1 au moins, calculées. */
export async function verifierContrasteDesLimites(page: Page, ecran: string): Promise<void> {
  await installer(page);
  const trouves = await page.evaluate(
    (minimum) => window.__tsMesures!.limitesPeuContrastees(minimum),
    CONTRASTE_MINIMAL_DES_LIMITES,
  );
  constater('Limites de composants sous 3:1 (1.4.11)', ecran, trouves);
}

/** 2.4.7, 2.4.11, 1.4.11 : focus de chaque contrôle visible, contrasté, ni rogné ni masqué. */
export async function verifierFocusVisible(page: Page, ecran: string): Promise<void> {
  await installer(page);
  // Une tabulation réelle établit la modalité clavier que « :focus-visible » reconnaît.
  await page.keyboard.press('Tab');
  const trouves = await page.evaluate(
    (minimum) => window.__tsMesures!.focusDefaillants(minimum),
    CONTRASTE_MINIMAL_DES_LIMITES,
  );
  constater('Focus clavier défaillant (2.4.7, 2.4.11)', ecran, trouves);
}

/** Impose l'espacement de texte de 1.4.12 à la page courante. */
export async function imposerLEspacementDuTexte(page: Page): Promise<void> {
  await page.addStyleTag({ content: ESPACEMENT_DU_TEXTE_1_4_12 });
}

/** 1.4.12 : aucun texte rogné par un conteneur à débordement masqué. */
export async function verifierAucunTexteRogne(page: Page, ecran: string): Promise<void> {
  await installer(page);
  const trouves = await page.evaluate(() => window.__tsMesures!.texteRogne());
  constater('Texte rogné (1.4.12)', ecran, trouves);
}

/**
 * axe-core aux niveaux A et AA de la WCAG 2.0 à 2.2 — « wcag22aa » ajoute la taille des cibles.
 *
 * <p>Exécuté dans le thème courant : le contraste du texte du thème sombre n'était contrôlé nulle
 * part, toutes les suites s'exécutant dans le thème clair du navigateur.
 */
export async function verifierLAccessibiliteWcag22(page: Page, ecran: string): Promise<void> {
  const analyse = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze();
  const resume = analyse.violations.map(
    (violation) =>
      `${violation.id} — ${violation.help} ; ${violation.nodes.map((noeud) => noeud.target.join(' ')).join(', ')}`,
  );
  constater('Violations axe-core WCAG 2.2 AA', ecran, resume);
}
