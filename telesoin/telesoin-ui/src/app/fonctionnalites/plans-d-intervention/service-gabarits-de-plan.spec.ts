import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ServiceGabaritsDePlan,
  envoiDesInscriptions,
  inscriptionVierge,
  inscriptionsAReviser,
  selonLaLangue,
} from './service-gabarits-de-plan';

/** Service des gabarits de plan (Devis 4.2, ADR-0142) : adresses, et inscriptions telles que le serveur les attend. */
describe('Service des gabarits de plan', () => {
  let service: ServiceGabaritsDePlan;
  let serveur: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceGabaritsDePlan);
    serveur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => serveur.verify());

  it('lit, aperçoit, importe, active et lit le gabarit applicable aux adresses du serveur', async () => {
    const lus = service.gabarits();
    serveur.expectOne(urlApi('/api/plans-d-intervention/gabarits')).flush({ versions: [], activations: [] });
    expect((await lus).versions).toEqual([]);

    const apercu = service.apercu({ code: 'pti' });
    const demande = serveur.expectOne(urlApi('/api/plans-d-intervention/gabarits/apercu'));
    expect(demande.request.method).toBe('POST');
    demande.flush({ gabarit: { code: 'pti' } });
    expect((await apercu).gabarit.code).toBe('pti');

    const importe = service.importer({ code: 'pti' });
    serveur.expectOne((r) => r.url === urlApi('/api/plans-d-intervention/gabarits') && r.method === 'POST')
      .flush({ code: 'pti', version: 1 });
    expect((await importe).version).toBe(1);

    const active = service.activer('t 1', 'pti', 1);
    const activation = serveur.expectOne(urlApi('/api/plans-d-intervention/gabarits/activations/t%201'));
    expect(activation.request.body).toEqual({ code: 'pti', version: 1 });
    activation.flush({ type: 't 1' });
    await active;
    const libre = service.activer('t1', null, null);
    const retrait = serveur.expectOne(urlApi('/api/plans-d-intervention/gabarits/activations/t1'));
    expect(retrait.request.body).toEqual({});
    retrait.flush({ type: 't1' });
    await libre;

    const applicable = service.applicable('t1');
    serveur.expectOne(urlApi('/api/plans-d-intervention/types/t1/gabarit')).flush({ gabarit: { code: 'pti' } });
    expect((await applicable)?.code).toBe('pti');
    const aucun = service.applicable('t2');
    serveur.expectOne(urlApi('/api/plans-d-intervention/types/t2/gabarit')).flush({});
    expect(await aucun).toBeNull();
  });

  it('les libellés suivent la langue servie, le français à défaut d’anglais', () => {
    expect(selonLaLangue('en', 'Constats', 'Findings')).toBe('Findings');
    expect(selonLaLangue('en', 'Constats', null)).toBe('Constats');
    expect(selonLaLangue('fr', 'Constats', 'Findings')).toBe('Constats');
  });

  it('une inscription reprise garde sa clé et dit si elle était close; une nouvelle part vierge', () => {
    const reprises = inscriptionsAReviser([
      { cle: 'i1', section: 'constats', numero: 1, inscriteLe: '2027-03-01', initiales: 'JT', valeurs: { p: 'x' },
        closeLe: '2027-03-02', closePar: 'JT' },
      { cle: 'i2', section: 'constats', numero: 2, inscriteLe: '2027-03-01', initiales: 'JT', valeurs: {} }]);
    expect(reprises.map((reprise) => reprise.closeAvant)).toEqual([true, false]);
    expect(reprises[1].closeLe).toBe('');
    expect(inscriptionsAReviser(undefined)).toEqual([]);
    expect(inscriptionVierge('directives', '2027-03-01')).toEqual(jasmine.objectContaining({ cle: '', numero: null,
      section: 'directives', inscriteLe: '2027-03-01' }));
  });

  it('l’envoi omet les champs vides et ne nomme la clôture que si elle est datée', () => {
    const envoyees = envoiDesInscriptions([
      { ...inscriptionVierge('constats', '2027-03-01'), initiales: ' JT ', valeurs: { p: ' Plaie ', q: '  ' } },
      { ...inscriptionVierge('constats', '2027-03-01'), cle: 'i1', closeLe: '2027-03-05', closePar: ' AB ' },
      { ...inscriptionVierge('constats', '2027-03-01'), cle: 'i2', closePar: 'ignorées' }]);
    expect(envoyees).toEqual([
      { cle: undefined, section: 'constats', inscriteLe: '2027-03-01', initiales: 'JT', valeurs: { p: 'Plaie' },
        closeLe: undefined, closePar: undefined },
      { cle: 'i1', section: 'constats', inscriteLe: '2027-03-01', initiales: '', valeurs: {}, closeLe: '2027-03-05',
        closePar: 'AB' },
      { cle: 'i2', section: 'constats', inscriteLe: '2027-03-01', initiales: '', valeurs: {}, closeLe: undefined,
        closePar: undefined }]);
  });
});
