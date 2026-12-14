import { createElement } from 'react';

import { CodeQr as Symbole, cheminDuCodeQr } from '../intervenant/remise-en-personne';

/**
 * Le code QR dans le rendu web de l'application : une seule image vectorielle, nette à toute échelle, nommée pour le
 * lecteur d'écran. Même symbole, même zone de silence que sur l'appareil.
 */
export function CodeQr({ symbole, module, description }: {
  readonly symbole: Symbole;
  readonly module: number;
  readonly description: string;
}) {
  const cote = symbole.cote * module;
  return createElement('svg', {
    role: 'img',
    'aria-label': description,
    'data-testid': 'code-qr',
    width: cote,
    height: cote,
    viewBox: `0 0 ${symbole.cote} ${symbole.cote}`,
    shapeRendering: 'crispEdges',
    style: { display: 'block', alignSelf: 'center', margin: '0 auto', background: '#ffffff' },
  }, createElement('rect', { width: symbole.cote, height: symbole.cote, fill: '#ffffff' }),
  createElement('path', { d: cheminDuCodeQr(symbole), fill: '#000000' }));
}
