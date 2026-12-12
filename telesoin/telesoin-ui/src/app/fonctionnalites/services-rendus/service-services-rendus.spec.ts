import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  CommandeConstat,
  OccurrenceARendre,
  SaisieDuConstat,
  ServiceServicesRendus,
  aEteRendu,
  commandeDepuis,
  heureEnClair,
  refusEnClair,
  saisieInitiale,
  texteOuRien,
} from './service-services-rendus';

/**
 * Services rendus (critères 7.1 à 7.6, ADR-0043) : chaque geste part à son adresse; un service qui n'a pas
 * eu lieu ne porte ni période ni tâche; le refus du serveur se lit en clair.
 */
describe('Services rendus, corrections et écarts', () => {
  let service: ServiceServicesRendus;
  let http: HttpTestingController;

  const constat: CommandeConstat = {
    mode: 'PAR_L_INTERVENANT', provenance: null, statut: 's', service: null, debut: '2026-11-24T09:00',
    fin: '2026-11-24T09:45', dureeMinutes: 45, lieu: 'Domicile', taches: ['t'], motif: null, precision: null,
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceServicesRendus);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit une occurrence, confirme son service, propose et tranche une correction', async () => {
    const lue = service.occurrence('o 1');
    http.expectOne(urlApi('/api/services-rendus/occurrences/o%201')).flush({ occurrence: 'o 1' });
    expect((await lue).occurrence).toBe('o 1');

    const confirmee = service.confirmer('o1', constat);
    const confirmation = http.expectOne(urlApi('/api/services-rendus/occurrences/o1'));
    expect(confirmation.request.method).toBe('POST');
    expect(confirmation.request.body).toEqual(constat);
    confirmation.flush({ occurrence: 'o1' });
    await confirmee;

    const proposee = service.proposer('sr 1', constat, 'Erreur de durée');
    const proposition = http.expectOne(urlApi('/api/services-rendus/sr%201/corrections'));
    expect(proposition.request.method).toBe('POST');
    expect(proposition.request.body).toEqual({ constat, motif: 'Erreur de durée' });
    proposition.flush({ occurrence: 'o1' });
    await proposee;

    const tranchee = service.decider('sr1', 2, false, 'Pièce manquante');
    const decision = http.expectOne(urlApi('/api/services-rendus/sr1/corrections/2/decision'));
    expect(decision.request.body).toEqual({ approuver: false, motif: 'Pièce manquante' });
    decision.flush({ occurrence: 'o1' });
    await tranchee;
  });

  it('ouvre et abandonne la signature sur place de la même confirmation (ADR-0209)', async () => {
    const ouverte = service.ouvrirSignatureSurPlace('o 1', constat);
    const ouverture = http.expectOne(urlApi('/api/services-rendus/occurrences/o%201/signature-sur-place'));
    expect(ouverture.request.method).toBe('POST');
    expect(ouverture.request.body).toEqual(constat);
    ouverture.flush({ enveloppe: 'env-1', adresse: 'https://s.essai/integre/j', origine: 'https://s.essai',
      expireLe: '2027-03-02T15:05:00Z' });
    expect((await ouverte).enveloppe).toBe('env-1');

    const abandonnee = service.annulerSignatureSurPlace('o1', 'env 1', constat);
    const annulation = http.expectOne(
      urlApi('/api/services-rendus/occurrences/o1/signature-sur-place/env%201/annulation'));
    expect(annulation.request.method).toBe('POST');
    expect(annulation.request.body).toEqual(constat);
    annulation.flush(null);
    await abandonnee;
  });

  it('lit les corrections à approuver et la file des écarts, filtrée ou non', async () => {
    const corrections = service.corrections();
    http.expectOne(urlApi('/api/services-rendus/corrections')).flush([{ serviceRendu: 'sr1' }]);
    expect((await corrections).length).toBe(1);

    const toutes = service.ecarts();
    const sansFiltre = http.expectOne((r) => r.url === urlApi('/api/services-rendus/ecarts'));
    expect(sansFiltre.request.params.keys()).toEqual([]);
    sansFiltre.flush({ lignes: [] });
    await toutes;

    const filtrees = service.ecarts('2026-11-01', '2026-11-24', 'e1');
    const avecFiltre = http.expectOne((r) => r.url === urlApi('/api/services-rendus/ecarts'));
    expect(avecFiltre.request.params.get('du')).toBe('2026-11-01');
    expect(avecFiltre.request.params.get('au')).toBe('2026-11-24');
    expect(avecFiltre.request.params.get('equipe')).toBe('e1');
    avecFiltre.flush({ lignes: [] });
    await filtrees;
  });

  it('ne fait porter période, durée, lieu et tâches qu’à un service rendu', () => {
    expect(aEteRendu('REALISE')).toBeTrue();
    expect(aEteRendu('PARTIELLEMENT_REALISE')).toBeTrue();
    expect(aEteRendu('REFUSE')).toBeFalse();
    expect(aEteRendu(null)).toBeFalse();

    const saisie: SaisieDuConstat = {
      mode: 'SAISIE_ADMINISTRATIVE', provenance: '  Feuille de route ', statut: 's', service: 'svc',
      debut: '2026-11-24T09:00', fin: '2026-11-24T09:45', dureeMinutes: 40, lieu: ' Domicile ', taches: ['t'],
      motif: 'm', precision: ' ', modeDeRealisation: 'visio',
    };
    expect(commandeDepuis(saisie, 'PARTIELLEMENT_REALISE')).toEqual({
      mode: 'SAISIE_ADMINISTRATIVE', provenance: 'Feuille de route', statut: 's', service: 'svc',
      debut: '2026-11-24T09:00', fin: '2026-11-24T09:45', dureeMinutes: 40, lieu: 'Domicile', taches: ['t'],
      motif: 'm', precision: null, modeDeRealisation: 'visio',
    });
    expect(commandeDepuis({ ...saisie, mode: 'PAR_L_INTERVENANT', service: '', motif: '' }, 'REFUSE')).toEqual({
      mode: 'PAR_L_INTERVENANT', provenance: null, statut: 's', service: null, debut: null, fin: null,
      dureeMinutes: null, lieu: null, taches: [], motif: null, precision: null, modeDeRealisation: null,
    });
    expect(commandeDepuis({ ...saisie, modeDeRealisation: '' }, 'REALISE').modeDeRealisation)
      .withContext('US-623 : vide, le mode reste non précisé').toBeNull();
    const sansDuree = commandeDepuis({ ...saisie, debut: '', fin: '', dureeMinutes: null }, 'REALISE');
    expect(sansDuree.dureeMinutes).toBeNull();
    expect(sansDuree.debut).toBeNull();
    expect(sansDuree.fin).toBeNull();
    expect(commandeDepuis({ ...saisie, dureeMinutes: '' as unknown as number }, 'REALISE').dureeMinutes).toBeNull();
  });

  it('part du planifié : service, période, lieu et premier mécanisme offert', () => {
    const occurrence = {
      service: { id: 'svc', libelle: 'Soins' }, debut: '2026-11-24T09:00:00', fin: '2026-11-24T09:45:00',
      lieu: 'Domicile', mecanismes: ['SAISIE_ADMINISTRATIVE'],
    } as unknown as OccurrenceARendre;
    expect(saisieInitiale(occurrence)).toEqual(jasmine.objectContaining({
      mode: 'SAISIE_ADMINISTRATIVE', service: 'svc', debut: '2026-11-24T09:00', fin: '2026-11-24T09:45',
      lieu: 'Domicile', taches: [], modeDeRealisation: '',
    }));
    expect(saisieInitiale({ ...occurrence, mecanismes: [] }).mode).toBe('');
  });

  it('dit le refus du serveur en clair', () => {
    const avecDetail = new HttpErrorResponse({ status: 422, error: { detail: 'Choisissez le motif.' } });
    expect(refusEnClair(avecDetail)).toBe('Choisissez le motif.');
    expect(refusEnClair(new HttpErrorResponse({ status: 403, error: {} }))).toContain('permission');
    expect(refusEnClair(new HttpErrorResponse({ status: 404, error: { detail: ' ' } }))).toContain('introuvable');
    expect(refusEnClair(new HttpErrorResponse({ status: 500, error: null }))).toBe('Le serveur a refusé la demande.');
    expect(refusEnClair(new Error('réseau'))).toBe('Le serveur a refusé la demande.');
  });

  it('écrit les heures et les textes vides comme on les lit', () => {
    expect(heureEnClair('2026-11-24T09:00:00')).toBe('2026-11-24 09:00');
    expect(heureEnClair(null)).toBe('—');
    expect(texteOuRien('  a ')).toBe('a');
    expect(texteOuRien('  ')).toBeNull();
    expect(texteOuRien(undefined)).toBeNull();
  });
});
