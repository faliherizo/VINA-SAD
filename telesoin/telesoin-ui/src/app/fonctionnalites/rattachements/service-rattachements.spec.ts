import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ServiceRattachements, UniteDeCharge, cibleEnClair, provenanceEnClair } from './service-rattachements';

/**
 * Rattachements (critère 1.3) : un territoire vide ou une unité vide se transmettent comme
 * « aucun », jamais comme une chaîne vide que le serveur prendrait pour un code; la cible se lit en
 * clair, avec sa provenance.
 */
describe('Rattachements', () => {
  let service: ServiceRattachements;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceRattachements);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit la charge, les intervenants et les programmes', async () => {
    const charge = service.charge();
    http.expectOne(urlApi('/api/registre-usagers/charge-des-territoires')).flush({ le: '2027-01-15', territoires: [] });
    expect((await charge).le).toBe('2027-01-15');

    const intervenants = service.intervenants();
    http.expectOne(urlApi('/api/organisation/rattachements/intervenants')).flush([{ identifiant: 'a', equipes: [] }]);
    expect((await intervenants).length).toBe(1);

    const programmes = service.programmes();
    http.expectOne(urlApi('/api/referentiels/programme')).flush([]);
    expect(await programmes).toEqual([]);
  });

  it('cherche les usagers par page, avec le terme s’il y en a un', async () => {
    const tous = service.usagers('  ');
    const sansTerme = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/rattachements'));
    expect(sansTerme.request.params.has('terme')).toBeFalse();
    expect(sansTerme.request.params.get('page')).toBe('0');
    sansTerme.flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
    await tous;

    const cherches = service.usagers(' Tremblay ', 2);
    const avecTerme = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/rattachements'));
    expect(avecTerme.request.params.get('terme')).toBe('Tremblay');
    expect(avecTerme.request.params.get('page')).toBe('2');
    avecTerme.flush({ elements: [], numeroPage: 2, taillePage: 25, total: 0 });
    await cherches;
  });

  it('transmet « aucun » plutôt qu’une chaîne vide', async () => {
    const usager = service.rattacherUnUsager('u 1', '', ['p']);
    const premier = http.expectOne(urlApi('/api/registre-usagers/u%201/rattachement'));
    expect(premier.request.body).toEqual({ territoire: null, programmes: ['p'] });
    premier.flush(null);
    await usager;

    const territoire = service.rattacherUnUsager('u', 'LA-BAIE', []);
    const second = http.expectOne(urlApi('/api/registre-usagers/u/rattachement'));
    expect(second.request.body.territoire).toBe('LA-BAIE');
    second.flush(null);
    await territoire;

    const retrait = service.fixerLePortDAttache('inf a', null);
    const port = http.expectOne(urlApi('/api/organisation/rattachements/intervenants/inf%20a/port-d-attache'));
    expect(port.request.body).toEqual({ codePointDeService: null });
    port.flush(null);
    await retrait;

    const fixe = service.fixerLePortDAttache('inf', 'U-1');
    const autre = http.expectOne(urlApi('/api/organisation/rattachements/intervenants/inf/port-d-attache'));
    expect(autre.request.body).toEqual({ codePointDeService: 'U-1' });
    autre.flush(null);
    await fixe;
  });

  it('dit la cible et sa provenance en clair; zéro n’est pas « aucun usager »', () => {
    const unite = (cible: number, provenance: UniteDeCharge['provenance']): UniteDeCharge => ({
      code: 'U', libelle: 'U', active: true, intervenants: 1, cible, provenance,
    });

    expect(cibleEnClair(unite(22, 'UNITE'))).toBe('22 usagers par intervenant (fixée pour cette unité)');
    expect(cibleEnClair(unite(0, 'DEFAUT'))).toBe('aucune cible fixée (défaut du module)');
    expect(provenanceEnClair(unite(30, 'TERRITOIRE'))).toBe('fixée pour le territoire');
    expect(provenanceEnClair(unite(40, 'ETABLISSEMENT'))).toBe('valeur de l’établissement');
  });
});
