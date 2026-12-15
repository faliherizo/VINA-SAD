import AxeBuilder from '@axe-core/playwright';
import { Page, expect } from '@playwright/test';

/**
 * Vérification d'accessibilité d'un écran.
 *
 * <p>La règle est appliquée à chaque écran : <strong>zéro violation</strong> sur les critères WCAG
 * de niveaux A et AA. Cette vérification automatisée ne remplace pas l'examen manuel — un lecteur
 * d'écran et une navigation entièrement au clavier restent nécessaires — mais elle rend impossible
 * la régression silencieuse sur ce qu'une machine sait constater : contraste, étiquettes de champs,
 * hiérarchie des titres, attributs ARIA cohérents, nom accessible des contrôles.
 */
export async function verifierLAccessibilite(
  page: Page,
  ecran?: string,
  options: {
    /** Analyse dans la page même : par défaut axe ouvre une page cachée, ce qui rétrécit la fenêtre d'une vidéo en cours. */
    readonly sansPageAnnexe?: boolean;
  } = {},
): Promise<void> {
  /*
   * Le nom de l'écran est facultatif, et retombe sur son adresse.
   *
   * Il était exigé, et dix-sept appels l'omettaient : la suite passait — Playwright transpile sans
   * vérifier les types — pendant que `tsc` refusait le projet. Une porte que rien n'ouvre ne
   * protège personne. Le rendre facultatif avec un repli utile vaut mieux que de le rendre
   * obligatoire et de le voir oublié.
   */
  const nomDeLEcran = ecran ?? new URL(page.url()).pathname;

  const analyse = await new AxeBuilder({ page })
    .setLegacyMode(options.sansPageAnnexe === true)
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'])
    .analyze();

  const resume = analyse.violations.map(
    (violation) =>
      `${violation.id} (${violation.impact ?? 'impact inconnu'}) — ${violation.help} ; ` +
      `éléments : ${violation.nodes.map((noeud) => noeud.target.join(' ')).join(', ')}`,
  );

  expect(resume, `Violations d'accessibilité sur l'écran « ${nomDeLEcran} »`).toEqual([]);
}
