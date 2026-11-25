import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Espace } from '../../partage/modeles-espace';
import { ServiceEspace } from './service-espace';

/** Espace d'un usager : un refus d'accès ne se confond pas avec une panne; un envoi refusé garde l'écran. */
describe('ServiceEspace', () => {
  let http: HttpTestingController;
  let service: ServiceEspace;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceEspace);
  });

  afterEach(() => http.verify());

  const ADRESSE = urlApi('/api/espace-usager/u-1');
  const ESPACE = { usager: 'Tremblay, Louise', toutEstFait: true } as Espace;

  async function charger(): Promise<void> {
    const fin = service.charger('u-1');
    http.expectOne(ADRESSE).flush(ESPACE);
    await fin;
  }

  it('charge l’espace', async () => {
    const fin = service.charger('u-1');
    expect(service.enChargement()).toBeTrue();
    http.expectOne(ADRESSE).flush(ESPACE);
    await fin;
    expect(service.espace()).toEqual(ESPACE);
    expect(service.enChargement()).toBeFalse();
  });

  for (const [status, nonAutorise] of [[403, true], [404, true], [500, false], [0, false]] as const) {
    it(`le statut ${status} se dit ${nonAutorise ? 'non autorisé' : 'indisponible'} et retire l’espace affiché`, async () => {
      await charger();
      const fin = service.charger('u-1');
      const requete = http.expectOne(ADRESSE);
      if (status === 0) {
        requete.error(new ProgressEvent('error'));
      } else {
        requete.flush(null, { status, statusText: 'Échec' });
      }
      await fin;
      expect(service.espace()).toBeNull();
      expect(service.estNonAutorise()).toBe(nonAutorise);
      expect(service.estIndisponible()).toBe(!nonAutorise);

      await charger();
      expect(service.estNonAutorise() || service.estIndisponible()).withContext('levé à la reprise').toBeFalse();
    });
  }

  it('transmet une mesure, remercie et relit l’espace', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.transmettreUneMesure('u-1', 'POIDS', 71.5);
    expect(service.enEnvoi()).toBeTrue();
    const requete = http.expectOne(`${ADRESSE}/mesures`);
    expect(requete.request.body).toEqual({ parametre: 'POIDS', valeur: 71.5 });
    requete.flush(null);
    await tic();
    http.expectOne(ADRESSE).flush(ESPACE);
    expect(await fin).toBeTrue();
    expect(succes).toHaveBeenCalledOnceWith('Merci, votre mesure est transmise.');
    expect(service.enEnvoi()).toBeFalse();
  });

  it('transmet les réponses d’un questionnaire; un refus ne remercie pas et garde l’écran', async () => {
    await charger();
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.transmettreUnQuestionnaire('u-1', 'ESSOUFFLEMENT', { q1: 'OUI' });
    const requete = http.expectOne(`${ADRESSE}/questionnaires/ESSOUFFLEMENT`);
    expect(requete.request.body).toEqual({ reponses: { q1: 'OUI' } });
    requete.flush(null, REFUS);
    expect(await fin).toBeFalse();
    expect(succes).not.toHaveBeenCalled();
    expect(service.espace()).toEqual(ESPACE);
    expect(service.enEnvoi()).toBeFalse();
  });
});
