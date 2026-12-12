import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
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
    connecter('inf.roy', 'ROLE_TS_INTERVENANT');
  });

  function connecter(identifiant: string, role: Role): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant, nomAffichage: identifiant, etablissement: 'SQ-CN', nomEtablissement: 'CISSS', roles: [role],
    });
  }

  afterEach(() => http.verify());

  const MESSAGES = (usager = 'u-1') => urlApi(`/api/communication/usagers/${usager}/messages`);
  const RAPPELS = (usager = 'u-1') => urlApi(`/api/communication/usagers/${usager}/rappels`);
  const message = (identifiant: string, lu = true) => ({ identifiant, lu, auteur: 'louise', roleAuteur: 'USAGER' }) as VueMessage;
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
    expect(service.total()).toBe(3);
    expect(service.pages.nombreDePages()).toBe(1);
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

  it('passe à la page suivante du fil, qui remplace la précédente', async () => {
    await ouvrir(page([message('m-1')], 0, 12, 10));
    service.pages.allerA(1);
    const requete = lire();
    expect(requete.request.params.get('page')).toBe('1');
    expect(requete.request.params.get('taille')).toBe('10');
    requete.flush(page([message('m-2')], 1, 12, 10));
    await tic();
    expect(service.messages().map((m) => m.identifiant)).toEqual(['m-2']);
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
    expect(service.messages().length).toBe(1);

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
    expect(service.messages().length).toBe(1);
  });

  it('sans usager ouvert, aucune lecture ne part après un marquage', async () => {
    const lecture = service.marquerLu('m-1');
    http.expectOne(urlApi('/api/communication/messages/m-1/lecture')).flush(null);
    await lecture;
    expect(service.messages()).toEqual([]);
  });

  describe('lecture du fil affiché', () => {
    const recu = (identifiant: string, auteur: string, lu = false, roleAuteur: VueMessage['roleAuteur'] = 'USAGER') =>
      ({ identifiant, auteur, lu, roleAuteur }) as VueMessage;
    const LECTURE = (identifiant: string) => urlApi(`/api/communication/messages/${identifiant}/lecture`);

    it('consigne la lecture des seuls messages de l’autre côté, relit le fil une fois et prévient l’en-tête', async () => {
      const lectures = TestBed.inject(LecturesDesMessages);
      await ouvrir(page([recu('m-1', 'louise'), recu('m-2', 'inf.roy', false, 'INTERVENANT'), recu('m-3', 'louise', true),
        recu('m-4', 'proche', false, 'PROCHE_AIDANT'), recu('m-5', 'inf.gagnon', false, 'INTERVENANT')]));

      const lecture = service.marquerCommeLus();
      expect(service.marquerCommeLus()).withContext('une seule consignation à la fois').toBeDefined();
      http.expectOne(LECTURE('m-1')).flush(null);
      http.expectOne(LECTURE('m-4')).flush(null);
      http.expectNone(LECTURE('m-2'));
      http.expectNone(LECTURE('m-5'));
      await tic();
      lire().flush(page([recu('m-1', 'louise', true), recu('m-2', 'inf.roy', false, 'INTERVENANT'),
        recu('m-4', 'proche', true, 'PROCHE_AIDANT')]));
      await lecture;

      expect(lectures.consignees()).toBe(1);
      expect(service.messages().filter((m) => !m.lu).map((m) => m.identifiant)).toEqual(['m-2']);
    });

    it('rien à lire : aucune requête; tout refusé : ni relecture ni signal', async () => {
      const lectures = TestBed.inject(LecturesDesMessages);
      await ouvrir(page([recu('m-1', 'inf.roy', false, 'INTERVENANT'), recu('m-2', 'louise', true)]));
      await service.marquerCommeLus();
      http.expectNone(LECTURE('m-1'));

      await ouvrir(page([recu('m-3', 'louise')]));
      const refusee = service.marquerCommeLus();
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

  describe('les deux côtés du fil (US-633)', () => {
    const de = (auteur: string, roleAuteur: VueMessage['roleAuteur'], lu = false) =>
      ({ identifiant: auteur, auteur, roleAuteur, lu }) as VueMessage;

    it('pour l’infirmière, seul ce qu’écrivent l’usager et son proche est à lire; le reste porte l’accusé', () => {
      expect(service.aLire(de('louise', 'USAGER'))).toBeTrue();
      expect(service.aLire(de('proche', 'PROCHE_AIDANT'))).toBeTrue();
      expect(service.aLire(de('louise', 'USAGER', true))).withContext('déjà lu').toBeFalse();
      expect(service.aLire(de('inf.gagnon', 'INTERVENANT'))).withContext('une collègue').toBeFalse();
      expect(service.aLire(de('milieu', 'PERSONNEL_MILIEU_VIE'))).toBeFalse();
      expect(service.deMonCote(de('inf.gagnon', 'INTERVENANT'))).toBeTrue();
      expect(service.deMonCote(de('louise', 'USAGER'))).toBeFalse();
    });

    it('pour l’usager, ce qu’écrit l’équipe est à lire, jamais ce qu’écrit son proche', () => {
      connecter('louise', 'ROLE_TS_USAGER');
      expect(service.aLire(de('inf.roy', 'INTERVENANT'))).toBeTrue();
      expect(service.aLire(de('proche', 'PROCHE_AIDANT'))).toBeFalse();
      expect(service.aLire(de('louise', 'USAGER'))).withContext('le sien').toBeFalse();
      expect(service.deMonCote(de('proche', 'PROCHE_AIDANT'))).toBeTrue();
    });
  });
});
