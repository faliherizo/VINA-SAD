import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { IntervenantsConnus } from './intervenants-connus';

/** US-635 : le personnel proposé aux écrans d'administration, tel que le serveur le borne. */
describe('Intervenants connus', () => {
  let http: HttpTestingController;
  let intervenants: IntervenantsConnus;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    intervenants = TestBed.inject(IntervenantsConnus);
  });

  afterEach(() => http.verify());

  it('interroge le serveur avec la saisie et rend le nom à lire, l’identifiant à retenir', async () => {
    const { chercher } = intervenants;
    const trouves = chercher('trem');
    const requete = http.expectOne((r) => r.url === urlApi('/api/organisation/intervenants-connus'));
    expect(requete.request.params.get('saisie')).toBe('trem');
    requete.flush([{ identifiant: 'inf.tremblay', nom: 'Julie Tremblay' }]);

    expect(await trouves).toEqual([{ valeur: 'inf.tremblay', libelle: 'Julie Tremblay', details: 'inf.tremblay' }]);
  });
});
