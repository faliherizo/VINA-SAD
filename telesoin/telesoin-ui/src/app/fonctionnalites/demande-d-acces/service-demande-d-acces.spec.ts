import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { SaisieDeLaDemande, ServiceDemandeDAcces, motifDEchec } from './service-demande-d-acces';

/** US-650 — les adresses publiques de la demande d'accès, et ce que dit chaque échec. */
describe('Demande d’accès au portail : service', () => {
  const SAISIE: SaisieDeLaDemande = {
    etablissement: 'SQ-CN',
    prenom: 'Rita',
    nom: 'Tremblay',
    dateDeNaissance: '1948-05-31',
    courriel: 'rita@exemple.ca',
    accord: true,
    langue: 'fr-CA',
    siteWeb: '',
  };
  let http: HttpTestingController;
  let service: ServiceDemandeDAcces;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceDemandeDAcces);
  });

  afterEach(() => http.verify());

  it('lit les établissements ouverts, sans annonce', async () => {
    const lecture = service.etablissements();
    const requete = http.expectOne(urlApi('/api/demandes-d-acces/etablissements'));
    expect(requete.request.method).toBe('GET');
    expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
    requete.flush([{ code: 'SQ-CN', nom: 'CISSS de démonstration' }]);
    expect(await lecture).toEqual([{ code: 'SQ-CN', nom: 'CISSS de démonstration' }]);
  });

  it('demande un défi, le résout, puis dépose la saisie avec le défi et sa preuve', async () => {
    const depot = service.deposer(SAISIE);
    const defi = http.expectOne(urlApi('/api/demandes-d-acces/defi'));
    expect(defi.request.context.get(SANS_ANNONCE)).toBeTrue();
    defi.flush({ defi: 'signe.123', difficulte: 0 });
    await new Promise((resolu) => setTimeout(resolu, 0));
    const envoi = http.expectOne(urlApi('/api/demandes-d-acces'));
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.context.get(SANS_ANNONCE)).toBeTrue();
    expect(envoi.request.body).toEqual({ ...SAISIE, defi: 'signe.123', preuve: '0' });
    envoi.flush({ statut: 'RECUE' }, { status: 202, statusText: 'Accepted' });
    await expectAsync(depot).toBeResolved();
  });

  it('dit la saisie (400), le frein (429), et l’injoignable pour tout le reste', () => {
    const reponse = (status: number) => new HttpErrorResponse({ status });
    expect(motifDEchec(reponse(400))).toBe('saisie');
    expect(motifDEchec(reponse(429))).toBe('trop-d-essais');
    expect(motifDEchec(reponse(0))).toBe('injoignable');
    expect(motifDEchec(reponse(503))).toBe('injoignable');
    expect(motifDEchec(new RangeError('défi'))).toBe('injoignable');
  });
});
