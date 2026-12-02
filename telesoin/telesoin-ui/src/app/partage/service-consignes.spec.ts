import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ConsigneDeSecurite, ServiceConsignes, etatEnClair } from './service-consignes';

const CONSIGNE: ConsigneDeSecurite = {
  identifiant: 'c-1',
  usager: 'u-1',
  categorie: { id: 'k', code: 'INTERVENTION_A_DEUX', libelle: 'Intervention à deux', active: true },
  texte: 'Chien non attaché',
  debut: '2027-01-15',
  auteur: 'inf',
  consigneeA: '2027-01-15T17:00:00Z',
  enVigueur: true,
  retiree: false,
};

/**
 * Consignes de sécurité (critère 3.5) : l'état se dit en mots, jamais par la seule couleur; une fin
 * vide part comme « aucune »; le retrait porte son motif.
 */
describe('Consignes de sécurité', () => {
  let service: ServiceConsignes;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceConsignes);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('dit l’état d’une consigne en clair', () => {
    expect(etatEnClair(CONSIGNE)).toBe('En vigueur');
    expect(etatEnClair({ ...CONSIGNE, enVigueur: false })).toBe('Hors période');
    expect(etatEnClair({ ...CONSIGNE, enVigueur: false, retiree: true })).toBe('Retirée');
  });

  it('lit les consignes en vigueur, ou toutes sur demande', async () => {
    const enVigueur = service.consignes('u 1');
    const premiere = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/u%201/consignes-de-securite'));
    expect(premiere.request.params.get('toutes')).toBe('false');
    premiere.flush([CONSIGNE]);
    expect((await enVigueur).length).toBe(1);

    const toutes = service.consignes('u-1', true);
    const seconde = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/u-1/consignes-de-securite'));
    expect(seconde.request.params.get('toutes')).toBe('true');
    seconde.flush([]);
    expect(await toutes).toEqual([]);
  });

  it('consigne avec une fin facultative, et retire avec un motif', async () => {
    expect(service.modifications()).toBe(0);
    const consignee = service.consigner('u-1', { categorie: 'k', texte: 'Chien', debut: '2027-01-15', fin: '' });
    const ajout = http.expectOne(urlApi('/api/registre-usagers/u-1/consignes-de-securite'));
    expect(ajout.request.body).toEqual({ categorie: 'k', texte: 'Chien', debut: '2027-01-15', fin: null });
    ajout.flush(CONSIGNE);
    expect((await consignee).identifiant).toBe('c-1');

    const vide = service.consigner('u-1', { categorie: '', texte: '', debut: '', fin: '2027-02-01' });
    const sansCategorie = http.expectOne(urlApi('/api/registre-usagers/u-1/consignes-de-securite'));
    expect(sansCategorie.request.body).toEqual({ categorie: null, texte: '', debut: null, fin: '2027-02-01' });
    sansCategorie.flush(CONSIGNE);
    await vide;

    const retrait = service.retirer('u-1', 'c 1', 'Chien donné');
    const requete = http.expectOne(urlApi('/api/registre-usagers/u-1/consignes-de-securite/c%201/retrait'));
    expect(requete.request.body).toEqual({ motif: 'Chien donné' });
    requete.flush(null);
    await retrait;
    expect(service.modifications()).withContext('deux ajouts et un retrait, que le bandeau relit').toBe(3);

    const categories = service.categories();
    http.expectOne(urlApi('/api/referentiels/categorie-de-consigne-de-securite')).flush([]);
    expect(await categories).toEqual([]);
  });
});
