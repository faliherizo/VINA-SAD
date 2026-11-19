import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServiceFormulairesEnrichis, VueEssai } from './service-formulaires-enrichis';

/** Lot A3 (ADR-0032) : adresses du concepteur enrichi, et repli sur l'échec. */
describe('Service des formulaires enrichis', () => {
  let service: ServiceFormulairesEnrichis;
  let http: HttpTestingController;
  let notifications: Notifications;

  const essai: VueEssai = {
    formulaire: { code: 'EVAL', numeroVersion: 1, titre: 'Évaluation', questions: [] },
    aujourdhui: '2026-11-19',
    posees: ['POIDS'],
    retenues: { POIDS: '72' },
    occurrences: {},
    anomalies: [],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceFormulairesEnrichis);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function laisserPasser(): Promise<void> {
    for (let tour = 0; tour < 5; tour++) {
      await Promise.resolve();
    }
  }

  function refuser(url: string, methode: string): void {
    http
      .expectOne((r) => r.url === urlApi(url) && r.method === methode)
      .flush({ message: 'refus' }, { status: 422, statusText: 'Unprocessable' });
  }

  it('charge les sources, les dimensions et les retraits, et se replie sur une liste vide', async () => {
    const sources = service.chargerLesSources();
    http.expectOne(urlApi('/api/questionnaires/sources-de-preremplissage')).flush([
      { code: 'SANTE.ALLERGIES', libelle: 'Allergies', typeConseille: 'TEXTE' },
    ]);
    await sources;
    expect(service.sources().length).toBe(1);

    const dimensions = service.chargerLesDimensions();
    http.expectOne(urlApi('/api/questionnaires/applicabilite/dimensions')).flush({
      professions: [{ code: 'INF', libelle: 'Infirmière', active: true }],
      roles: [],
      services: [],
      programmes: [],
      territoires: [],
      contextes: [],
    });
    await dimensions;
    expect(service.dimensions()?.professions[0].code).toBe('INF');

    const retraits = service.chargerLesRetraits('EVAL');
    http.expectOne(urlApi('/api/questionnaires/EVAL/retraits')).flush([
      { code: 'EVAL', numeroVersion: 1, effectifA: '', consigneA: '', auteur: 'p', motif: 'm' },
    ]);
    await retraits;
    expect(service.retraits().length).toBe(1);

    const echecSources = service.chargerLesSources();
    refuser('/api/questionnaires/sources-de-preremplissage', 'GET');
    await echecSources;
    expect(service.sources()).toEqual([]);
    const echecDimensions = service.chargerLesDimensions();
    refuser('/api/questionnaires/applicabilite/dimensions', 'GET');
    await echecDimensions;
    expect(service.dimensions()).toBeNull();
    const echecRetraits = service.chargerLesRetraits('EVAL');
    refuser('/api/questionnaires/EVAL/retraits', 'GET');
    await echecRetraits;
    expect(service.retraits()).toEqual([]);
  });

  it('enregistre la structure et l’applicabilité, et confirme seulement ce qui a réussi', async () => {
    const structure = service.structurer('EVAL', [{ code: 'S', libelle: 'S', repetable: false, maximum: 1 }], []);
    const requete = http.expectOne(urlApi('/api/questionnaires/EVAL/structure'));
    expect(requete.request.method).toBe('PUT');
    expect(requete.request.body.sections.length).toBe(1);
    requete.flush(null);
    expect(await structure).toBeTrue();

    const applicabilite = {
      professions: ['INF'],
      roles: [],
      services: [],
      programmes: [],
      territoires: [],
      contextes: [],
    };
    const cible = service.rendreApplicable('EVAL', applicabilite);
    const requeteCible = http.expectOne(urlApi('/api/questionnaires/EVAL/applicabilite'));
    expect(requeteCible.request.method).toBe('PUT');
    expect(requeteCible.request.body).toEqual(applicabilite);
    requeteCible.flush(null);
    expect(await cible).toBeTrue();
    expect(notifications.succes).toHaveBeenCalledTimes(2);

    const refusee = service.structurer('EVAL', [], []);
    refuser('/api/questionnaires/EVAL/structure', 'PUT');
    expect(await refusee).toBeFalse();
    expect(notifications.succes).toHaveBeenCalledTimes(2);
  });

  it('essaie en bac à sable, et rend null sur un refus', async () => {
    const reussi = service.essayer('EVAL', { POIDS: '72' });
    const requete = http.expectOne(urlApi('/api/questionnaires/EVAL/essai'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ reponses: { POIDS: '72' } });
    requete.flush(essai);
    expect(await reussi).toEqual(essai);

    const refuse = service.essayer('EVAL', {});
    refuser('/api/questionnaires/EVAL/essai', 'POST');
    expect(await refuse).toBeNull();
  });

  it('retire une version, puis recharge les retraits', async () => {
    const retrait = service.retirer('EVAL', 2, 'Remplacée', null);
    const requete = http.expectOne(urlApi('/api/questionnaires/EVAL/versions/2/retrait'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ motif: 'Remplacée', effectifA: null });
    requete.flush({});
    await laisserPasser();
    http.expectOne(urlApi('/api/questionnaires/EVAL/retraits')).flush([]);
    expect(await retrait).toBeTrue();

    const refuse = service.retirer('EVAL', 2, 'Encore', null);
    refuser('/api/questionnaires/EVAL/versions/2/retrait', 'POST');
    expect(await refuse).toBeFalse();
  });
});
