import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { MILIEU_DE_VIE, MilieuxDeVie, ServiceMilieuDeVie } from './service-milieu-de-vie';

/** Addenda 1, Q15 (ADR-0172) : le milieu de vie se lit, se déclare, et sa liste vient du référentiel. */
describe('Service du milieu de vie', () => {
  let service: ServiceMilieuDeVie;
  let http: HttpTestingController;

  const VUE: MilieuxDeVie = { usager: 'u 1', enVigueur: null, periodes: [], ressources: [] };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceMilieuDeVie);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit le milieu de vie de l’usager à son adresse', async () => {
    const lu = service.lire('u 1');
    http.expectOne(urlApi('/api/registre-usagers/u%201/milieux-de-vie')).flush(VUE);
    expect(await lu).toEqual(VUE);
  });

  it('déclare un milieu : un texte vide part comme « aucun »', async () => {
    const declare = service.declarer('u-1', { type: 't-1', ressource: '', precision: '  ', adresse: ' 12, rue A ',
      depuis: '2026-11-02' });
    const requete = http.expectOne(urlApi('/api/registre-usagers/u-1/milieux-de-vie'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ type: 't-1', ressource: null, precision: null, adresse: '12, rue A',
      depuis: '2026-11-02' });
    requete.flush(VUE);
    expect(await declare).toEqual(VUE);
  });

  it('lit les milieux que l’établissement propose', async () => {
    const types = service.types();
    http.expectOne(urlApi(`/api/referentiels/${MILIEU_DE_VIE}`)).flush([{ id: 'd', code: 'DOMICILE', libelle: 'Domicile',
      active: true }]);
    expect((await types).map((type) => type.code)).toEqual(['DOMICILE']);
  });
});
