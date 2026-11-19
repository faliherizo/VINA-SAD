import { TestBed } from '@angular/core/testing';

import { FENETRE, SortieVersLeFournisseur } from './sortie-vers-le-fournisseur';

/** Sortie vers le fournisseur d'identités (ADR-0025) : une navigation de page entière. */
describe('Sortie vers le fournisseur', () => {
  it('la fenêtre par défaut est celle du navigateur', () => {
    expect(TestBed.inject(FENETRE).location).toBe(globalThis.location);
  });

  it('navigue la page entière vers l’adresse du fournisseur', () => {
    const fenetre = { location: { assign: jasmine.createSpy('assign') } };
    TestBed.configureTestingModule({ providers: [{ provide: FENETRE, useValue: fenetre }] });
    TestBed.inject(SortieVersLeFournisseur).vers('https://idp.exemple/autoriser');
    expect(fenetre.location.assign).toHaveBeenCalledWith('https://idp.exemple/autoriser');
  });
});
