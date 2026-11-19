import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ServiceHoraires,
  commandeDAbsence,
  commandeDHoraire,
  decalerLaSemaine,
  periodesEnClair,
  plageEnClair,
  texteOuRien,
} from './service-horaires';

/**
 * Horaires et absences (critère 5.1) : chaque geste part à son adresse, les heures partent en heures
 * locales — le serveur seul convertit au fuseau —, une journée entière va de minuit au minuit suivant, et
 * une pause incomplète ne part pas.
 */
describe('Horaires, absences et disponibilités', () => {
  let service: ServiceHoraires;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceHoraires);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit mon horaire, avec ou sans semaine, et déclare mon absence', async () => {
    const courante = service.monHoraire();
    const sansSemaine = http.expectOne((r) => r.url === urlApi('/api/horaires/mon-horaire'));
    expect(sansSemaine.request.params.has('semaine')).toBeFalse();
    sansSemaine.flush({ semaine: '2026-11-23' });
    expect((await courante).semaine).toBe('2026-11-23');

    const suivante = service.monHoraire('2026-11-30');
    const avecSemaine = http.expectOne((r) => r.url === urlApi('/api/horaires/mon-horaire'));
    expect(avecSemaine.request.params.get('semaine')).toBe('2026-11-30');
    avecSemaine.flush({});
    await suivante;

    const declaree = service.declarerMonAbsence({ type: 't', debut: '2026-11-24T13:00', fin: '2026-11-24T15:00', motif: null });
    const declaration = http.expectOne(urlApi('/api/horaires/mon-horaire/absences'));
    expect(declaration.request.method).toBe('POST');
    expect(declaration.request.body.debut).toBe('2026-11-24T13:00');
    declaration.flush({});
    await declaree;
  });

  it('gère l’horaire d’un intervenant : lecture, version, exception, absence et annulations', async () => {
    const liste = service.intervenants();
    http.expectOne(urlApi('/api/horaires/intervenants')).flush([{ identifiant: 'inf.a' }]);
    expect((await liste).length).toBe(1);

    const lu = service.horaire('inf a', '2026-11-23');
    const lecture = http.expectOne((r) => r.url === urlApi('/api/horaires/intervenants/inf%20a'));
    expect(lecture.request.params.get('semaine')).toBe('2026-11-23');
    lecture.flush({});
    await lu;

    const version = service.fixerLHoraire('inf.a', { dateEffet: '2026-11-23', quarts: [], secteurs: [] });
    const fixation = http.expectOne(urlApi('/api/horaires/intervenants/inf.a/versions'));
    expect(fixation.request.method).toBe('POST');
    fixation.flush({});
    await version;

    const exception = service.prevoirUneException('inf.a', '2026-11-24', [], '  ');
    const prevision = http.expectOne(urlApi('/api/horaires/intervenants/inf.a/exceptions'));
    expect(prevision.request.body).toEqual({ date: '2026-11-24', plages: [], motif: null });
    prevision.flush({});
    await exception;

    const absence = service.declarer('inf.a', { type: 't', debut: 'd', fin: 'f', motif: 'm' });
    http.expectOne(urlApi('/api/horaires/intervenants/inf.a/absences')).flush({});
    await absence;

    const annuleeE = service.annulerUneException('e1', ' Reportée ');
    const annulationE = http.expectOne(urlApi('/api/horaires/exceptions/e1/annulation'));
    expect(annulationE.request.body).toEqual({ motif: 'Reportée' });
    annulationE.flush({});
    await annuleeE;

    const annuleeA = service.annulerUneAbsence('a1', 'Erreur');
    http.expectOne(urlApi('/api/horaires/absences/a1/annulation')).flush({});
    await annuleeA;
  });

  it('lit les équipes, la semaine d’une équipe, les secteurs actifs et les types d’absence', async () => {
    const equipes = service.equipes();
    http.expectOne(urlApi('/api/horaires/equipes')).flush([{ identifiant: 'e', libelle: 'SAD' }]);
    expect((await equipes)[0].libelle).toBe('SAD');

    const semaine = service.semaineDEquipe('e');
    const lecture = http.expectOne((r) => r.url === urlApi('/api/horaires/equipes/e/semaine'));
    expect(lecture.request.params.has('semaine')).toBeFalse();
    lecture.flush({});
    await semaine;

    const secteurs = service.secteurs();
    http.expectOne(urlApi('/api/organisation/territoires')).flush([
      { code: 'A', libelle: 'A', pointsDeService: 0, actif: true },
      { code: 'B', libelle: 'B', pointsDeService: 0, actif: false },
    ]);
    expect((await secteurs).map((secteur) => secteur.code)).toEqual(['A']);

    const types = service.typesDAbsence();
    http.expectOne(urlApi('/api/referentiels/type-d-absence')).flush([{ id: '1', code: 'MALADIE', libelle: 'Maladie' }]);
    expect((await types)[0].code).toBe('MALADIE');
  });

  it('décale une semaine sans fuseau, d’un mois ou d’une année à l’autre', () => {
    expect(decalerLaSemaine('2026-11-23', 1)).toBe('2026-11-30');
    expect(decalerLaSemaine('2026-11-30', 5)).toBe('2027-01-04');
    expect(decalerLaSemaine('2026-11-02', -1)).toBe('2026-10-26');
  });

  it('compose la commande d’horaire : la pause seulement si elle est complète', () => {
    const commande = commandeDHoraire('2026-11-23', [
      { jour: 'MONDAY', debut: '08:00', fin: '16:00', debutPause: '12:00', finPause: '12:30' },
      { jour: 'SUNDAY', debut: '22:00', fin: '06:00', debutPause: '02:00', finPause: '' },
    ], ['GASPE']);
    expect(commande.quarts[0].pauses).toEqual([{ debut: '12:00', fin: '12:30' }]);
    expect(commande.quarts[1].pauses).toEqual([]);
    expect(commande.secteurs).toEqual(['GASPE']);
  });

  it('compose l’absence : journées entières jusqu’au minuit suivant, ou des heures précises', () => {
    expect(commandeDAbsence('t', true, { du: '2026-12-31', au: '2026-12-31', debut: '', fin: '' }, ''))
      .toEqual({ type: 't', debut: '2026-12-31T00:00', fin: '2027-01-01T00:00', motif: null });
    expect(commandeDAbsence('t', false, { du: '2026-11-24', au: '2026-11-24', debut: '13:00', fin: '15:00' }, ' RDV '))
      .toEqual({ type: 't', debut: '2026-11-24T13:00', fin: '2026-11-24T15:00', motif: 'RDV' });
  });

  it('écrit les plages et les périodes en clair', () => {
    expect(plageEnClair({ debut: '22:00', fin: '06:00', finLeLendemain: true, pauses: [{ debut: '02:00', fin: '02:30' }] }))
      .toBe('22:00 – 06:00 (lendemain), pause 02:00 – 02:30');
    expect(plageEnClair({ debut: '08:00', fin: '16:00', finLeLendemain: false, pauses: [] })).toBe('08:00 – 16:00');
    expect(periodesEnClair([])).toBe('aucune');
    expect(periodesEnClair([{ debut: '08:00', fin: '12:00' }, { debut: '13:00', fin: '16:00' }]))
      .toBe('08:00 – 12:00, 13:00 – 16:00');
    expect(texteOuRien(undefined)).toBeNull();
  });
});
