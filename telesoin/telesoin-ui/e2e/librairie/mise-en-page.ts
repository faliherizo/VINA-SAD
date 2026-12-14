import { Locator, Page, expect } from '@playwright/test';

/**
 * Vérifications de mise en page, appliquées à chaque écran et à chaque largeur.
 *
 * <p>Ce qu'aucune capture d'écran ne dit et qu'aucun humain ne revérifie à chaque livraison :
 *
 * <ul>
 *   <li><strong>débordement horizontal</strong> — une page qui défile latéralement sur téléphone est
 *       une page cassée, même si elle paraît correcte sur un grand écran ;</li>
 *   <li><strong>chevauchement</strong> — deux éléments qui se recouvrent trahissent une largeur
 *       fixe, un dépassement de contenu ou un alignement mal contraint ;</li>
 *   <li><strong>alignement</strong> — des éléments d'une même rangée doivent partager un bord ;</li>
 *   <li><strong>cibles tactiles</strong> — jamais moins de 44 px de haut pour un contrôle.</li>
 * </ul>
 *
 * <p>Ces contrôles remplacent l'inspection visuelle par une assertion : ils échouent au moment où la
 * régression est introduite, et non trois écrans plus tard.
 */

/**
 * Largeurs de référence.
 *
 * <p>Quatre largeurs ne suffisaient pas. Un défaut s'était logé <strong>entre</strong> elles : les
 * menus déroulants sortaient de la fenêtre de 360 à 720 px, ce qui décalait la page entière et
 * faisait se croiser la barre de navigation et le bloc de droite. À 390 et à 768 px, tout allait
 * bien. On balaye donc aussi les largeurs intermédiaires, et on descend à 320 px — un iPhone SE
 * n'est pas une largeur exotique.
 */
