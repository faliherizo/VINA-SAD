import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ServiceParametresLocaux,
  ValeurResolue,
  libelleDuParametre,
  provenance,
} from './service-parametres-locaux';

/**
 * Paramètres par territoire (critère 1.3, ADR-0024) : une valeur vide demande le retour à la valeur
 * héritée, une date vide « aujourd'hui »; la provenance se dit en clair.
 */
describe('Paramètres par territoire', () => {
  let service: ServiceParametresLocaux;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceParametresLocaux);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit les modules et leurs lieux', async () => {
    const lecture = service.charger();
    http.expectOne(urlApi('/api/organisation/parametres-locaux')).flush([{ module: 'usager' }]);
    expect((await lecture)[0].module).toBe('usager');
  });

  it('fixe une valeur datée, ou rend la main à l’héritage', async () => {
    const adresse = urlApi('/api/organisation/parametres-locaux/usager/charge%20cible');
    const fixee = service.surcharger('usager', 'charge cible', { niveau: 'UNITE', code: 'U-1' }, '22', '2027-02-01');
    const premiere = http.expectOne(adresse);
    expect(premiere.request.method).toBe('PUT');
    expect(premiere.request.body).toEqual({ niveau: 'UNITE', code: 'U-1', valeur: '22', effectifDu: '2027-02-01' });
    premiere.flush({});
    await fixee;

    const heritage = service.surcharger('usager', 'charge cible', { niveau: 'TERRITOIRE', code: 'T' }, '', '');
    const seconde = http.expectOne(adresse);
    expect(seconde.request.body).toEqual({ niveau: 'TERRITOIRE', code: 'T', valeur: null, effectifDu: null });
    seconde.flush({});
    await heritage;
  });

  it('dit la provenance et nomme les paramètres connus', () => {
    const valeur = (niveau: ValeurResolue['niveau'], codeSource = ''): ValeurResolue => ({
      cle: 'c', valeur: '1', niveau, codeSource,
    });

    expect(provenance(valeur('UNITE'))).toBe('fixée pour l’unité');
    expect(provenance(valeur('TERRITOIRE', 'LA-BAIE'))).toBe('fixée pour le territoire LA-BAIE');
    expect(provenance(valeur('ETABLISSEMENT'))).toBe('valeur de l’établissement');
    expect(provenance(valeur('DEFAUT'))).toBe('défaut du module');
    expect(libelleDuParametre('chargeDeCasCibleParIntervenant')).toContain('Charge de cas cible');
    expect(libelleDuParametre('inconnu')).toBe('inconnu');
  });
});
