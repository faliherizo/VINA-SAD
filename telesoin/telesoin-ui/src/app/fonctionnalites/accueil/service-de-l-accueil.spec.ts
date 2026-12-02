import { HttpRequest, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Occurrence } from '../planification/service-planification';
import { VueTache } from '../taches/service-taches';
import {
  ServiceDeLAccueil,
  TACHES_MONTREES,
  bornesDe,
  enHeures,
  occurrencesDuJour,
  tachesEnOrdre,
} from './service-de-l-accueil';

const OCCURRENCE = { identifiant: 'o', statut: 'PREVUE', debutLocal: '2026-12-02T10:00' } as Occurrence;
const TACHE = { identifiant: 't', enRetard: false, echeance: '2026-12-05' } as VueTache;

/** US-573 (maquette E01) : les lectures de l'accueil par rôle, sans annonce, aux adresses existantes et à la nouvelle. */
describe('ServiceDeLAccueil', () => {
  let service: ServiceDeLAccueil;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceDeLAccueil);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function attendue(adresse: string): (requete: HttpRequest<unknown>) => boolean {
    return (requete) => requete.url === urlApi(adresse);
  }

  it('lit l’agenda du jour, sans les annulées, dans l’ordre des heures, et sans annoncer d’échec', async () => {
    const lecture = service.interventionsDuJour('2026-12-02');
    const requete = http.expectOne(attendue('/api/planification/agenda'));
    expect(requete.request.params.get('vue')).toBe('JOUR');
    expect(requete.request.params.get('jour')).toBe('2026-12-02');
    expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
    requete.flush({ jours: [{ occurrences: [OCCURRENCE, { ...OCCURRENCE, identifiant: 'tot', debutLocal: '2026-12-02T08:30' },
      { ...OCCURRENCE, identifiant: 'annulee', statut: 'ANNULEE' }] }] });
    expect((await lecture).map((occurrence) => occurrence.identifiant)).toEqual(['tot', 'o']);
  });

  it('lit mes tâches à faire et en cours, par état au serveur, les tâches en retard d’abord', async () => {
    const lecture = service.mesTaches('inf.tremblay');
    const requetes = http.match(attendue('/api/taches'));
    expect(requetes.map((requete) => requete.request.params.get('etat'))).toEqual(['A_FAIRE', 'EN_COURS']);
    expect(requetes.every((requete) => requete.request.params.get('assigneA') === 'inf.tremblay')).toBeTrue();
    expect(requetes[0].request.params.get('taille')).toBe(String(TACHES_MONTREES));
    requetes[0].flush({ elements: [TACHE] });
    requetes[1].flush({ elements: [{ ...TACHE, identifiant: 'retard', enRetard: true, echeance: '2026-12-09' }] });
    expect((await lecture).map((tache) => tache.identifiant)).toEqual(['retard', 't']);
  });

  it('lit les compteurs des tâches, la file des signatures, mes brouillons et les compteurs des demandes', async () => {
    const lectures = Promise.all([service.compteursDesTaches(), service.aDecider(), service.mesBrouillons(),
      service.compteursDesDemandes()]);
    http.expectOne(attendue('/api/taches/compteurs')).flush({ enRetard: 2 });
    http.expectOne(attendue('/api/signatures/a-traiter')).flush([]);
    const brouillons = http.expectOne(attendue('/api/interventions/brouillons/miens'));
    expect(brouillons.request.method).toBe('GET');
    expect(brouillons.request.context.get(SANS_ANNONCE)).toBeTrue();
    brouillons.flush([{ identifiant: 'b' }]);
    http.expectOne(attendue('/api/demandes/compteurs')).flush({ URGENTES: 1 });
    const [compteurs, aDecider, mesBrouillons, demandes] = await lectures;
    expect(compteurs.enRetard).toBe(2);
    expect(aDecider).toEqual([]);
    expect(mesBrouillons.length).toBe(1);
    expect(demandes['URGENTES']).toBe(1);
  });

  it('lit la charge et le suivi d’une période, avec ou sans équipe, et le suivi filtré par état', async () => {
    const periode = { du: '2026-11-30', au: '2026-12-06' };
    const lectures = Promise.all([service.chargeDeTravail(periode, null), service.suivi(periode, 'e-1', 'REPORTEE'),
      service.anomalies('é 1')]);
    const charge = http.expectOne(attendue('/api/charges/travail'));
    expect(charge.request.params.keys()).toEqual(['du', 'au']);
    charge.flush({});
    const suivi = http.expectOne(attendue('/api/services-rendus/suivi-des-interventions'));
    expect(suivi.request.params.get('equipe')).toBe('e-1');
    expect(suivi.request.params.get('etat')).toBe('REPORTEE');
    suivi.flush({});
    http.expectOne(attendue('/api/planification/equipes/%C3%A9%201/anomalies')).flush({ anomalies: [] });
    await lectures;
  });

  it('ouvre une tâche ponctuelle sans annonce : le refus est dit dans le formulaire', async () => {
    const ouverture = service.ouvrirUneTache('u-1', 'Rappeler la famille', '2026-12-03T04:59:00.000Z');
    const requete = http.expectOne(attendue('/api/taches'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ usager: 'u-1', libelle: 'Rappeler la famille', echeance: '2026-12-03T04:59:00.000Z' });
    expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
    requete.flush({});
    await ouverture;
  });
});

describe('Bornes, heures et ordres de l’accueil', () => {
  it('la semaine va du lundi au dimanche, le mois du premier au dernier jour', () => {
    expect(bornesDe('semaine', '2026-12-02')).toEqual({ du: '2026-11-30', au: '2026-12-06' });
    expect(bornesDe('semaine', '2026-12-06')).toEqual({ du: '2026-11-30', au: '2026-12-06' });
    expect(bornesDe('semaine', '2026-11-30')).toEqual({ du: '2026-11-30', au: '2026-12-06' });
    expect(bornesDe('mois', '2026-02-14')).toEqual({ du: '2026-02-01', au: '2026-02-28' });
  });

  it('les minutes se lisent en heures, signe compris', () => {
    expect(enHeures(450)).toBe('7 h 30');
    expect(enHeures(0)).toBe('0 h');
    expect(enHeures(-75)).toBe('−1 h 15');
    expect(enHeures(125)).toBe('2 h 05');
  });

  it('à retard égal, l’échéance la plus proche passe d’abord', () => {
    const ordre = tachesEnOrdre([{ ...TACHE, identifiant: 'b', echeance: '2026-12-09' }, TACHE]);
    expect(ordre.map((tache) => tache.identifiant)).toEqual(['t', 'b']);
  });

  it('un agenda sans jour ne donne aucune occurrence', () => {
    expect(occurrencesDuJour({ jours: [] } as never)).toEqual([]);
  });
});
