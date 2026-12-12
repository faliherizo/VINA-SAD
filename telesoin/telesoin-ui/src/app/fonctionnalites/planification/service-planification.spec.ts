import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  Occurrence,
  ServicePlanification,
  decaler,
  participantsEnClair,
  adresseDesEcheancesEnCsv,
  refusDAssignation,
  texteOuRien,
} from './service-planification';

/**
 * Planification et agenda (critères 5.2, 5.3 et 5.8) : chaque geste part à son adresse, les heures en
 * heures locales; un refus d'assignation se lit 409 (avertissements à accepter) ou 422 (blocage).
 */
describe('Planification des interventions et agenda', () => {
  let service: ServicePlanification;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServicePlanification);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit une occurrence par son identifiant et les anomalies d’une équipe (US-575, Q-E01-2)', async () => {
    const une = service.occurrence('o 1');
    http.expectOne(urlApi('/api/planification/occurrences/o%201')).flush({ identifiant: 'o 1', jour: '2026-11-24' });
    expect((await une).jour).toBe('2026-11-24');

    const anomalies = service.anomalies('e 1');
    http.expectOne(urlApi('/api/planification/equipes/e%201/anomalies'))
      .flush({ du: '2026-11-23', au: '2026-11-29', anomalies: [] });
    expect((await anomalies).anomalies).toEqual([]);
  });

  it('lit son agenda, celui d’un intervenant et celui d’une équipe', async () => {
    const mien = service.agenda('SEMAINE');
    const sansJour = http.expectOne((r) => r.url === urlApi('/api/planification/agenda'));
    expect(sansJour.request.params.get('vue')).toBe('SEMAINE');
    expect(sansJour.request.params.has('jour')).toBeFalse();
    expect(sansJour.request.params.has('intervenant')).toBeFalse();
    sansJour.flush({ portee: 'Mon agenda' });
    expect((await mien).portee).toBe('Mon agenda');

    const sien = service.agenda('JOUR', '2026-11-24', 'inf.a');
    const avecTout = http.expectOne((r) => r.url === urlApi('/api/planification/agenda'));
    expect(avecTout.request.params.get('jour')).toBe('2026-11-24');
    expect(avecTout.request.params.get('intervenant')).toBe('inf.a');
    avecTout.flush({ portee: 'Agenda de inf.a' });
    await sien;

    const dEquipe = service.agendaDeLEquipe('e 1', 'JOUR', '2026-11-24');
    const equipe = http.expectOne((r) => r.url === urlApi('/api/planification/equipes/e%201/agenda'));
    expect(equipe.request.params.get('jour')).toBe('2026-11-24');
    equipe.flush({ portee: 'Agenda de l’équipe' });
    await dEquipe;

    const sansJourDEquipe = service.agendaDeLEquipe('e1', 'SEMAINE');
    const semaine = http.expectOne((r) => r.url === urlApi('/api/planification/equipes/e1/agenda'));
    expect(semaine.request.params.has('jour')).toBeFalse();
    semaine.flush({});
    await sansJourDEquipe;

    const equipes = service.equipes();
    http.expectOne(urlApi('/api/planification/equipes')).flush([{ identifiant: 'e1', libelle: 'SAD', membres: [] }]);
    expect((await equipes).length).toBe(1);
  });

  it('planifie, assigne, déplace et annule', async () => {
    const commande = {
      equipe: 'e1', usager: null, service: 's', mode: 'm', priorite: 'p', lieu: 'Domicile', dureeMinutes: 45,
      fenetreDebut: '09:00', fenetreFin: '11:00', premierJour: '2026-11-24', recurrence: null, competences: [],
      demande: null, plan: null,
    };
    const planifiee = service.planifier(commande);
    const planification = http.expectOne(urlApi('/api/planification/interventions'));
    expect(planification.request.method).toBe('POST');
    expect(planification.request.body).toEqual(commande);
    planification.flush({ identifiant: 'i1', occurrences: [] });
    expect((await planifiee).identifiant).toBe('i1');

    const assignee = service.assigner('o 1', ['inf.a'], true, 'motif');
    const assignation = http.expectOne(urlApi('/api/planification/occurrences/o%201/assignation'));
    expect(assignation.request.body).toEqual({ intervenants: ['inf.a'], toutesLesOccurrencesAVenir: true,
      motifDAcceptation: 'motif', derogation: false });
    assignation.flush({ occurrences: [], avertissementsAcceptes: [] });
    await assignee;

    const deplacee = service.deplacer('o1', '2026-11-24T10:00', null);
    const deplacement = http.expectOne(urlApi('/api/planification/occurrences/o1/deplacement'));
    expect(deplacement.request.body).toEqual({ debut: '2026-11-24T10:00', motifDAcceptation: null, derogation: false });
    deplacement.flush({ statut: 'DEPLACEE' });
    await deplacee;

    const derogee = service.assigner('o1', ['inf.a'], false, 'Seule disponible', true);
    const derogation = http.expectOne(urlApi('/api/planification/occurrences/o1/assignation'));
    expect(derogation.request.body.derogation).toBeTrue();
    derogation.flush({ occurrences: [], avertissementsAcceptes: [] });
    await derogee;

    const deplaceeParDerogation = service.deplacer('o1', '2026-11-24T10:00', 'Urgence', true);
    const deplacementDerogation = http.expectOne(urlApi('/api/planification/occurrences/o1/deplacement'));
    expect(deplacementDerogation.request.body.derogation).toBeTrue();
    deplacementDerogation.flush({ statut: 'DEPLACEE' });
    await deplaceeParDerogation;

    const annulee = service.annuler('o1', 'Reportée');
    const annulation = http.expectOne(urlApi('/api/planification/occurrences/o1/annulation'));
    expect(annulation.request.body).toEqual({ motif: 'Reportée' });
    annulation.flush({ statut: 'ANNULEE' });
    expect((await annulee).statut).toBe('ANNULEE');
  });

  it('lit, reconnaît et retire les compétences; lit les référentiels et cherche les usagers', async () => {
    const lues = service.competences('inf a');
    http.expectOne(urlApi('/api/planification/intervenants/inf%20a/competences')).flush({ competences: [] });
    await lues;
    const reconnue = service.attribuer('inf.a', 'c1');
    const attribution = http.expectOne(urlApi('/api/planification/intervenants/inf.a/competences'));
    expect(attribution.request.method).toBe('POST');
    expect(attribution.request.body).toEqual({ competence: 'c1', valideJusquau: null });
    attribution.flush({ competences: [] });
    await reconnue;
    const datee = service.attribuer('inf.a', 'c1', '2027-12-31');
    const attributionDatee = http.expectOne(urlApi('/api/planification/intervenants/inf.a/competences'));
    expect(attributionDatee.request.body).toEqual({ competence: 'c1', valideJusquau: '2027-12-31' });
    attributionDatee.flush({ competences: [] });
    await datee;

    const releve = service.echeances();
    const lecture = http.expectOne(urlApi('/api/planification/competences/echeances'));
    expect(lecture.request.params.has('jours')).toBeFalse();
    lecture.flush({ aujourdHui: '2026-11-23', horizon: 60, echeances: [] });
    expect((await releve).horizon).toBe(60);
    const releve30 = service.echeances(30);
    const lecture30 = http.expectOne((r) => r.url === urlApi('/api/planification/competences/echeances'));
    expect(lecture30.request.params.get('jours')).toBe('30');
    lecture30.flush({ aujourdHui: '2026-11-23', horizon: 30, echeances: [] });
    await releve30;
    expect(adresseDesEcheancesEnCsv(90)).toBe(`${urlApi('/api/planification/competences/echeances/csv')}?jours=90`);
    const retiree = service.retirer('inf.a', 'c 1');
    const retrait = http.expectOne(urlApi('/api/planification/intervenants/inf.a/competences/c%201'));
    expect(retrait.request.method).toBe('DELETE');
    retrait.flush({ competences: [] });
    await retiree;

    const modes = service.referentiel('mode-d-intervention');
    http.expectOne(urlApi('/api/referentiels/mode-d-intervention')).flush([]);
    await modes;
    const trouves = service.rechercherDesUsagers(' Bou ');
    const recherche = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche'));
    expect(recherche.request.params.get('nom')).toBe('Bou');
    recherche.flush({ elements: [{ identifiant: 'u1', nomAffichage: 'Boucher, Sophie' }] });
    expect((await trouves)[0].nomAffichage).toBe('Boucher, Sophie');

    // US-635 : les suggestions du sélecteur, la naissance et le dossier pour distinguer deux homonymes.
    const suggerees = service.suggererDesUsagers('Bou');
    const suggestions = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche/suggestions'));
    expect(suggestions.request.params.get('saisie')).toBe('Bou');
    suggestions.flush([
      { identifiant: 'u1', nomAffichage: 'Boucher, Sophie', dateDeNaissance: '1950-02-03', numeroDeDossier: 'D-7' },
      { identifiant: 'u2', nomAffichage: 'Boucher, Paul', dateDeNaissance: null, numeroDeDossier: null },
    ]);
    expect(await suggerees).toEqual([
      { valeur: 'u1', libelle: 'Boucher, Sophie', details: '1950-02-03 · D-7' },
      { valeur: 'u2', libelle: 'Boucher, Paul', details: undefined },
    ]);
  });

  it('lit le lieu par défaut d’un usager, au jour dit ou aujourd’hui (ADR-0172)', async () => {
    const auJour = service.lieuParDefaut('u 1', '2026-12-01');
    const avecJour = http.expectOne((r) => r.url === urlApi('/api/planification/usagers/u%201/lieu-par-defaut'));
    expect(avecJour.request.params.get('jour')).toBe('2026-12-01');
    avecJour.flush({ usager: 'u 1', jour: '2026-12-01', milieu: 'Domicile', adresse: '12, rue des Érables' });
    expect((await auJour).adresse).toBe('12, rue des Érables');

    const aujourdHui = service.lieuParDefaut('u-2');
    const sansJour = http.expectOne((r) => r.url === urlApi('/api/planification/usagers/u-2/lieu-par-defaut'));
    expect(sansJour.request.params.has('jour')).toBeFalse();
    sansJour.flush({ usager: 'u-2', jour: '2026-11-30' });
    expect((await aujourdHui).adresse).toBeUndefined();
  });

  it('lit un refus d’assignation : 409 à accepter, 422 bloquant, autre refus ignoré', () => {
    const conflits = [{ intervenant: 'inf.a', nature: 'INDISPONIBILITE', gravite: 'AVERTISSEMENT', libelle: 'x',
      detail: 'y' }];
    expect(refusDAssignation(new HttpErrorResponse({ status: 409, error: { conflits } })))
      .toEqual({ bloquee: false, derogeable: false, conflits: conflits as never });
    expect(refusDAssignation(new HttpErrorResponse({ status: 422, error: { conflits } }))?.bloquee).toBeTrue();
    expect(refusDAssignation(new HttpErrorResponse({ status: 422, error: { conflits, derogeable: true } }))?.derogeable)
      .toBeTrue();
    expect(refusDAssignation(new HttpErrorResponse({ status: 422, error: { detail: 'autre' } }))).toBeNull();
    expect(refusDAssignation(new HttpErrorResponse({ status: 403 }))).toBeNull();
    expect(refusDAssignation(new Error('réseau'))).toBeNull();
  });

  it('décale d’un jour ou d’une semaine, dit les participants, et rogne un motif', () => {
    expect(decaler('2026-11-24', 'JOUR', 1)).toBe('2026-11-25');
    expect(decaler('2026-11-30', 'SEMAINE', -1)).toBe('2026-11-23');
    const occurrence = { participants: [] } as unknown as Occurrence;
    expect(participantsEnClair(occurrence)).toBe('À assigner');
    expect(participantsEnClair({ participants: [{ intervenant: 'inf.a' }, { intervenant: 'inf.b' }] } as unknown as
      Occurrence)).toBe('inf.a, inf.b');
    expect(texteOuRien('  motif ')).toBe('motif');
    expect(texteOuRien('   ')).toBeNull();
    expect(texteOuRien(null)).toBeNull();
  });
});
