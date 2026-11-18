import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Horloge } from '../../noyau/horloge';
import { ServiceConsole } from './service-console';

/**
 * Banc d'essai : la trame simulée est datée par l'horloge injectée, non par celle du système, pour
 * qu'un essai puisse fixer l'instant de la prise et le retrouver dans ce qui part au serveur.
 */
describe('Console des objets connectés — trame simulée', () => {
  const PRISE = new Date('2026-11-19T04:30:00Z');
  let http: HttpTestingController;
  let service: ServiceConsole;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Horloge, useValue: Object.assign(new Horloge(), { maintenant: () => PRISE }) },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceConsole);
  });

  afterEach(() => http.verify());

  it('date la prise à l’instant de l’horloge, puis soumet la trame au banc', async () => {
    const essai = service.eprouver('OXY', 92);

    const simulation = http.expectOne(urlApi('/api/objets-connectes/simulation'));
    expect(simulation.request.body).toEqual(
      jasmine.objectContaining({ codeModele: 'OXY', valeur: 92, priseA: PRISE.toISOString() }),
    );
    expect(service.enChargement()).toBeTrue();
    simulation.flush({ chargeHexadecimale: '5C' });
    await new Promise((suite) => setTimeout(suite));

    const banc = http.expectOne(urlApi('/api/objets-connectes/banc-essai'));
    expect(banc.request.body).toEqual({ codeModele: 'OXY', chargeHexadecimale: '5C', champs: null });
    banc.flush({ decodee: true, codeModele: 'OXY', lectures: [] });
    await essai;

    expect(service.essaiConcluant()).toBeTrue();
    expect(service.simulation()).toEqual(jasmine.objectContaining({ chargeHexadecimale: '5C' }));
    expect(service.enChargement()).toBeFalse();
  });
});
