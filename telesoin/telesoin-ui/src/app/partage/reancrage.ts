/** Ce qui observe les changements de taille d'un élément : ResizeObserver, ou un double dans les essais. */
export interface Observateur {
  observe(element: Element): void;
  disconnect(): void;
}

/** Les réglages du réancrage; tous facultatifs hors des essais. */
export interface ReglagesDuReancrage {
  /** Durée pendant laquelle la page peut encore grandir, en millisecondes. */
  readonly duree?: number;
  readonly observateur?: (rappel: () => void) => Observateur;
  readonly fenetre?: Pick<Window, 'addEventListener' | 'removeEventListener' | 'setTimeout' | 'clearTimeout'>;
}

/** Les gestes par lesquels la personne prend la main sur le défilement : on cesse alors de la ramener. */
const GESTES = ['wheel', 'touchstart', 'keydown', 'mousedown'] as const;

/**
 * Navigation par ancre sur une page qui se remplit après coup (WCAG 2.4.3, ordre du focus et de la lecture) : le
 * routeur défile une seule fois vers le fragment, puis les cartes chargées au-dessus de lui grandissent et le
 * repoussent hors de la vue. Tant que la page grandit, pendant la durée donnée, on redéfile vers le fragment — sauf
 * si la personne a pris la main (molette, toucher, clavier, souris), qu'on ne contrarie jamais.
 *
 * @param defiler défile vers le fragment, avec le décalage de l'en-tête collant (ViewportScroller.scrollToAnchor)
 * @returns de quoi arrêter l'observation, à appeler à la destruction de la page
 */
export function reancrerPendantLeChargement(hote: Element, fragment: string | null | undefined,
  defiler: (fragment: string) => void, reglages: ReglagesDuReancrage = {}): () => void {
  if (!fragment) {
    return () => undefined;
  }
  const fenetre = reglages.fenetre ?? window;
  const observateur = (reglages.observateur ?? ((rappel) => new ResizeObserver(rappel)))(() => defiler(fragment));
  let delai: number | undefined;
  const arreter = () => {
    observateur.disconnect();
    if (delai !== undefined) {
      fenetre.clearTimeout(delai);
    }
    GESTES.forEach((geste) => fenetre.removeEventListener(geste, arreter));
  };
  observateur.observe(hote);
  GESTES.forEach((geste) => fenetre.addEventListener(geste, arreter, { passive: true }));
  delai = fenetre.setTimeout(arreter, reglages.duree ?? 3000);
  return arreter;
}
