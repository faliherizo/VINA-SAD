import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Choix, ServiceOrganisation, choixProposes } from './service-organisation';

/**
 * Organisation du réseau (critères 1.2 et 1.3) : chaque écriture relit la structure, territoires et
 * unités se désactivent par la même adresse qui les décrit, et une valeur déjà retenue reste proposée.
 */
describe('Organisation du réseau', () => {
  let service: ServiceOrganisation;
  let http: HttpTestingController;

  const territoires = urlApi('/api/organisation/territoires');
  const points = urlApi('/api/organisation/points-de-service');
  const equipes = urlApi('/api/organisation/equipes');
  const miennes = urlApi('/api/organisation/mes-equipes');
  const territoire = { code: 'LA-BAIE', libelle: 'La Baie-des-Chaleurs', pointsDeService: 1, actif: true };
  const unite = { code: 'U-1', codeTerritoire: 'LA-BAIE', libelle: 'Unité 1', equipes: 0, actif: true, services: [] };
  const equipe = { identifiant: 'e1', codePointDeService: 'U-1', libelle: 'Équipe', membres: ['a'], active: true };

  /** Répond à la relecture qui suit toute écriture. */
  async function relire(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    http.expectOne(territoires).flush([territoire]);
    http.expectOne(points).flush([unite]);
    http.expectOne(equipes).flush([equipe]);
    http.expectOne(miennes).flush([]);
  }

  async function ecrire(action: Promise<void>, methode: string, url: string, corps?: unknown): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    const requete = http.expectOne((r) => r.url === urlApi(url) && r.method === methode);
    if (corps !== undefined) expect(requete.request.body).toEqual(corps);
    requete.flush({});
    await relire();
    await action;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceOrganisation);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('charge la structure et dit quand il charge', async () => {
    const chargement = service.charger();
    expect(service.enChargement()).toBeTrue();
    await relire();
    await chargement;
    expect(service.enChargement()).toBeFalse();
    expect(service.territoires()).toEqual([territoire]);
    expect(service.pointsDeService()).toEqual([unite]);
    expect(service.equipes()).toEqual([equipe]);
    expect(service.mesEquipes()).toEqual([]);
  });

  it('cesse de charger même si la lecture échoue', async () => {
    const chargement = service.charger();
    http.expectOne(territoires).flush('panne', { status: 503, statusText: 'Indisponible' });
    http.match(() => true).forEach((r) => r.flush([]));
    await expectAsync(chargement).toBeRejected();
    expect(service.enChargement()).toBeFalse();
  });

  it('crée, modifie, désactive — et relit chaque fois', async () => {
    await ecrire(service.creerUnTerritoire('LA-BAIE', 'Baie'), 'POST', '/api/organisation/territoires', {
      code: 'LA-BAIE', libelle: 'Baie',
    });
    await ecrire(service.modifierUnTerritoire('LA BAIE', 'Baie', false), 'PUT',
      '/api/organisation/territoires/LA%20BAIE', { libelle: 'Baie', actif: false });
    await ecrire(service.creerUnPointDeService({ code: 'U-1', codeTerritoire: 'LA-BAIE', libelle: 'U' }),
      'POST', '/api/organisation/points-de-service');
    const description = { libelle: 'U', adresse: null, type: 't', services: ['s'], actif: true };
    await ecrire(service.modifierUnPointDeService('U-1', description), 'PUT',
      '/api/organisation/points-de-service/U-1', description);
    await ecrire(service.constituerUneEquipe({ codePointDeService: 'U-1', libelle: 'E', membres: ['a'] }),
      'POST', '/api/organisation/equipes');
    await ecrire(service.ajouterUnMembre('e1', 'b'), 'POST', '/api/organisation/equipes/e1/membres', { membre: 'b' });
    await ecrire(service.retirerUnMembre('e1', 'b c'), 'DELETE', '/api/organisation/equipes/e1/membres/b%20c');
    await ecrire(service.desactiver('e1'), 'POST', '/api/organisation/equipes/e1/desactivation');
  });

  it('lit les valeurs actives d’un référentiel', async () => {
    const options = service.options('service-offert');
    const valeurs: Choix[] = [{ id: 's', code: 'S', libelle: 'Soins', active: true }];
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush(valeurs);
    expect(await options).toEqual(valeurs);
  });

  it('propose les valeurs actives, plus celles déjà retenues même désactivées, sans doublon', () => {
    const actif: Choix = { id: 'a', code: 'A', libelle: 'A', active: true };
    const retire: Choix = { id: 'r', code: 'R', libelle: 'R', active: false };

    expect(choixProposes([actif], [actif, retire])).toEqual([actif, retire]);
    expect(choixProposes([actif], [])).toEqual([actif]);
  });
});
