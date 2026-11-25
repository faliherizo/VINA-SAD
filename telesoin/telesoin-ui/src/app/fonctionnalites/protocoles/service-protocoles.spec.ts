import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { NIVEAUX, PARAMETRES, ServiceProtocoles, TYPES_DE_REGLE, VueBrouillon } from './service-protocoles';

/** Protocoles (AD-15) : enregistrer n'est pas publier, et un aperçu ne survit pas à une modification. */
describe('ServiceProtocoles', () => {
  let http: HttpTestingController;
  let service: ServiceProtocoles;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceProtocoles);
  });

  afterEach(() => http.verify());

  const PROTOCOLES = urlApi('/api/protocoles');
  const brouillon = (code: string) =>
    ({ code, libelle: 'L', parametres: [], regles: [], questionnaires: ['Q'] }) as unknown as VueBrouillon;
  const page = (elements: VueBrouillon[], numeroPage = 0, total = elements.length, taillePage = 25) =>
    ({ elements, numeroPage, taillePage, total });
  const lire = () => http.expectOne((r) => r.method === 'GET' && r.url === PROTOCOLES);
  const ouverture = async (): Promise<void> => {
    await tic();
    http.expectOne({ method: 'GET', url: `${PROTOCOLES}/P%2F1` }).flush(brouillon('P/1'));
    http.expectOne(`${PROTOCOLES}/P%2F1/versions`).flush([{ numeroVersion: 1 }]);
    await tic();
  };

  async function simuler(): Promise<void> {
    const fin = service.simuler('P/1', 30);
    expect(service.enSimulation()).toBeTrue();
    const requete = http.expectOne((r) => r.url === `${PROTOCOLES}/P%2F1/simulation`);
    expect(requete.request.params.get('jours')).toBe('30');
    requete.flush({ declenchements: 3 });
    await fin;
  }

  it('lit la liste et sa suite, une seule fois, et garde la liste sur un échec', async () => {
    const debut = service.rafraichir();
    expect(service.enChargement()).toBeTrue();
    lire().flush(page([brouillon('A')], 0, 2, 1));
    await debut;
    const suite = service.chargerLaSuite();
    await service.chargerLaSuite();
    lire().flush(null, REFUS);
    await suite;
    expect(service.nombreCharges()).toBe(1);
    expect(service.resteACharger()).toBeTrue();
    const reprise = service.chargerLaSuite();
    lire().flush(page([brouillon('B')], 1, 2, 1));
    await reprise;
    await service.chargerLaSuite();
    expect(service.elements().map((b) => b.code)).toEqual(['A', 'B']);
    expect(service.total()).toBe(2);
  });

  it('ouvre le brouillon et ses versions, puis ferme tout', async () => {
    const fin = service.ouvrir('P/1');
    await ouverture();
    await fin;
    expect(service.brouillon()?.code).toBe('P/1');
    expect(service.versions().length).toBe(1);
    await simuler();
    service.fermer();
    expect([service.brouillon(), service.versions(), service.apercu()]).toEqual([null, [], null]);
  });

  it('une ouverture refusée ne laisse pas le protocole précédent affiché', async () => {
    const fin = service.ouvrir('P/1');
    await ouverture();
    await fin;
    const refuse = service.ouvrir('Z');
    http.expectOne(`${PROTOCOLES}/Z`).flush(null, REFUS);
    http.match(`${PROTOCOLES}/Z/versions`);
    await refuse;
    expect(service.brouillon()).toBeNull();
    expect(service.versions()).toEqual([]);
  });

  it('crée, relit la liste et ouvre; un refus ne fait rien de cela', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.creer('P/1', 'Libellé');
    const requete = http.expectOne({ method: 'POST', url: PROTOCOLES });
    expect(requete.request.body).toEqual({ code: 'P/1', libelle: 'Libellé' });
    requete.flush(null);
    await tic();
    lire().flush(page([brouillon('P/1')]));
    await ouverture();
    expect(await fin).toBeTrue();
    expect(service.brouillon()?.code).toBe('P/1');

    const refuse = service.creer('P/1', 'Libellé');
    http.expectOne({ method: 'POST', url: PROTOCOLES }).flush(null, REFUS);
    expect(await refuse).toBeFalse();
    expect(succes).toHaveBeenCalledTimes(1);
  });

  it('enregistrer périme l’aperçu; un refus le garde', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const contenu = { libelle: 'N', parametres: [], regles: [], questionnaires: ['Q'] };
    await simuler();
    const refuse = service.enregistrer('P/1', contenu);
    http.expectOne({ method: 'PUT', url: `${PROTOCOLES}/P%2F1` }).flush(null, REFUS);
    expect(await refuse).toBeFalse();
    expect(service.apercu()?.declenchements).toBe(3);
    expect(succes).not.toHaveBeenCalled();

    const fin = service.enregistrer('P/1', contenu);
    const requete = http.expectOne({ method: 'PUT', url: `${PROTOCOLES}/P%2F1` });
    expect(requete.request.body).toEqual(contenu);
    requete.flush(null);
    await ouverture();
    expect(await fin).toBeTrue();
    expect(service.apercu()).toBeNull();
  });

  it('une simulation refusée retire l’aperçu précédent', async () => {
    await simuler();
    const refuse = service.simuler('P/1', 30);
    http.expectOne((r) => r.url === `${PROTOCOLES}/P%2F1/simulation`).flush(null, REFUS);
    await refuse;
    expect(service.apercu()).toBeNull();
    expect(service.enSimulation()).toBeFalse();
  });

  it('publie, l’annonce et rouvre; un refus n’annonce rien', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.publier('P/1');
    http.expectOne({ method: 'POST', url: `${PROTOCOLES}/P%2F1/publication` }).flush(null);
    await ouverture();
    expect(await fin).toBeTrue();
    const refuse = service.publier('P/1');
    http.expectOne(`${PROTOCOLES}/P%2F1/publication`).flush(null, REFUS);
    expect(await refuse).toBeFalse();
    expect(succes).toHaveBeenCalledTimes(1);
  });

  it('propose chaque valeur de saisie une seule fois', () => {
    for (const liste of [PARAMETRES(), NIVEAUX(), TYPES_DE_REGLE()]) {
      expect(new Set(liste.map((option) => option.code)).size).toBe(liste.length);
    }
  });
});
