import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { FAMILLES, LigneParc, ServiceParc } from './service-parc';

/** Parc : filtres au serveur, transitions arbitrées par le serveur, et relecture après chaque geste accepté. */
describe('ServiceParc', () => {
  let http: HttpTestingController;
  let service: ServiceParc;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceParc);
  });

  afterEach(() => http.verify());

  const PARC = urlApi('/api/parc');
  const COMPTEURS = urlApi('/api/parc/compteurs');
  const MODELES = urlApi('/api/objets-connectes/modeles');
  const appareil = (numeroDeSerie: string) => ({ numeroDeSerie }) as LigneParc;
  const page = (elements: LigneParc[], numeroPage = 0, total = elements.length, taillePage = 25) =>
    ({ elements, numeroPage, taillePage, total });
  const lire = () => http.expectOne((r) => r.method === 'GET' && r.url === PARC);
  const relecture = async (corps = page([])): Promise<void> => {
    await tic();
    lire().flush(corps);
    http.expectOne(COMPTEURS).flush({ total: 1 });
    await tic();
  };

  it('lit l’inventaire et ses compteurs; des compteurs refusés ne s’inventent pas', async () => {
    const fin = service.rafraichir();
    expect(service.enChargement()).toBeTrue();
    await relecture(page([appareil('A')], 0, 2, 1));
    await fin;
    expect(service.compteurs()?.total).toBe(1);
    expect(service.total()).toBe(2);
    expect(service.nombreCharges()).toBe(1);
    expect(service.resteACharger()).toBeTrue();

    const refuse = service.rafraichir();
    lire().flush(null, REFUS);
    http.expectOne(COMPTEURS).flush(null, REFUS);
    await refuse;
    expect(service.compteurs()).toBeNull();
    expect(service.elements()).withContext('l’inventaire affiché reste').toEqual([appareil('A')]);
    expect(service.enChargement()).toBeFalse();
  });

  it('charge la suite une seule fois, puis s’arrête', async () => {
    const debut = service.rafraichir();
    await relecture(page([appareil('A')], 0, 2, 1));
    await debut;
    const suite = service.chargerLaSuite();
    await service.chargerLaSuite();
    const requete = lire();
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([appareil('B')], 1, 2, 1));
    await suite;
    expect(service.elements()).toEqual([appareil('A'), appareil('B')]);
    await service.chargerLaSuite();
    expect(service.resteACharger()).toBeFalse();
  });

  it('cumule les filtres d’état et de famille, et les retire', async () => {
    service.filtrerParEtat('PERDU');
    expect(lire().request.params.get('etat')).toBe('PERDU');
    service.filtrerParFamille('BALANCE');
    const cumul = lire();
    expect([cumul.request.params.get('etat'), cumul.request.params.get('famille')]).toEqual(['PERDU', 'BALANCE']);
    service.filtrerParEtat(null);
    expect(lire().request.params.has('etat')).toBeFalse();
    expect([service.etat(), service.famille()]).toEqual([null, 'BALANCE']);
  });

  it('lit le catalogue des modèles une fois; son absence n’empêche rien et se retente', async () => {
    const refuse = service.chargerLesModeles();
    http.expectOne(MODELES).flush(null, REFUS);
    await refuse;
    expect(service.modeles()).toEqual([]);
    const lu = service.chargerLesModeles();
    http.expectOne(MODELES).flush([{ code: 'OXY' }]);
    await lu;
    await service.chargerLesModeles();
    http.expectNone(MODELES);
    expect(service.modeles().length).toBe(1);
  });

  const GESTES: readonly [string, (s: ServiceParc) => Promise<boolean>, string, unknown, string][] = [
    ['entrer en parc', (s) => s.entrerEnParc('A/1', 'BALANCE', 'W'), '',
      { numeroDeSerie: 'A/1', famille: 'BALANCE', modele: 'W' }, 'Appareil A/1 entré en parc.'],
    ['attribuer', (s) => s.attribuer('A/1', 'u-1'), '/A%2F1/attribution', { usager: 'u-1' }, 'Appareil A/1 attribué.'],
    ['activer', (s) => s.activer('A/1'), '/A%2F1/activation', {}, 'Appareil activé au domicile.'],
    ['désinfecter', (s) => s.desinfecter('A/1'), '/A%2F1/desinfection', {}, 'Appareil mis en désinfection.'],
    ['remettre en stock', (s) => s.remettreEnStock('A/1'), '/A%2F1/remise-en-stock', {}, 'Appareil remis en réserve.'],
    ['signaler un défaut', (s) => s.signalerUnDefaut('A/1', 'm'), '/A%2F1/defaut', { motif: 'm' }, 'Défaut signalé.'],
    ['récupérer', (s) => s.recuperer('A/1', 'm'), '/A%2F1/recuperation', { motif: 'm' }, 'Récupération demandée.'],
  ];
  for (const [nom, geste, suffixe, corps, confirmation] of GESTES) {
    it(`${nom} : annonce et relit; une transition refusée laisse l’inventaire`, async () => {
      const succes = spyOn(TestBed.inject(Notifications), 'succes');
      const fin = geste(service);
      const requete = http.expectOne({ method: 'POST', url: PARC + suffixe });
      expect(requete.request.body).toEqual(corps);
      requete.flush(null);
      await relecture();
      expect(await fin).toBeTrue();
      expect(succes).toHaveBeenCalledOnceWith(confirmation);

      const refuse = geste(service);
      http.expectOne({ method: 'POST', url: PARC + suffixe }).flush(null, REFUS);
      expect(await refuse).toBeFalse();
      expect(succes).toHaveBeenCalledTimes(1);
    });
  }

  it('propose chaque famille une seule fois, avec son libellé', () => {
    expect(new Set(FAMILLES().map((famille) => famille.code)).size).toBe(FAMILLES().length);
    expect(FAMILLES().every((famille) => famille.libelle.trim().length > 0)).toBeTrue();
  });
});
