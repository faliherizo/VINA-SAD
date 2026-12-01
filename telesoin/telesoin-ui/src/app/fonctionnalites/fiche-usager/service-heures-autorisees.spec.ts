import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { HeuresAutorisees, SERVICE_OFFERT, ServiceHeuresAutorisees } from './service-heures-autorisees';

/** Addenda 1, Q27 (ADR-0174) : les heures autorisées se lisent, s'inscrivent, et le service vient du référentiel. */
describe('Service des heures autorisées', () => {
  let service: ServiceHeuresAutorisees;
  let http: HttpTestingController;

  const VUE: HeuresAutorisees = { usager: 'u 1', enVigueur: [], historique: [] };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceHeuresAutorisees);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit les heures autorisées de l’usager à son adresse', async () => {
    const lues = service.lire('u 1');
    http.expectOne(urlApi('/api/registre-usagers/u%201/heures-autorisees')).flush(VUE);
    expect(await lues).toEqual(VUE);
  });

  it('inscrit des heures : un texte vide part comme « aucun », aucune heure effectuée n’est envoyée', async () => {
    const inscrites = service.autoriser('u-1', { heures: ' 12.5 ', periodicite: 'SEMAINE', service: 's-1', besoins: ' ',
      du: '2026-11-02', au: '', decideeLe: '2026-10-28', reference: ' D-1 ', remplace: '' });
    const requete = http.expectOne(urlApi('/api/registre-usagers/u-1/heures-autorisees'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ heures: '12.5', periodicite: 'SEMAINE', service: 's-1', besoins: null,
      du: '2026-11-02', au: null, decideeLe: '2026-10-28', reference: 'D-1', remplace: null });
    expect(JSON.stringify(requete.request.body)).not.toContain('ffectu');
    requete.flush(VUE);
    expect(await inscrites).toEqual(VUE);
  });

  it('lit les services que l’établissement offre', async () => {
    const services = service.services();
    http.expectOne(urlApi(`/api/referentiels/${SERVICE_OFFERT}`)).flush([{ id: 's', code: 'AIDE', libelle: 'Aide',
      active: true }]);
    expect((await services).map((un) => un.code)).toEqual(['AIDE']);
  });
});
