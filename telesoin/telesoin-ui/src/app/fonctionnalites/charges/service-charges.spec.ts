import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ChargeDIntervenant,
  ServiceCharges,
  enHeures,
  etatDeLaCharge,
  refusEnClair,
  tauxEnClair,
} from './service-charges';

/**
 * Charges de travail et de cas (critères 5.9 et 5.10, ADR-0045) : chaque lecture et chaque geste part à son
 * adresse, avec les seuls filtres choisis; durées, taux et état de la charge se lisent en clair.
 */
describe('Charges de travail et de cas', () => {
  let service: ServiceCharges;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceCharges);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit la charge de travail avec les seuls filtres choisis', async () => {
    const lue = service.travail({ equipe: 'e1', du: '2027-03-01', au: '', territoire: undefined, mode: 'm1' });
    const requete = http.expectOne((r) => r.url === urlApi('/api/charges/travail'));
    expect(requete.request.params.keys()).toEqual(['equipe', 'du', 'mode']);
    expect(requete.request.params.get('mode')).toBe('m1');
    requete.flush({ du: '2027-03-01' });
    expect((await lue).du).toBe('2027-03-01');
  });

  it('lit la charge de cas, filtrée ou non', async () => {
    const toute = service.cas();
    const sansFiltre = http.expectOne((r) => r.url === urlApi('/api/charges/cas'));
    expect(sansFiltre.request.params.keys()).toEqual([]);
    sansFiltre.flush({ le: '2027-03-15' });
    expect((await toute).le).toBe('2027-03-15');

    const filtree = service.cas('BAIE', 'p1');
    const avecFiltre = http.expectOne((r) => r.url === urlApi('/api/charges/cas'));
    expect(avecFiltre.request.params.get('territoire')).toBe('BAIE');
    expect(avecFiltre.request.params.get('programme')).toBe('p1');
    avecFiltre.flush({ le: '2027-03-15' });
    await filtree;
  });

  it('attribue, termine et lit l’historique d’un usager', async () => {
    const commande = { usager: 'u 1', intervenant: 'inf.a', role: 'r1', debut: null };
    const attribuee = service.attribuer(commande);
    const attribution = http.expectOne(urlApi('/api/charges/cas/attributions'));
    expect(attribution.request.method).toBe('POST');
    expect(attribution.request.body).toEqual(commande);
    attribution.flush({ usager: 'u 1', attributions: [] });
    await attribuee;

    const terminee = service.terminer('a 1', '2027-03-15', 'Réorientation');
    const fin = http.expectOne(urlApi('/api/charges/cas/attributions/a%201/fin'));
    expect(fin.request.method).toBe('POST');
    expect(fin.request.body).toEqual({ fin: '2027-03-15', motif: 'Réorientation' });
    fin.flush({ usager: 'u 1', attributions: [] });
    await terminee;

    const historique = service.attributions('u 1');
    http.expectOne(urlApi('/api/charges/cas/usagers/u%201')).flush({ usager: 'u 1', attributions: [] });
    expect((await historique).usager).toBe('u 1');
  });

  it('cherche les usagers au registre, première page', async () => {
    const trouves = service.rechercherDesUsagers('Tremblay');
    const requete = http.expectOne((r) => r.url === urlApi('/api/registre-usagers'));
    expect(requete.request.params.get('terme')).toBe('Tremblay');
    expect(requete.request.params.get('taille')).toBe('10');
    requete.flush({ elements: [{ identifiant: 'u1', nomAffichage: 'Tremblay, Louise', dateDeNaissance: '1948-03-12' }],
      numeroPage: 0, taillePage: 10, total: 1 });
    expect((await trouves).length).toBe(1);
  });

  it('écrit les durées en heures et minutes, écart compris', () => {
    expect(enHeures(45)).toBe('45 min');
    expect(enHeures(120)).toBe('2 h');
    expect(enHeures(95)).toBe('1 h 35');
    expect(enHeures(-65)).toBe('−1 h 05');
    expect(enHeures(0)).toBe('0 min');
  });

  it('écrit le taux, ou un tiret s’il n’y avait rien de planifié', () => {
    expect(tauxEnClair(83)).toBe('83 %');
    expect(tauxEnClair(-1)).toBe('—');
  });

  it('dit l’état de la charge au regard de la cible, en toutes lettres', () => {
    const charge = (cible: number, depassement: number, placesLibres: number): ChargeDIntervenant => ({
      intervenant: 'inf.a', unite: null, usagers: 3, usagersRetenus: 3, cible, provenance: 'DEFAUT',
      depassement, placesLibres, pourcentage: 0,
    });
    expect(etatDeLaCharge(charge(0, 0, 0))).toBe('Aucune cible fixée');
    expect(etatDeLaCharge(charge(2, 1, 0))).toBe('Dépasse la cible de 1');
    expect(etatDeLaCharge(charge(5, 0, 2))).toBe('2 place(s) libre(s)');
    expect(etatDeLaCharge(charge(3, 0, 0))).toBe('Cible atteinte');
  });

  it('rend le refus du serveur en clair', () => {
    expect(refusEnClair(new HttpErrorResponse({ status: 422, error: { detail: 'Un titulaire à la fois.' } })))
      .toBe('Un titulaire à la fois.');
    expect(refusEnClair(new HttpErrorResponse({ status: 422, error: { detail: '  ' } })))
      .toBe('Le serveur a refusé la demande.');
    expect(refusEnClair(new HttpErrorResponse({ status: 403 }))).toContain('permission');
    expect(refusEnClair(new HttpErrorResponse({ status: 404 }))).toContain('introuvable');
    expect(refusEnClair(new Error('réseau'))).toBe('Le serveur a refusé la demande.');
  });
});
