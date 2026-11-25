import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServiceReglageRappels, VueReglage } from './service-reglage-rappels';

/** Horaire des rappels : l'écran sait s'il n'a jamais été fixé; un refus garde ce qui était affiché. */
describe('ServiceReglageRappels', () => {
  let http: HttpTestingController;
  let service: ServiceReglageRappels;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceReglageRappels);
  });

  afterEach(() => http.verify());

  const ADRESSE = urlApi('/api/communication/reglage-des-rappels');
  const DEFAUT: VueReglage = { debutDeLaJournee: '08:00', finDeLaJournee: '20:00', avanceEnMinutes: 15,
    graceEnMinutes: 60, fuseau: 'America/Toronto', fuseauImpose: false, parDefaut: true };
  const SAISIE = { debutDeLaJournee: '09:00', finDeLaJournee: '19:00', avanceEnMinutes: 10, graceEnMinutes: 30,
    fuseau: '' };

  it('dit si l’horaire n’a jamais été fixé, et ne le suppose pas avant la lecture', async () => {
    expect(service.jamaisFixe()).toBeFalse();
    const fin = service.charger();
    http.expectOne(ADRESSE).flush(DEFAUT);
    await fin;
    expect(service.reglage()).toEqual(DEFAUT);
    expect(service.jamaisFixe()).toBeTrue();
  });

  it('une lecture refusée garde le réglage affiché', async () => {
    const lu = service.charger();
    http.expectOne(ADRESSE).flush(DEFAUT);
    await lu;
    const refuse = service.charger();
    http.expectOne(ADRESSE).flush(null, REFUS);
    await refuse;
    expect(service.reglage()).toEqual(DEFAUT);
  });

  it('enregistre, retient la réponse du serveur et l’annonce', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.enregistrer(SAISIE);
    expect(service.enEnregistrement()).toBeTrue();
    const requete = http.expectOne({ method: 'PUT', url: ADRESSE });
    expect(requete.request.body).toEqual(SAISIE);
    requete.flush({ ...DEFAUT, ...SAISIE, fuseau: 'America/Toronto', parDefaut: false });
    expect(await fin).toBeTrue();
    expect(service.jamaisFixe()).toBeFalse();
    expect(service.reglage()?.fuseau).toBe('America/Toronto');
    expect(succes).toHaveBeenCalledTimes(1);
    expect(service.enEnregistrement()).toBeFalse();
  });

  it('un refus n’annonce pas de succès et rend le formulaire', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.enregistrer(SAISIE);
    http.expectOne(ADRESSE).flush(null, REFUS);
    expect(await fin).toBeFalse();
    expect(succes).not.toHaveBeenCalled();
    expect(service.enEnregistrement()).toBeFalse();
  });
});
