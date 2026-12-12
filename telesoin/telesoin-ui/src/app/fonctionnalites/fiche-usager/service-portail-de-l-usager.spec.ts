import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { InvitationRemise, ServicePortailDeLUsager, VuePortail } from './service-portail-de-l-usager';

/** US-642 (ADR-0244) : les adresses du portail, et aucun état gardé par le service. */
describe('Service du portail de l’usager', () => {
  let http: HttpTestingController;
  let service: ServicePortailDeLUsager;
  const BASE = urlApi('/api/registre-usagers/u%201/portail');
  const REMISE: InvitationRemise = {
    invitation: {
      identifiant: 'i-1', nature: 'USAGER', etat: 'ACTIVE', emiseA: '2026-12-12T15:00:00Z',
      echeance: '2026-12-15T15:00:00Z', emisePar: 'inf.roy', revoqueeA: null, nomDuProche: null,
    },
    codeDeRemise: 'ABCDEFGH', lienDActivation: '/activation#jeton=x',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServicePortailDeLUsager);
  });

  afterEach(() => http.verify());

  it('lit le portail de la fiche', async () => {
    const vue: VuePortail = { invitationDeLUsager: null, invitationsDeProches: [], prochesLies: [] };
    const lu = service.lire('u 1');
    const requete = http.expectOne(BASE);
    expect(requete.request.method).toBe('GET');
    requete.flush(vue);
    expect(await lu).toEqual(vue);
  });

  it('invite l’usager, puis un proche avec sa portée et son nom nettoyé', async () => {
    const usager = service.inviterLUsager('u 1');
    const premiere = http.expectOne(BASE + '/invitations');
    expect(premiere.request.body).toEqual({ nature: 'USAGER' });
    premiere.flush(REMISE);
    expect((await usager).codeDeRemise).toBe('ABCDEFGH');

    const proche = service.inviterUnProche('u 1', '  Marc Roy ', { consultation: true, saisie: false, notifications: true });
    const seconde = http.expectOne(BASE + '/invitations');
    expect(seconde.request.body).toEqual({ nature: 'PROCHE', nomDuProche: 'Marc Roy', consultation: true, saisie: false,
      notifications: true });
    seconde.flush(REMISE);
    await proche;
  });

  it('révoque une invitation, lie et délie un proche', async () => {
    const revocation = service.revoquer('u 1', 'i/1');
    const revoquer = http.expectOne(BASE + '/invitations/i%2F1/revocation');
    expect(revoquer.request.method).toBe('POST');
    revoquer.flush(null);
    await revocation;

    const liaison = service.lier('u 1', ' marc.roy ', { consultation: true, saisie: true, notifications: false });
    const lier = http.expectOne(BASE + '/proches');
    expect(lier.request.body).toEqual({ identifiant: 'marc.roy', consultation: true, saisie: true, notifications: false });
    lier.flush({ consentement: 'c-1' });
    expect(await liaison).toEqual({ consentement: 'c-1' });

    const deliaison = service.delier('u 1', 'c-1');
    const delier = http.expectOne(BASE + '/proches/c-1');
    expect(delier.request.method).toBe('DELETE');
    delier.flush(null);
    await deliaison;
  });
});
