import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { LigneCohorte, ServiceCohorte } from './service-cohorte';

/** Cohorte paginée : les filtres partent au serveur et remplacent la liste; chaque page remplace la précédente (ADR-0205). */
describe('ServiceCohorte', () => {
  let http: HttpTestingController;
  let service: ServiceCohorte;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceCohorte);
  });

  afterEach(() => http.verify());

  const COHORTE = urlApi('/api/tableau-bord/cohorte');
  const ligne = (identifiantEpisode: string, suiviInterrompu = false) =>
    ({ identifiantEpisode, suiviInterrompu }) as LigneCohorte;
  const page = (elements: LigneCohorte[], numeroPage = 0, total = elements.length, taillePage = 25) =>
    ({ elements, numeroPage, taillePage, total });
  const lecture = () => http.expectOne((requete) => requete.url === COHORTE);

  it('lit la première page des suivis actifs et suspendus, sans terme vide, et compte les interrompus', async () => {
    const fin = service.rafraichir();
    expect(service.enChargement()).toBeTrue();
    const requete = lecture();
    expect(requete.request.params.getAll('etats')).toEqual(['ACTIF', 'SUSPENDU']);
    expect(requete.request.params.has('terme')).toBeFalse();
    requete.flush(page([ligne('e-1'), ligne('e-2', true)], 0, 3, 2));
    await fin;

    expect(service.nombreCharges()).toBe(2);
    expect(service.nombreInterrompus()).toBe(1);
    expect(service.total()).toBe(3);
    expect(service.pages.nombreDePages()).toBe(1);
    expect(requete.request.params.get('taille')).toBe('10');
    expect(service.enChargement()).toBeFalse();
  });

  it('passe à la page suivante, qui remplace la précédente', async () => {
    const debut = service.rafraichir();
    lecture().flush(page([ligne('e-1')], 0, 12, 10));
    await debut;

    service.pages.allerA(1);
    const requete = lecture();
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([ligne('e-2')], 1, 12, 10));
    await tic();
    expect(service.elements().map((element) => element.identifiantEpisode)).toEqual(['e-2']);
    expect(service.pages.page()).toBe(1);

    service.pages.allerA(1);
    http.expectNone(COHORTE);
  });

  it('une recherche ou un filtre d’états repart de zéro et remplace la liste', async () => {
    service.rechercher('  tremblay ');
    const recherche = lecture();
    expect(recherche.request.params.get('terme')).toBe('tremblay');
    recherche.flush(page([ligne('e-1')]));
    await tic();

    service.filtrerParEtats(['DECES']);
    const filtre = lecture();
    expect(filtre.request.params.getAll('etats')).toEqual(['DECES']);
    expect(filtre.request.params.get('page')).toBe('0');
    filtre.flush(page([ligne('e-9')]));
    await tic();
    expect(service.elements().map((element) => element.identifiantEpisode)).toEqual(['e-9']);
    expect(service.etats()).toEqual(['DECES']);
    expect(service.termeRecherche()).toBe('  tremblay ');
  });

  it('un échec garde la liste affichée et rend la main', async () => {
    const debut = service.rafraichir();
    lecture().flush(page([ligne('e-1')]));
    await debut;
    const echec = service.rafraichir();
    lecture().flush(null, REFUS);
    await echec;
    expect(service.nombreCharges()).toBe(1);
    expect(service.enChargement()).toBeFalse();
  });
});
