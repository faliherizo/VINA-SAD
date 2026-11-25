import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServiceObjetsConnectes, VueAppairage } from './service-objets-connectes';

/** Catalogue, appairages et diagnostic : chaque geste relit les appairages et le diagnostic ouvert. */
describe('ServiceObjetsConnectes', () => {
  let http: HttpTestingController;
  let service: ServiceObjetsConnectes;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceObjetsConnectes);
  });

  afterEach(() => http.verify());

  const MODELES = urlApi('/api/objets-connectes/modeles');
  const APPAIRAGES = urlApi('/api/objets-connectes/appairages');
  const TRAMES = urlApi('/api/objets-connectes/trames');
  const TRAME = { numeroDeSerie: 'OXY-1', codeModele: 'OXY', chargeHexadecimale: '0A', champs: { a: '1' },
    recueA: '2026-11-20T10:00:00Z' };
  const appairage = (numeroDeSerie: string, actif = true) => ({ numeroDeSerie, actif }) as VueAppairage;
  const page = <T>(elements: T[], numeroPage = 0, total = elements.length, taillePage = 25) =>
    ({ elements, numeroPage, taillePage, total });
  const lire = (url: string) => http.expectOne((r) => r.method === 'GET' && r.url === url);

  async function charger(appairages: ReturnType<typeof page<VueAppairage>>): Promise<void> {
    const fin = service.rafraichir();
    lire(MODELES).flush([{ code: 'OXY' }]);
    lire(APPAIRAGES).flush(appairages);
    await fin;
  }

  it('lit catalogue et appairages, et compte les actifs', async () => {
    await charger(page([appairage('A'), appairage('B', false)], 0, 3, 2));
    expect(service.catalogue().length).toBe(1);
    expect(service.appareilsActifs()).toBe(1);
    expect(service.nombreCharges()).toBe(2);
    expect(service.total()).toBe(3);
    expect(service.resteACharger()).toBeTrue();
  });

  it('charge la suite une seule fois, puis s’arrête; un échec garde la liste', async () => {
    await charger(page([appairage('A')], 0, 2, 1));
    const suite = service.chargerLaSuite();
    expect(service.enChargement()).toBeTrue();
    await service.chargerLaSuite();
    const requete = lire(APPAIRAGES);
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(null, REFUS);
    await suite;
    expect(service.elements()).toEqual([appairage('A')]);
    expect(service.enChargement()).toBeFalse();

    const reprise = service.chargerLaSuite();
    lire(APPAIRAGES).flush(page([appairage('B')], 1, 2, 1));
    await reprise;
    await service.chargerLaSuite();
    expect(service.nombreCharges()).toBe(2);
  });

  it('le filtre « sans téléphone » part au serveur; un catalogue refusé se vide', async () => {
    service.basculerSansTelephone();
    const requete = lire(MODELES);
    expect(requete.request.params.get('sansTelephone')).toBe('true');
    requete.flush([{ code: 'OXY' }]);
    await tic();
    expect(service.sansTelephone()).toBeTrue();

    service.basculerSansTelephone();
    const sansFiltre = lire(MODELES);
    expect(sansFiltre.request.params.has('sansTelephone')).toBeFalse();
    sansFiltre.flush(null, REFUS);
    await tic();
    expect(service.catalogue()).toEqual([]);
  });

  it('appaire et clôt avec motif, en annonçant; un refus n’annonce ni ne relit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const appaire = service.appairer('OXY-1', 'OXY', 'u-1');
    const requete = http.expectOne({ method: 'POST', url: APPAIRAGES });
    expect(requete.request.body).toEqual({ numeroDeSerie: 'OXY-1', codeModele: 'OXY', usager: 'u-1' });
    requete.flush(null);
    await tic();
    lire(APPAIRAGES).flush(page([appairage('OXY-1')]));
    expect(await appaire).toBeTrue();

    const clos = service.clore('OXY/1', 'perte');
    const cloture = http.expectOne(`${APPAIRAGES}/OXY%2F1/cloture`);
    expect(cloture.request.body).toEqual({ motif: 'perte' });
    cloture.flush(null, REFUS);
    expect(await clos).toBeFalse();
    expect(succes).toHaveBeenCalledOnceWith('Appareil OXY-1 connecté au dossier.');
  });

  it('inspecte un appareil, ou tous; un refus vide le diagnostic', async () => {
    const un = service.inspecter('OXY-1');
    const requete = lire(TRAMES);
    expect(requete.request.params.get('numeroDeSerie')).toBe('OXY-1');
    requete.flush(page([{ numeroDeSerie: 'OXY-1' }]));
    await un;
    expect(service.inspecte()).toBe('OXY-1');
    expect(service.trames().length).toBe(1);

    const tous = service.inspecter(null);
    const sans = lire(TRAMES);
    expect(sans.request.params.has('numeroDeSerie')).toBeFalse();
    sans.flush(null, REFUS);
    await tous;
    expect(service.trames()).toEqual([]);
  });

  it('simule, puis dépose la trame telle quelle et rafraîchit le diagnostic ouvert', async () => {
    expect(await service.deposerLaSimulation()).withContext('rien à déposer').toBeFalse();
    const simulee = service.simuler('OXY-1', 'OXY', 94);
    const requete = http.expectOne(urlApi('/api/objets-connectes/simulation'));
    expect(requete.request.body).toEqual({ numeroDeSerie: 'OXY-1', codeModele: 'OXY', valeur: 94 });
    requete.flush(TRAME);
    await simulee;
    expect(service.simulation()).toEqual(TRAME);
    const inspection = service.inspecter('OXY-1');
    lire(TRAMES).flush(page([]));
    await inspection;

    const depot = service.deposerLaSimulation();
    const envoi = http.expectOne({ method: 'POST', url: TRAMES });
    expect(envoi.request.body).toEqual({ numeroDeSerie: 'OXY-1', codeModele: 'OXY', chargeHexadecimale: '0A',
      champs: { a: '1' } });
    envoi.flush(null);
    await tic();
    lire(APPAIRAGES).flush(page([]));
    await tic();
    lire(TRAMES).flush(page([{ numeroDeSerie: 'OXY-1' }]));
    expect(await depot).toBeTrue();
    expect(service.trames().length).toBe(1);

    const echec = service.simuler('OXY-1', 'OXY', 1);
    http.expectOne(urlApi('/api/objets-connectes/simulation')).flush(null, REFUS);
    await echec;
    expect(service.simulation()).withContext('une simulation refusée n’en laisse pas une autre à déposer').toBeNull();
  });
});
