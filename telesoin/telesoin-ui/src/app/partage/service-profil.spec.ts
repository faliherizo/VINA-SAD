import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import { ServiceProfil, VueProfil } from './service-profil';

describe('Profil de la personne connectée', () => {
  const MOI = urlApi('/api/profils/moi');
  const PHOTO = urlApi('/api/profils/moi/photo');
  const profil = { identifiant: 'i-1', nomAffichage: 'A. B.' } as VueProfil;
  const REFUS = { status: 422, statusText: 'Refusé' };
  let http: HttpTestingController;
  let service: ServiceProfil;
  let succes: jasmine.Spy;

  const tour = (): Promise<void> => new Promise((resolution) => setTimeout(resolution, 0));

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceProfil);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  afterEach(() => http.verify());

  it('charge le profil, et l’efface si le serveur ne le rend pas', async () => {
    const premier = service.charger();
    http.expectOne(MOI).flush(profil);
    await premier;
    expect(service.profil()).toEqual(profil);
    const second = service.charger();
    http.expectOne(MOI).flush({}, REFUS);
    await second;
    expect(service.profil()).toBeNull();
  });

  it('enregistre la description, sans précision vide, puis relit le profil', async () => {
    const geste = service.decrire('A. B.', 'prof-1', '  ');
    expect(service.enEnregistrement()).toBeTrue();
    const requete = http.expectOne({ method: 'PUT', url: MOI });
    expect(requete.request.body).toEqual({ nomAffichage: 'A. B.', profession: 'prof-1', precision: null });
    requete.flush({});
    await tour();
    http.expectOne({ method: 'GET', url: MOI }).flush(profil);
    expect(await geste).toBeTrue();
    expect(succes).toHaveBeenCalledTimes(1);
    expect(service.enEnregistrement()).toBeFalse();
  });

  it('une description refusée n’annonce aucun succès', async () => {
    const geste = service.decrire('A. B.', null, 'x');
    http.expectOne(MOI).flush({}, REFUS);
    expect(await geste).toBeFalse();
    expect(succes).not.toHaveBeenCalled();
    expect(service.enEnregistrement()).toBeFalse();
  });

  it('dépose la photo puis relit le profil', async () => {
    const fichier = new File(['x'], 'moi.png', { type: 'image/png' });
    const geste = service.deposerLaPhoto(fichier);
    const requete = http.expectOne({ method: 'POST', url: PHOTO });
    expect(((requete.request.body as FormData).get('fichier') as File).name).toBe('moi.png');
    requete.flush({});
    await tour();
    http.expectOne(MOI).flush(profil);
    expect(await geste).toBeTrue();
    expect(succes).toHaveBeenCalledTimes(1);
  });

  it('une photo refusée n’annonce aucun succès', async () => {
    const geste = service.deposerLaPhoto(new File(['x'], 'moi.png'));
    http.expectOne(PHOTO).flush({}, REFUS);
    expect(await geste).toBeFalse();
    expect(succes).not.toHaveBeenCalled();
  });

  it('retire la photo puis relit le profil; un refus ne relit rien', async () => {
    const retrait = service.retirerLaPhoto();
    http.expectOne({ method: 'DELETE', url: PHOTO }).flush({});
    await tour();
    http.expectOne(MOI).flush(profil);
    await retrait;
    expect(service.profil()).toEqual(profil);
    const refus = service.retirerLaPhoto();
    http.expectOne({ method: 'DELETE', url: PHOTO }).flush({}, REFUS);
    await refus;
    expect(service.profil()).toEqual(profil);
  });
});
