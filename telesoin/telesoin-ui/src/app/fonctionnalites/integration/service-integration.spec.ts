import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContratDIntegration, ServiceIntegration } from './service-integration';

/** Contrat d'intégration : lu du serveur une fois; un échec se laisse voir et n'est pas retenu. */
describe('ServiceIntegration', () => {
  let http: HttpTestingController;
  let service: ServiceIntegration;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceIntegration);
  });

  afterEach(() => http.verify());

  const ADRESSE = urlApi('/api/objets-connectes/contrat-d-integration');
  const CONTRAT: ContratDIntegration =
    { protocoles: [], formats: [], familles: [], parametres: [], modesDeCollecte: [{ code: 'A', libelle: 'Auto' }] };

  it('lit le contrat une seule fois', async () => {
    const fin = service.charger();
    expect(service.enChargement()).toBeTrue();
    http.expectOne(ADRESSE).flush(CONTRAT);
    await fin;
    expect(service.contrat()).toEqual(CONTRAT);
    await service.charger();
    http.expectNone(ADRESSE);
  });

  it('un échec remonte, rend la main et laisse réessayer', async () => {
    const fin = service.charger();
    http.expectOne(ADRESSE).flush(null, REFUS);
    await expectAsync(fin).toBeRejected();
    expect(service.enChargement()).toBeFalse();
    const reprise = service.charger();
    http.expectOne(ADRESSE).flush(CONTRAT);
    await reprise;
    expect(service.contrat()).toEqual(CONTRAT);
  });
});
