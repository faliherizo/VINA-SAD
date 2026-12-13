import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ServiceDemandesDAccesAuPortail } from './service-demandes-d-acces-au-portail';

/** US-650 — la file des demandes d'accès côté personnel : lecture paginée, fiches proposées, acceptation, rejet. */
describe('Demandes d’accès au portail : service', () => {
  let http: HttpTestingController;
  let service: ServiceDemandesDAccesAuPortail;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceDemandesDAccesAuPortail);
  });

  afterEach(() => http.verify());

  it('lit une page de la file, dix lignes à la fois', async () => {
    const lecture = service.file(2);
    const requete = http.expectOne((r) => r.url === urlApi('/api/demandes-d-acces/file'));
    expect(requete.request.params.get('page')).toBe('2');
    expect(requete.request.params.get('taille')).toBe('10');
    requete.flush({ elements: [], numeroPage: 2, taillePage: 10, total: 21 });
    expect((await lecture).total).toBe(21);
  });

  it('propose dix fiches au plus, par le registre', async () => {
    const lecture = service.fiches(' Trem ');
    const requete = http.expectOne((r) => r.url === urlApi('/api/registre-usagers'));
    expect(requete.request.params.get('terme')).toBe('Trem');
    expect(requete.request.params.get('taille')).toBe('10');
    requete.flush({ elements: [{ identifiant: 'u1', nomAffichage: 'Rita Tremblay' }], numeroPage: 0, taillePage: 10, total: 1 });
    expect(await lecture).toEqual([{ identifiant: 'u1', nomAffichage: 'Rita Tremblay' }]);
  });

  it('accepte une demande en la rapprochant d’une fiche', async () => {
    const geste = service.accepter('d/1', 'u1');
    const requete = http.expectOne(urlApi('/api/demandes-d-acces/d%2F1/acceptation'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ usager: 'u1' });
    requete.flush(null, { status: 204, statusText: 'No Content' });
    await expectAsync(geste).toBeResolved();
  });

  it('rejette une demande avec son motif', async () => {
    const geste = service.rejeter('d1', 'Identité non confirmée');
    const requete = http.expectOne(urlApi('/api/demandes-d-acces/d1/rejet'));
    expect(requete.request.body).toEqual({ motif: 'Identité non confirmée' });
    requete.flush(null, { status: 204, statusText: 'No Content' });
    await expectAsync(geste).toBeResolved();
  });
});
