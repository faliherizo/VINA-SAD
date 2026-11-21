import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  InterventionSuivie,
  ServiceSuiviDesInterventions,
  horaireEnClair,
  participantsEnClair,
  refusDuSuivi,
} from './service-suivi-des-interventions';

/**
 * Suivi des interventions (critères 5.6 et 3.5, ADR-0051) : la lecture part à son adresse avec les seuls
 * filtres choisis; l'horaire, les participants et les refus se lisent en clair.
 */
describe('Suivi des interventions', () => {
  let service: ServiceSuiviDesInterventions;
  let http: HttpTestingController;

  const intervention = (deplacee: boolean, participants: readonly string[]): InterventionSuivie => ({
    occurrence: 'o1', jour: '2027-03-01', debut: '09:00', fin: '10:00', mode: { id: 'm', libelle: 'Visite' },
    service: { id: 's', libelle: 'Soins' }, usager: null, participants, etat: 'PLANIFIEE',
    libelleEtat: 'Planifiée', statut: null, deplacee, consignes: [],
  });

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceSuiviDesInterventions);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit le suivi avec les seuls filtres choisis', async () => {
    const lu = service.suivre({ equipe: 'e1', du: '2027-03-01', au: '', etat: 'REALISEE', intervenant: undefined });
    const requete = http.expectOne((r) => r.url === urlApi('/api/services-rendus/suivi-des-interventions'));
    expect(requete.request.method).toBe('GET');
    expect(requete.request.params.keys()).toEqual(['equipe', 'du', 'etat']);
    expect(requete.request.params.get('etat')).toBe('REALISEE');
    requete.flush({ du: '2027-03-01', total: 0 });
    expect((await lu).du).toBe('2027-03-01');
  });

  it('dit l’horaire, et la mention « déplacée » en toutes lettres', () => {
    expect(horaireEnClair(intervention(false, []))).toBe('09:00–10:00');
    expect(horaireEnClair(intervention(true, []))).toBe('09:00–10:00, déplacée');
  });

  it('dit les participants, ou qu’aucun intervenant n’est assigné', () => {
    expect(participantsEnClair(intervention(false, ['inf.a', 'inf.b']))).toBe('inf.a, inf.b');
    expect(participantsEnClair(intervention(false, []))).toBe('Aucun intervenant assigné');
  });

  it('dit le refus du serveur en clair', () => {
    expect(refusDuSuivi(new HttpErrorResponse({ status: 422, error: { detail: '92 jours au plus.' } })))
      .toBe('92 jours au plus.');
    expect(refusDuSuivi(new HttpErrorResponse({ status: 422, error: { detail: '  ' } })))
      .toBe('Le serveur a refusé la demande.');
    expect(refusDuSuivi(new HttpErrorResponse({ status: 403 }))).toContain('permission');
    expect(refusDuSuivi(new HttpErrorResponse({ status: 404 }))).toContain('introuvable');
    expect(refusDuSuivi(new Error('réseau'))).toBe('Le serveur a refusé la demande.');
  });
});
