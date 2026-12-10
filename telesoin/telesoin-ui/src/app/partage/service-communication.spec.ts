import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { LecturesDesMessages } from '../noyau/lectures-des-messages';
import { ServiceCommunication, VueMessage, VueRappel } from './service-communication';

/** Rappels et fil de messages d'un usager : jamais les messages d'un autre, et rien ne part à vide. */
describe('ServiceCommunication', () => {
  let http: HttpTestingController;
  let service: ServiceCommunication;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), ServiceCommunication] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceCommunication);
  });

  afterEach(() => http.verify());

  const MESSAGES = (usager = 'u-1') => urlApi(`/api/communication/usagers/${usager}/messages`);
  const RAPPELS = (usager = 'u-1') => urlApi(`/api/communication/usagers/${usager}/rappels`);
  const message = (identifiant: string, lu = true) => ({ identifiant, lu }) as VueMessage;
  const page = (elements: VueMessage[], numeroPage = 0, total = elements.length, taillePage = 20) =>
    ({ elements, numeroPage, taillePage, total });
  const lire = (adresse = MESSAGES()) =>
    http.expectOne((requete) => requete.method === 'GET' && requete.url === adresse);

  async function ouvrir(messages: ReturnType<typeof page>, rappels: Partial<VueRappel>[] = []): Promise<void> {
    const fin = service.ouvrir('u-1');
    http.expectOne(RAPPELS()).flush(rappels);
    lire().flush(messages);
    await fin;
  }

  it('ouvre rappels et messages ensemble, et en compte les retards et les non-lus', async () => {
    await ouvrir(page([message('m-1', false), message('m-2')], 0, 3, 2), [{ enRetard: true }, { enRetard: false }]);
    expect(service.rappels().length).toBe(2);
    expect(service.rappelsEnRetard()).toBe(1);
    expect(service.nonLus()).toBe(1);
    expect(service.nombreCharges()).toBe(2);
    expect(service.total()).toBe(3);
    expect(service.resteACharger()).toBeTrue();
  });

  it('vide le fil dès qu’un autre usager s’ouvre, avant même la réponse du serveur', async () => {
    await ouvrir(page([message('m-1')]));
    const autre = service.ouvrir('u 2');
    expect(service.messages()).toEqual([]);
    http.expectOne(RAPPELS('u%202')).flush(null, REFUS);
    lire(MESSAGES('u%202')).flush(null, REFUS);
    await autre;
    expect(service.rappels()).withContext('rappels refusés').toEqual([]);
    expect(service.messages()).toEqual([]);
    expect(service.enChargement()).toBeFalse();
  });

  it('charge la suite du fil sans doubler la requête, puis s’arrête', async () => {
    await ouvrir(page([message('m-1')], 0, 2, 1));
    const suite = service.chargerLaSuite();
    await service.chargerLaSuite();
    const requete = lire();
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([message('m-2')], 1, 2, 1));
    await suite;
    expect(service.messages().map((m) => m.identifiant)).toEqual(['m-1', 'm-2']);
    await service.chargerLaSuite();
    expect(service.resteACharger()).toBeFalse();
  });

  it('n’envoie ni sans usager ouvert, ni un texte vide', async () => {
    expect(await service.envoyer('Bonjour')).toBeFalse();
    await ouvrir(page([]));
    expect(await service.envoyer('   ')).toBeFalse();
  });

  it('envoie le texte nettoyé, puis relit le fil; un refus est rendu à l’écran', async () => {
    await ouvrir(page([]));
    const envoi = service.envoyer('  Bonjour ');
    expect(service.enEnvoi()).toBeTrue();
    const requete = http.expectOne({ method: 'POST', url: MESSAGES() });
    expect(requete.request.body).toEqual({ contenu: 'Bonjour' });
    requete.flush(null);
    await tic();
    lire().flush(page([message('m-1')]));
    expect(await envoi).toBeTrue();
    expect(service.nombreCharges()).toBe(1);

    const refuse = service.envoyer('Encore');
    http.expectOne({ method: 'POST', url: MESSAGES() }).flush(null, REFUS);
    expect(await refuse).toBeFalse();
    expect(service.enEnvoi()).toBeFalse();
  });

  it('marque un message lu et relit le fil; un refus ne relit rien', async () => {
    await ouvrir(page([message('m-1', false)]));
    const lecture = service.marquerLu('m-1');
    http.expectOne(urlApi('/api/communication/messages/m-1/lecture')).flush(null);
    await tic();
    lire().flush(page([message('m-1', true)]));
    await lecture;
    expect(service.nonLus()).toBe(0);

    const refuse = service.marquerLu('m-1');
    http.expectOne(urlApi('/api/communication/messages/m-1/lecture')).flush(null, REFUS);
    await refuse;
    expect(service.nombreCharges()).toBe(1);
  });

  it('sans usager ouvert, aucune lecture ne part après un marquage', async () => {
    const lecture = service.marquerLu('m-1');
    http.expectOne(urlApi('/api/communication/messages/m-1/lecture')).flush(null);
    await lecture;
    expect(service.messages()).toEqual([]);
  });

  describe('lecture du fil affiché', () => {
    const recu = (identifiant: string, auteur: string, lu = false) => ({ identifiant, auteur, lu }) as VueMessage;
    const LECTURE = (identifiant: string) => urlApi(`/api/communication/messages/${identifiant}/lecture`);

    it('consigne la lecture des seuls messages reçus, relit le fil une fois et prévient l’en-tête', async () => {
      const lectures = TestBed.inject(LecturesDesMessages);
      await ouvrir(page([recu('m-1', 'louise'), recu('m-2', 'inf.roy'), recu('m-3', 'louise', true), recu('m-4', 'proche')]));

      const lecture = service.marquerCommeLus('inf.roy');
      expect(service.marquerCommeLus('inf.roy')).withContext('une seule consignation à la fois').toBeDefined();
      http.expectOne(LECTURE('m-1')).flush(null);
      http.expectOne(LECTURE('m-4')).flush(null);
      http.expectNone(LECTURE('m-2'));
      await tic();
      lire().flush(page([recu('m-1', 'louise', true), recu('m-2', 'inf.roy'), recu('m-4', 'proche', true)]));
      await lecture;

      expect(lectures.consignees()).toBe(1);
      expect(service.messages().filter((m) => !m.lu).map((m) => m.identifiant)).toEqual(['m-2']);
    });

    it('rien à lire : aucune requête; tout refusé : ni relecture ni signal', async () => {
      const lectures = TestBed.inject(LecturesDesMessages);
      await ouvrir(page([recu('m-1', 'inf.roy'), recu('m-2', 'louise', true)]));
      await service.marquerCommeLus('inf.roy');
      http.expectNone(LECTURE('m-1'));

      await ouvrir(page([recu('m-3', 'louise')]));
      const refusee = service.marquerCommeLus('inf.roy');
      http.expectOne(LECTURE('m-3')).flush(null, REFUS);
      await refusee;
      expect(lectures.consignees()).toBe(0);
    });

    it('un marquage manuel prévient aussi l’en-tête', async () => {
      const lectures = TestBed.inject(LecturesDesMessages);
      await ouvrir(page([message('m-1', false)]));
      const lecture = service.marquerLu('m-1');
      http.expectOne(LECTURE('m-1')).flush(null);
      await tic();
      lire().flush(page([message('m-1', true)]));
      await lecture;
      expect(lectures.consignees()).toBe(1);
    });
  });
});
