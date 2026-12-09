import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServiceQuestionnaires } from './service-questionnaires';

/** DYN-07 : destination d'un formulaire et champ tiré d'un référentiel, côté éditeur. */
describe('Service des questionnaires — formulaires dynamiques', () => {
  let service: ServiceQuestionnaires;
  let http: HttpTestingController;
  let notifications: Notifications;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceQuestionnaires);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function rouvrir(): void {
    http.expectOne((r) => r.url === urlApi('/api/questionnaires')).flush({
      elements: [],
      numeroPage: 0,
      taillePage: 20,
      total: 0,
    });
  }

  async function laisserPasser(): Promise<void> {
    for (let tour = 0; tour < 5; tour++) {
      await Promise.resolve();
    }
  }

  it('charge les référentiels utilisables, et n’en montre aucun si l’accès est refusé', async () => {
    const rafraichi = service.rafraichir();
    http.expectOne((r) => r.url === urlApi('/api/questionnaires')).flush({
      elements: [],
      numeroPage: 0,
      taillePage: 20,
      total: 0,
    });
    http.expectOne(urlApi('/api/questionnaires/types-de-question')).flush([]);
    http.expectOne(urlApi('/api/questionnaires/series')).flush([]);
    http.expectOne(urlApi('/api/questionnaires/provenances')).flush([]);
    http.expectOne(urlApi('/api/questionnaires/referentiels')).flush([{ type: 'type-d-intervention', libelle: 'Types d’intervention' }]);
    await rafraichi;
    expect(service.referentiels()).toEqual([{ type: 'type-d-intervention', libelle: 'Types d’intervention' }]);

    const refuse = service.rafraichir();
    http.expectOne((r) => r.url === urlApi('/api/questionnaires')).flush({
      elements: [],
      numeroPage: 0,
      taillePage: 20,
      total: 0,
    });
    http.expectOne(urlApi('/api/questionnaires/types-de-question')).flush([]);
    http.expectOne(urlApi('/api/questionnaires/series')).flush([]);
    http.expectOne(urlApi('/api/questionnaires/provenances')).flush([]);
    http.expectOne(urlApi('/api/questionnaires/referentiels')).flush('refus', {
      status: 403,
      statusText: 'Forbidden',
    });
    await refuse;
    expect(service.referentiels()).toEqual([]);
  });

  for (const [destination, annonce] of [
    ['INTERVENANT', "formulaire de l'intervenant"],
    ['USAGER', "questionnaire de l'usager"],
  ] as const) {
    it(`destine le brouillon (${destination}) puis le rouvre`, async () => {
      const destine = service.destiner('EVAL', destination);
      const appel = http.expectOne(urlApi('/api/questionnaires/EVAL/destination'));
      expect(appel.request.method).toBe('PUT');
      expect(appel.request.body).toEqual({ destination });
      appel.flush(null);
      await laisserPasser();
      rouvrir();
      await laisserPasser();
      http.expectOne(urlApi('/api/questionnaires/EVAL')).flush({});
      http.expectOne(urlApi('/api/questionnaires/EVAL/versions')).flush([]);
      expect(await destine).toBeTrue();
      expect(notifications.succes).toHaveBeenCalledWith(jasmine.stringContaining(annonce));
    });
  }

  it('ajoute une question tirée d’un référentiel; un refus laisse le brouillon tel quel', async () => {
    const champ = {
      codeQuestion: 'MODALITE',
      libelle: 'Modalité',
      typeDeReferentiel: 'type-d-intervention',
      obligatoire: true,
    };
    const insere = service.insererUnReferentiel('EVAL', champ);
    const appel = http.expectOne(urlApi('/api/questionnaires/EVAL/champs-referentiel'));
    expect(appel.request.body).toEqual(champ);
    appel.flush({ identifiant: '2', message: 'ok' });
    await laisserPasser();
    rouvrir();
    await laisserPasser();
    http.expectOne(urlApi('/api/questionnaires/EVAL')).flush({});
    http.expectOne(urlApi('/api/questionnaires/EVAL/versions')).flush([]);
    expect(await insere).toBeTrue();

    const refuse = service.insererUnReferentiel('EVAL', champ);
    http.expectOne(urlApi('/api/questionnaires/EVAL/champs-referentiel'))
      .flush('refus', { status: 422, statusText: 'x' });
    expect(await refuse).toBeFalse();
  });
});
