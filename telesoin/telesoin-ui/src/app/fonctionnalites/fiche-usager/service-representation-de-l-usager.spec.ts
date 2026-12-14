import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ServiceRepresentationDeLUsager, TitreDuRepresentant } from './service-representation-de-l-usager';

/** US-646 (ADR-0263) : les adresses de la représentation, et aucun état gardé par le service. */
describe('Service de la représentation de l’usager', () => {
  let http: HttpTestingController;
  let service: ServiceRepresentationDeLUsager;
  const BASE = urlApi('/api/registre-usagers/u%201/representation');
  const TITRE: TitreDuRepresentant = { qualite: 'q-1', natureDeLaPiece: 'Jugement', referenceDeLaPiece: '500-14-1',
    echeanceDeRevue: null };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceRepresentationDeLUsager);
  });

  afterEach(() => http.verify());

  it('lit la carte de la fiche, et les qualités du référentiel', async () => {
    const lue = service.lire('u 1');
    const carte = http.expectOne(BASE);
    expect(carte.request.method).toBe('GET');
    carte.flush({ age: 10 });
    expect((await lue).age).toBe(10);

    const qualites = service.qualites();
    http.expectOne(urlApi('/api/referentiels/qualite-du-representant')).flush([{ id: 'q-1' }]);
    expect((await qualites).length).toBe(1);
  });

  it('consigne l’inaptitude, précision nettoyée, puis la lève', async () => {
    const consignee = service.consignerLInaptitude('u 1', '2026-12-01', ' Tutelle ');
    const premiere = http.expectOne(BASE + '/inaptitude');
    expect(premiere.request.body).toEqual({ constateeLe: '2026-12-01', precision: 'Tutelle' });
    premiere.flush({ inaptitude: 'i-1' });
    expect((await consignee).inaptitude).toBe('i-1');

    const levee = service.leverLInaptitude('u 1');
    const seconde = http.expectOne(BASE + '/inaptitude/levee');
    expect(seconde.request.method).toBe('POST');
    seconde.flush(null);
    await levee;
  });

  it('désigne par le compte, invite par le nom, avec le titre et la remise', async () => {
    const designe = service.designer('u 1', ' marc.boucher ', TITRE);
    const designation = http.expectOne(BASE + '/representants');
    expect(designation.request.body).toEqual({ compte: 'marc.boucher', titre: TITRE });
    designation.flush({ representation: 'r-1', consentement: 'c-1' });
    expect((await designe).consentement).toBe('c-1');

    const invite = service.inviter('u 1', ' Paul Roy ', TITRE,
      { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' });
    const invitation = http.expectOne(BASE + '/representants/invitations');
    expect(invitation.request.body).toEqual({ nom: 'Paul Roy', titre: TITRE, canalDuLien: 'EN_PERSONNE',
      canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' });
    invitation.flush({ representation: 'r-2', invitation: {} });
    expect((await invite).representation).toBe('r-2');
  });

  it('revoit et met fin à la représentation nommée', async () => {
    const revue = service.reviser('u 1', 'r 1', TITRE);
    const premiere = http.expectOne(BASE + '/representants/r%201/revue');
    expect(premiere.request.body).toEqual(TITRE);
    premiere.flush(null);
    await revue;

    const fin = service.mettreFin('u 1', 'r 1');
    http.expectOne(BASE + '/representants/r%201/fin').flush(null);
    await fin;
  });
});
