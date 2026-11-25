import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { LigneFile } from '../../partage/modeles';
import { ServiceAlertes } from './service-alertes';

/** File d'alertes : indicateurs de la file entière, filtre au serveur, et un échec ne vide jamais la file. */
describe('ServiceAlertes', () => {
  let http: HttpTestingController;
  let service: ServiceAlertes;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceAlertes);
  });

  afterEach(() => http.verify());

  const FILE = urlApi('/api/tableau-bord/alertes');
  const ligne = (identifiant: string, escaladeRequise = false) => ({ identifiant, escaladeRequise }) as LigneFile;
  const reponse = (elements: LigneFile[], numeroPage = 0, total = elements.length, taillePage = 10) => ({
    page: { elements, numeroPage, taillePage, total },
    indicateurs: { total, prioritaires: 40, nonConsultees: 7, anciennetePlusVieilleMinutes: 90 },
  });
  const lecture = () => http.expectOne((requete) => requete.url === FILE);

  async function charger(corps: ReturnType<typeof reponse>): Promise<void> {
    const fin = service.rafraichir();
    lecture().flush(corps);
    await fin;
  }

  it('affiche les indicateurs du serveur, non ceux de la page chargée', async () => {
    await charger(reponse([ligne('a-1', true), ligne('a-2')], 0, 50, 2));
    expect(service.nombreTotal()).toBe(50);
    expect(service.nombreCritiques()).toBe(40);
    expect(service.nombreNonConsultees()).toBe(7);
    expect(service.anciennetePlusVieilleMinutes()).toBe(90);
    expect(service.nombreEscalades()).toBe(1);
    expect(service.nombreCharges()).toBe(2);
    expect(service.resteACharger()).toBeTrue();
  });

  it('ajoute la tranche suivante sans la demander deux fois, puis s’arrête', async () => {
    await charger(reponse([ligne('a-1')], 0, 2, 1));
    const suite = service.chargerLaSuite();
    expect(service.enChargement()).toBeTrue();
    await service.chargerLaSuite();
    const requete = lecture();
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(reponse([ligne('a-2')], 1, 2, 1));
    await suite;
    expect(service.elements().map((a) => a.identifiant)).toEqual(['a-1', 'a-2']);
    await service.chargerLaSuite();
    expect(service.resteACharger()).toBeFalse();
  });

  it('filtre par niveau au serveur; « TOUS » ne filtre rien', async () => {
    service.filtrerParNiveau('CRITIQUE');
    let requete = lecture();
    expect(requete.request.params.get('niveaux')).toBe('CRITIQUE');
    requete.flush(reponse([]));
    await tic();
    expect(service.niveauSelectionne()).toBe('CRITIQUE');
    service.filtrerParNiveau('TOUS');
    requete = lecture();
    expect(requete.request.params.has('niveaux')).toBeFalse();
    requete.flush(reponse([]));
    await tic();
  });

  it('un échec de lecture garde la file sous les yeux', async () => {
    await charger(reponse([ligne('a-1')]));
    const echec = service.rafraichir();
    lecture().flush(null, REFUS);
    await echec;
    expect(service.nombreCharges()).toBe(1);
    expect(service.enChargement()).toBeFalse();
  });

  it('marquer consultée est silencieux, accepté ou refusé, et ne relit pas la file', async () => {
    const notifications = TestBed.inject(Notifications);
    for (const refus of [undefined, REFUS]) {
      const fin = service.marquerConsultee('a-1');
      http.expectOne(urlApi('/api/alertes/a-1/consultation')).flush(null, refus);
      await fin;
    }
    expect(notifications.messages()).toEqual([]);
  });

  const GESTES: readonly [string, (s: ServiceAlertes) => Promise<void>, unknown, string][] = [
    ['prise-en-charge', (s) => s.prendreEnCharge('a-1'), {}, 'Alerte prise en charge'],
    ['fermeture', (s) => s.fermer('a-1', 'd-1', 'note'), { disposition: 'd-1', note: 'note' }, 'Alerte fermée'],
    ['escalade', (s) => s.escalader('a-1', 'motif'), { justification: 'motif' }, 'Alerte escaladée'],
  ];
  for (const [action, geste, corps, confirmation] of GESTES) {
    it(`${action} : confirme et relit; un refus ne confirme ni ne relit`, async () => {
      const succes = spyOn(TestBed.inject(Notifications), 'succes');
      const fin = geste(service);
      const requete = http.expectOne(urlApi(`/api/alertes/a-1/${action}`));
      expect(requete.request.body).toEqual(corps);
      requete.flush(null);
      await tic();
      lecture().flush(reponse([]));
      await fin;
      expect(succes).toHaveBeenCalledOnceWith(confirmation);

      const refuse = geste(service);
      http.expectOne(urlApi(`/api/alertes/a-1/${action}`)).flush(null, REFUS);
      await refuse;
      expect(succes).toHaveBeenCalledTimes(1);
    });
  }
});
