import { HttpErrorResponse } from '@angular/common/http';

import { refusDePartenaire } from './refus-de-partenaire';

describe('Refus du serveur, aux écrans des partenaires', () => {
  it('rend le detail du serveur, sinon le message de repli selon le statut', () => {
    const refus = (status: number, error: unknown = null) => refusDePartenaire(new HttpErrorResponse({ status, error }));
    expect(refus(422, { detail: 'Le mandat est terminé.' })).toBe('Le mandat est terminé.');
    expect(refus(403, { detail: '  ' })).toBe('Vous n’avez pas la permission de faire ce geste.');
    expect(refus(404)).toBe('Cette occurrence ou ce service rendu est introuvable.');
    expect(refus(500)).toBe('Le serveur a refusé la demande.');
    expect(refusDePartenaire(new Error('panne'))).toBe('Le serveur a refusé la demande.');
  });

  it('rend le message de repli dans la langue de l’écran', () => {
    expect(refusDePartenaire(null, (cle) => `en:${cle}`)).toBe('en:ecran.refus-de-partenaire.refus');
  });
});