export const LARGEURS = [
  { nom: 'petit téléphone', largeur: 320, hauteur: 720 },
  // Samsung Galaxy S21 (6,2–6,4 po) : la fenêtre CSS du téléphone du personnel (ADR-0195).
  { nom: 'S21', largeur: 360, hauteur: 800 },
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'grand téléphone', largeur: 430, hauteur: 932 },
  { nom: 'phablette', largeur: 600, hauteur: 900 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'tablette paysage', largeur: 1024, hauteur: 768 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

/**
 * Formats couchés (Devis 23.6, WCAG 1.3.4) : le téléphone tourné, à 390 px de haut seulement.
 *
 * <p>La tablette couchée (1024 × 768) figure déjà dans {@link LARGEURS}. Le téléphone couché n'y
 * est pas mêlé : sa largeur de 844 px tomberait entre la tablette et le portable, et chaque suite
 * qui balaye {@link LARGEURS} s'en trouverait allongée sans rien dire de plus. Les contrôles de
 * mise en page, eux, l'ajoutent explicitement.
 */
export const FORMATS_EN_PAYSAGE = [
  { nom: 'téléphone paysage', largeur: 844, hauteur: 390 },
  { nom: 'S21 paysage', largeur: 800, hauteur: 360 },
] as const;

/** Les largeurs de référence, plus les formats couchés qui n'y figurent pas encore. */
export const LARGEURS_ET_PAYSAGES = [...LARGEURS, ...FORMATS_EN_PAYSAGE] as const;

/**
 * Aucun texte n'en recouvre un autre, où qu'ils se trouvent dans l'arbre.
 *
 * <p>Complète {@link verifierAucunRecouvrementGeneral}, qui ne compare que des <strong>frères</strong>.
 * C'est son angle mort, et il est large : deux textes issus de branches différentes peuvent se
 * superposer sans qu'aucune comparaison entre enfants d'un même parent ne s'en aperçoive. Un
 * élément positionné en absolu par-dessus le contenu d'un cousin en est le cas le plus courant, et
 * précisément celui qu'on ne voit qu'à l'écran.
 *
 * <p>Le contrôle porte sur les <strong>feuilles porteuses de texte</strong>, non sur tous les
 * éléments : c'est là que la superposition fait du mal — un mot illisible sous un autre — alors que
 * deux conteneurs qui se chevauchent sans texte ne se remarquent pas et sont souvent voulus.
 */
export async function verifierAucunTexteRecouvert(page: Page, ecran: string): Promise<void> {
  await page.evaluate(() => window.scrollTo(0, 0));

  const collisions = await page.evaluate(() => {
    const visible = (element: Element) => {
      const boite = element.getBoundingClientRect();
      const style = getComputedStyle(element);
      return (
        boite.width > 1 &&
        boite.height > 1 &&
        style.visibility !== 'hidden' &&
        style.opacity !== '0' &&
        !element.closest('svg') &&
        /*
         * Le contenu réservé aux lecteurs d'écran n'est pas peint.
         *
         * Il est tiré hors du champ visible par « clip » tout en gardant une géométrie de mise en
         * page — c'est le procédé même. Le tableau accessible qui double chaque graphique de
         * tendance en est fait, et onze scénarios l'ont signalé comme recouvrant la moitié de la
         * page. Il ne recouvre rien : personne ne le voit.
         */
        !element.closest('.ts-lecteur-ecran') &&
        // Une couche flottante recouvre la page à dessein ; ce qu'il faut d'elle est vérifié
        // ailleurs — qu'elle s'efface seule et ne capte pas les clics de ce qu'elle survole.
        style.position !== 'fixed'
      );
    };
    const flottant = (element: Element) => {
      for (let courant: Element | null = element; courant; courant = courant.parentElement) {
        if (getComputedStyle(courant).position === 'fixed') return true;
      }
      return false;
    };
    const nommer = (element: Element) => {
      const classes =
        typeof element.className === 'string' && element.className.trim()
          ? '.' + element.className.trim().split(/\s+/).slice(0, 2).join('.')
          : '';
      const texte = (element.textContent ?? '').trim().slice(0, 24);
      return `${element.tagName.toLowerCase()}${classes} « ${texte} »`;
    };

    const feuilles = [...document.querySelectorAll('body *')].filter(
      (element) =>
        visible(element) &&
        !flottant(element) &&
        element.children.length === 0 &&
        (element.textContent ?? '').trim().length > 0,
    );

    /*
     * Rectangles ligne par ligne, jamais le rectangle englobant.
     *
     * Un élément en ligne qui se replie sur deux lignes a un rectangle englobant qui couvre tout
     * l'espace entre les deux — y compris ce qui se trouve à droite de la première ligne et à
     * gauche de la seconde. Comparer ces rectangles-là fait voir des superpositions partout dès
     * qu'un fil d'Ariane se replie sur téléphone, et ces superpositions n'existent pas.
     *
     * La première version de ce contrôle employait le rectangle englobant, et a signalé quatre
     * écrans « cassés » qui ne l'étaient pas. Le contrôle voisin utilisait déjà « getClientRects »
     * pour cette raison exacte ; j'ai réintroduit le défaut qu'il avait corrigé.
     */
    /*
     * Ce qu'un conteneur défilant masque ne recouvre rien.
     *
     * Une cellule sortie du cadre d'un tableau à défilement horizontal garde sa géométrie de mise
     * en page, très au-delà de ce qui est peint. Comparée à un titre situé plus bas dans la page,
     * elle paraît le recouvrir — alors qu'elle est simplement rognée. Douze scénarios ont ainsi
     * signalé des superpositions qui n'existent pas.
     *
     * On ne retient donc de chaque ligne que sa part réellement visible : l'intersection avec le
     * cadre de chaque ancêtre qui rogne. Vide, l'élément n'est pas peint et sort de la comparaison.
     */
    const rogner = (element: Element, rect: DOMRect): DOMRect | null => {
      let visible = rect;
      for (let courant = element.parentElement; courant; courant = courant.parentElement) {
        const style = getComputedStyle(courant);
        const rogne = style.overflow !== 'visible' || style.contain.includes('paint');
        if (!rogne) continue;

        const cadre = courant.getBoundingClientRect();
        const gauche = Math.max(visible.left, cadre.left);
        const droite = Math.min(visible.right, cadre.right);
        const haut = Math.max(visible.top, cadre.top);
        const bas = Math.min(visible.bottom, cadre.bottom);
        if (droite - gauche <= 1 || bas - haut <= 1) return null;
        visible = new DOMRect(gauche, haut, droite - gauche, bas - haut);
      }
      return visible;
    };

    const lignes = (element: Element) =>
      [...element.getClientRects()]
        .filter((rect) => rect.width > 1 && rect.height > 1)
        .map((rect) => rogner(element, rect))
        .filter((rect): rect is DOMRect => rect !== null);

    const trouvees: string[] = [];
    for (let premier = 0; premier < feuilles.length; premier++) {
      for (let second = premier + 1; second < feuilles.length; second++) {
        let croise = false;
        for (const a of lignes(feuilles[premier])) {
          for (const b of lignes(feuilles[second])) {
            const horizontal = Math.min(a.right, b.right) - Math.max(a.left, b.left);
            const vertical = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
            if (horizontal > 1 && vertical > 1) {
              croise = true;
              break;
            }
          }
          if (croise) break;
        }
        if (croise) {
          trouvees.push(`${nommer(feuilles[premier])} ↔ ${nommer(feuilles[second])}`);
        }
      }
    }
    return [...new Set(trouvees)].slice(0, 8);
  });

  expect(collisions, `Textes superposés sur « ${ecran} »`).toEqual([]);
}

/**
 * Aucun élément ne recouvre son voisin, sur toute la page.
 *
 * <p>Complète {@link verifierAucuneCollision}, qui ne regarde que les conteneurs déclarés écran par
 * écran : la barre de navigation et le bloc de droite n'appartenaient à aucun d'eux, et rien ne
 * vérifiait donc qu'ils ne se croisaient pas.
 *
 * <p>La comparaison porte sur les <strong>boîtes de ligne</strong>, non sur la boîte englobante :
 * pour un élément en ligne réparti sur plusieurs lignes, celle-ci rend l'union des lignes, laquelle
 * recouvre nécessairement le mot qui le suit sur la dernière. Comparer les unions faisait crier au
 * chevauchement à chaque retour à la ligne — un détecteur qui hurle en permanence n'est plus lu.
 */
export async function verifierAucunRecouvrementGeneral(page: Page, ecran: string): Promise<void> {
  // L'en-tête « sticky » recouvre le contenu dès qu'on a défilé : c'est sa raison d'être, non un
  // défaut. On mesure donc en haut de page.
  await page.evaluate(() => window.scrollTo(0, 0));

  const collisions = await page.evaluate(() => {
    const visible = (element: Element) => {
      const boite = element.getBoundingClientRect();
      const style = getComputedStyle(element);
      return (
        boite.width > 1 &&
        boite.height > 1 &&
        style.visibility !== 'hidden' &&
        style.opacity !== '0' &&
        /*
         * Deux exclusions, et deux seulement.
         *
         * L'intérieur d'un SVG n'est pas de la mise en page HTML : les barres d'un histogramme se
         * touchent par construction, et les faire « ne pas se recouvrir » n'aurait aucun sens.
         *
         * Une couche flottante — la pile d'avis, en bas à droite — recouvre la page : c'est sa
         * raison d'être. Ce qu'il faut d'elle est vérifié ailleurs, et c'est autre chose : qu'elle
         * s'efface d'elle-même et qu'elle ne capte pas les clics destinés à ce qu'elle survole.
         */
        !element.closest('svg') &&
        style.position !== 'fixed'
      );
    };
    const nommer = (element: Element) => {
      const classes =
        typeof element.className === 'string' && element.className.trim()
          ? '.' + element.className.trim().split(/\s+/).slice(0, 2).join('.')
          : '';
      return `${element.tagName.toLowerCase()}${classes}`;
    };
    const lignes = (element: Element) =>
      Array.from(element.getClientRects()).filter((rect) => rect.width > 1 && rect.height > 1);

    /*
     * Une couche flottante est exclue de la page, non d'elle-même.
     *
     * La règle d'origine écartait tout ce qui descend d'un élément « fixed ». C'était juste pour la
     * comparaison avec la page — une pile d'avis la recouvre à dessein — et faux pour l'intérieur
     * de cette couche : rien n'y était vérifié. L'écart est resté sans conséquence tant que les
     * couches flottantes ne contenaient que des avis d'une ligne ; il en aurait eu treize le jour
     * où les formulaires ont déménagé dans des dialogues modaux, qui sont « fixed » eux aussi.
     *
     * La distinction se fait donc plus bas : « visible » écarte l'élément flottant lui-même de
     * toute comparaison avec ses frères de page, tandis que ses enfants, eux, se comparent entre
     * eux comme n'importe quels autres.
     */
    const parents = new Set<Element>();
    document.querySelectorAll('body *').forEach((element) => {
      if (element.parentElement && !element.closest('svg')) {
        parents.add(element.parentElement);
      }
    });

    /*
     * L'interrupteur de React Native Web est un seul contrôle fait de trois couches empilées à
     * dessein : le rail, le curseur qui glisse dessus, et la case à cocher native, transparente,
     * étendue sur le tout pour recevoir le toucher et porter le rôle « switch ». Leurs boîtes se
     * superposent par construction, comme les barres d'un SVG. L'interrupteur lui-même reste
     * comparé à ses voisins : seul son intérieur est écarté.
     */
    const estUnInterrupteur = (parent: Element) =>
      Array.from(parent.children).some((enfant) => enfant.matches('input[role="switch"]'));

    const trouvees: string[] = [];
    for (const parent of parents) {
      if (estUnInterrupteur(parent)) {
        continue;
      }
      const freres = Array.from(parent.children).filter(visible);
      for (let premier = 0; premier < freres.length; premier++) {
        for (let second = premier + 1; second < freres.length; second++) {
          let croise = false;
          for (const a of lignes(freres[premier])) {
            for (const b of lignes(freres[second])) {
              const horizontal = Math.min(a.right, b.right) - Math.max(a.left, b.left);
              const vertical = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
              if (horizontal > 1 && vertical > 1) {
                croise = true;
                break;
              }
            }
            if (croise) {
              break;
            }
          }
          if (croise) {
            trouvees.push(`${nommer(freres[premier])} ↔ ${nommer(freres[second])}`);
          }
        }
      }
    }
    return [...new Set(trouvees)].slice(0, 8);
  });

  expect(collisions, `Éléments qui se recouvrent sur « ${ecran} »`).toEqual([]);
}

/**
 * Déploie tous les menus de la barre de navigation.
 *
 * <p>C'est l'état où les défauts se logent : un panneau replié ne peut rien recouvrir, et c'est
 * précisément pourquoi les vérifications qui ne testaient que l'état replié ne voyaient rien.
 */
export async function deployerLesMenus(page: Page): Promise<void> {
  const groupes = page
    .getByRole('navigation', { name: 'Navigation principale' })
    .getByRole('button', { expanded: false });
  const combien = await groupes.count();
  for (let rang = 0; rang < combien; rang++) {
    // Un groupe peut disparaître entre le comptage et le clic selon l'habilitation : on n'échoue
    // pas là-dessus, on cherche des chevauchements.
    await groupes.nth(rang).click({ timeout: 1500 }).catch(() => undefined);
  }
}

/** Aucun défilement horizontal : le contenu tient dans la fenêtre. */
export async function verifierAucunDebordement(page: Page, ecran: string): Promise<void> {
  const debordement = await page.evaluate(() => ({
    contenu: document.documentElement.scrollWidth,
    fenetre: document.documentElement.clientWidth,
    coupables: Array.from(document.querySelectorAll('body *'))
      .filter((element) => {
        const boite = element.getBoundingClientRect();
        return boite.width > 0 && boite.right > document.documentElement.clientWidth + 1;
      })
      .slice(0, 5)
      .map((element) => `${element.tagName.toLowerCase()}.${element.className || '(sans classe)'}`),
  }));

  expect(
    debordement.contenu,
    `Débordement horizontal sur « ${ecran} » : ${debordement.contenu} px de contenu pour ` +
      `${debordement.fenetre} px de fenêtre. Éléments en cause : ${debordement.coupables.join(', ')}`,
  ).toBeLessThanOrEqual(debordement.fenetre + 1);
}

/**
 * Aucun chevauchement entre les éléments visibles d'un même conteneur.
 *
 * <p>Deux réserves, sans lesquelles la vérification crierait au loup :
 *
 * <ul>
 *   <li>une <strong>imbrication n'est pas une collision</strong> — un badge contenu dans son hôte
 *       le recouvre nécessairement ;</li>
 *   <li>une tolérance d'un pixel absorbe les arrondis de rendu.</li>
 * </ul>
 */
export async function verifierAucuneCollision(
  conteneur: Locator,
  selecteurEnfants: string,
  ecran: string,
): Promise<void> {
  const collisions = await conteneur.evaluate((racine, selecteur) => {
    const elements = Array.from(racine.querySelectorAll(selecteur)).filter((element) => {
      const boite = element.getBoundingClientRect();
      return boite.width > 0 && boite.height > 0;
    });

    const decrire = (element: Element) =>
      (element.textContent ?? '').trim().slice(0, 30) ||
      `${element.tagName.toLowerCase()}.${element.className || '(sans classe)'}`;

    const trouvees: string[] = [];
    for (let premier = 0; premier < elements.length; premier++) {
      for (let second = premier + 1; second < elements.length; second++) {
        const a = elements[premier];
        const b = elements[second];
        if (a.contains(b) || b.contains(a)) {
          continue;
        }
        const boiteA = a.getBoundingClientRect();
        const boiteB = b.getBoundingClientRect();
        const horizontal = Math.min(boiteA.right, boiteB.right) - Math.max(boiteA.left, boiteB.left);
        const vertical = Math.min(boiteA.bottom, boiteB.bottom) - Math.max(boiteA.top, boiteB.top);
        if (horizontal > 1 && vertical > 1) {
          trouvees.push(`${decrire(a)} ↔ ${decrire(b)}`);
        }
      }
    }
    return trouvees;
  }, selecteurEnfants);

  expect(collisions, `Chevauchements sur « ${ecran} »`).toEqual([]);
}

/** Les éléments d'une même rangée partagent un bord : ils sont alignés, pas approximativement posés. */
export async function verifierAlignement(
  conteneur: Locator,
  selecteurEnfants: string,
  ecran: string,
): Promise<void> {
  const desalignements = await conteneur.evaluate((racine, selecteur) => {
    const elements = Array.from(racine.querySelectorAll(selecteur))
      .filter((element) => {
        const boite = element.getBoundingClientRect();
        return boite.width > 0 && boite.height > 0;
      })
      // On ne compare que des éléments de même niveau : un enfant suit son parent, il ne
      // s'aligne pas sur lui.
      .filter((element, _, tous) => !tous.some((autre) => autre !== element && autre.contains(element)));

    const rangees = new Map<number, Element[]>();
    for (const element of elements) {
      const rangee = Math.round(element.getBoundingClientRect().top / 8) * 8;
      rangees.set(rangee, [...(rangees.get(rangee) ?? []), element]);
    }

    const ecarts: string[] = [];
    for (const [, memeRangee] of rangees) {
      if (memeRangee.length < 2) {
        continue;
      }
      const hauts = memeRangee.map((element) => element.getBoundingClientRect().top);
      const ecart = Math.max(...hauts) - Math.min(...hauts);
      if (ecart > 8) {
        ecarts.push(
          `${ecart.toFixed(1)} px entre ` +
            memeRangee.map((element) => (element.textContent ?? '').trim().slice(0, 20)).join(', '),
        );
      }
    }
    return ecarts;
  }, selecteurEnfants);

  expect(desalignements, `Alignements approximatifs sur « ${ecran} »`).toEqual([]);
}

/**
 * Toute cible interactive visible atteint la hauteur minimale exigée.
 *
 * <p>Le défaut est de <strong>24 px</strong> : c'est le critère WCAG 2.2 « taille de cible
 * (minimum) » au niveau AA. Les 44 px souvent cités relèvent du niveau AAA. On applique néanmoins
 * ces 44 px à l'espace de l'usager, où la population visée — personnes âgées, tremblements,
 * utilisation sur téléphone — les rend nécessaires en pratique, et non seulement conformes.
 */
export async function verifierLesCibles(page: Page, ecran: string, minimum = 24): Promise<void> {
  const tropPetites = await page.evaluate((seuil) => {
    return Array.from(document.querySelectorAll('button, a[href], input, select, textarea'))
      .filter((element) => {
        const boite = element.getBoundingClientRect();
        const style = window.getComputedStyle(element);
        const visible = boite.width > 0 && boite.height > 0 && style.visibility !== 'hidden';
        // Exception « en ligne » du critère : un lien inséré dans une phrase suit la hauteur
        // de ligne du texte et n'est pas soumis à la taille minimale.
        const enLigne = style.display === 'inline';
        return visible && !enLigne && boite.height < seuil;
      })
      .map((element) => {
        const boite = element.getBoundingClientRect();
        return `${element.tagName.toLowerCase()}.${element.className || '(sans classe)'} ` +
          `(${Math.round(boite.height)} px)`;
      });
  }, minimum);

  expect(tropPetites, `Cibles trop petites sur « ${ecran} »`).toEqual([]);
}

/**
 * Un avis ne touche pas ce qui le suit.
 *
 * <p>Deux boîtes exactement contiguës — zéro pixel entre elles — se lisent comme deux éléments qui
 * se croisent, et non comme un message posé au-dessus d'un formulaire. Ce n'est pas un
 * chevauchement au sens géométrique, donc aucun contrôle de recouvrement ne pouvait le voir : les
 * rectangles se touchent sans se superposer.
 *
 * <p>Le seuil est volontairement bas. Il ne s'agit pas d'imposer une esthétique mais d'exclure le
 * contact, qui est le seul cas où l'œil ne distingue plus les deux boîtes.
 */
export async function verifierAucunAvisColle(page: Page, ecran: string): Promise<void> {
  const colles = await page.evaluate(() => {
    const trouvees: string[] = [];
    for (const avis of document.querySelectorAll('.ts-avis')) {
      const suivant = avis.nextElementSibling;
      if (!suivant) continue;

      const haut = avis.getBoundingClientRect();
      const bas = suivant.getBoundingClientRect();
      if (haut.height < 1 || bas.height < 1) continue;

      const ecart = bas.top - haut.bottom;
      // Les boîtes côte à côte ne sont pas concernées : l'écart vertical n'y veut rien dire.
      const memeColonne = Math.min(haut.right, bas.right) - Math.max(haut.left, bas.left) > 1;
      if (memeColonne && ecart >= 0 && ecart < 4) {
        trouvees.push(`.ts-avis « ${(avis.textContent ?? '').trim().slice(0, 30)} » touche `
          + `${suivant.tagName.toLowerCase()} (écart ${Math.round(ecart)} px)`);
      }
    }
    return trouvees;
  });

  expect(colles, `Avis collé au contenu suivant sur « ${ecran} »`).toEqual([]);
}

/**
 * Aucun contenu de carte n'est collé à sa bordure.
 *
 * <p>{@code .ts-carte} est une coquille : fond, bordure, ombre, et <strong>aucune marge
 * intérieure</strong>. Celle-ci vit dans {@code .ts-carte__entete} et {@code .ts-carte__corps}. Un
 * écran qui place son contenu directement dans la carte obtient donc du texte plaqué contre le
 * trait — ce qui se lit comme deux boîtes qui se croisent, et non comme un défaut d'espacement.
 *
 * <p>Le piège est discret parce que la carte <em>paraît</em> complète : elle a son fond et son
 * cadre. Rien ne signale qu'il manque la pièce qui écarte le contenu du bord.
 */
export async function verifierAucuneCarteSansMarge(page: Page, ecran: string): Promise<void> {
  const collees = await page.evaluate(() => {
    const trouvees: string[] = [];
    for (const carte of document.querySelectorAll('.ts-carte')) {
      const boite = carte.getBoundingClientRect();
      if (boite.height < 1) continue;

      // Une carte qui délègue à ses sous-parties est en règle : ce sont elles qui portent la marge.
      const delegue = carte.querySelector(':scope > .ts-carte__corps, :scope > .ts-carte__entete');
      if (delegue) continue;

      const style = getComputedStyle(carte);
      const marges = [style.paddingTop, style.paddingRight, style.paddingBottom, style.paddingLeft]
        .map((valeur) => Number.parseFloat(valeur) || 0);
      const minimale = Math.min(...marges);
      if (minimale < 8) {
        const nom = typeof carte.className === 'string'
          ? '.' + carte.className.trim().split(/\s+/).join('.')
          : carte.tagName.toLowerCase();
        trouvees.push(`${nom} — marge intérieure ${minimale} px, contenu collé au cadre`);
      }
    }
    return [...new Set(trouvees)];
  });

  expect(collees, `Carte sans marge intérieure sur « ${ecran} »`).toEqual([]);
}

/**
 * Les champs d'une même rangée partagent leur ligne : même haut, même hauteur.
 *
 * <p>{@link verifierAlignement} regroupe les éléments par tranches de 8 px : un champ remonté de
 * 43 px par l'aide qui le suit tombe dans une autre tranche et passe pour une autre rangée. C'est
 * exactement le défaut relevé sur « Routes de l'équipe » : une grille alignée par le bas
 * (`align-items: end`), et le motif, suivi de son aide, posé plus haut que l'équipe et le jour.
 *
 * <p>Deux contrôles d'un même formulaire sont « de la même rangée » quand ils sont côte à côte
 * (aucun recouvrement horizontal) et que leurs hauts diffèrent de moins que leur hauteur : empilés,
 * ils seraient séparés d'au moins une hauteur. Un bouton posé à côté d'un champ s'aligne sur son
 * haut ou sur son bas. Les cases à cocher et boutons radio suivent leur libellé, non la rangée.
 */
export async function verifierLesChampsAlignes(page: Page, ecran: string): Promise<void> {
  const desalignes = await page.evaluate(() => {
    const TOLERANCE = 2;
    const visible = (element: Element) => {
      const boite = element.getBoundingClientRect();
      return boite.width > 0 && boite.height > 0 && getComputedStyle(element).visibility !== 'hidden';
    };
    const nommer = (element: Element) =>
      element.id ||
      (element as HTMLInputElement).labels?.[0]?.textContent?.trim().slice(0, 25) ||
      (element.textContent ?? '').trim().slice(0, 25) ||
      element.tagName.toLowerCase();
    const trouves: string[] = [];
    for (const formulaire of document.querySelectorAll('form, [role="search"], .ts-formulaire')) {
      const champs = Array.from(
        formulaire.querySelectorAll('input:not([type="checkbox"]):not([type="radio"]):not([type="hidden"]), select, textarea'),
      ).filter(visible);
      const boutons = Array.from(formulaire.querySelectorAll('button, a.ts-bouton')).filter(visible);
      const comparer = (a: Element, b: Element, champContreChamp: boolean) => {
        const ba = a.getBoundingClientRect();
        const bb = b.getBoundingClientRect();
        const coteACote = Math.min(ba.right, bb.right) - Math.max(ba.left, bb.left) <= 0;
        const ecart = Math.abs(ba.top - bb.top);
        if (!coteACote || ecart >= Math.min(ba.height, bb.height)) return;
        const hautAligne = ecart <= TOLERANCE;
        const basAligne = Math.abs(ba.bottom - bb.bottom) <= TOLERANCE;
        const memesHauteurs = a.tagName === 'TEXTAREA' || b.tagName === 'TEXTAREA' || basAligne;
        if (champContreChamp ? hautAligne && memesHauteurs : hautAligne || basAligne) return;
        trouves.push(`« ${nommer(a)} » ↔ « ${nommer(b)} » : haut ${Math.round(ba.top - bb.top)} px, ` +
          `bas ${Math.round(ba.bottom - bb.bottom)} px`);
      };
      for (let i = 0; i < champs.length; i++) {
        for (let j = i + 1; j < champs.length; j++) comparer(champs[i], champs[j], true);
        for (const bouton of boutons) comparer(champs[i], bouton, false);
      }
    }
    return [...new Set(trouves)];
  });

  expect(desalignes, `Champs désalignés sur « ${ecran} »`).toEqual([]);
}
