import { HttpErrorResponse } from '@angular/common/http';

import { refusEnClair } from './refus-en-clair';

/** Le refus du serveur, dit en clair dans le flux de l'écran (ADR-0056). */
describe('Refus en clair', () => {
  it('reprend le détail rédigé par le serveur', () => {
    expect(refusEnClair(new HttpErrorResponse({ status: 422, error: { detail: 'Le formulaire n’existe pas.' } })))
      .toBe('Le formulaire n’existe pas.');
  });

  it('dit l’absence de permission quand le serveur ne détaille pas son refus', () => {
    expect(refusEnClair(new HttpErrorResponse({ status: 403, error: { detail: '  ' } })))
      .toBe('Vous n’avez pas la permission de faire ce geste.');
  });

  it('se replie sur un message qui dit quoi faire', () => {
    expect(refusEnClair(new HttpErrorResponse({ status: 500, error: 'panne' }))).toContain('réessayez');
    expect(refusEnClair(new Error('réseau'))).toContain('réessayez');
  });
});
