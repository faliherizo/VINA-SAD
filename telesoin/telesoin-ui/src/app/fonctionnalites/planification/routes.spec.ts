import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Routes, VuePlan } from './routes';

/** Routes d'une équipe (critères 6.1 à 6.7, ADR-0062) : lecture, optimisation, verrou, exceptions, schéma. */
describe('Routes de l’équipe', () => {
  let fixture: ComponentFixture<Routes>;
  let http: HttpTestingController;
  const equipes = urlApi('/api/planification/equipes');
  const routes = urlApi('/api/planification/equipes/e-1/routes');
  const plan: VuePlan = {
    identifiant: 'v-1', equipe: 'e-1', jour: '2026-11-24', version: 1, origine: 'Optimisation', par: 'pilote',
    le: '2026-11-23T15:00:00Z',
    routes: [{ intervenant: 'inf.a', departLatitude: 48.4489, departLongitude: -68.523, distanceKm: 6.4, trajetMinutes: 18,
      etapes: [{ occurrence: 'o-1', lieu: '12, rue des Érables', arrivee: '2026-11-24T14:00:00Z',
        depart: '2026-11-24T14:45:00Z', trajetMinutes: 9, distanceKm: 3.2, latitude: 48.43, longitude: -68.54 }] }],
    nonAffectees: [{ occurrence: 'o-2', lieu: '1, rue Inconnue', raison: 'LIEU_INTROUVABLE',
      enClair: 'L’adresse du lieu n’a pas pu être localisée.' }],
    verrous: {},
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Routes], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Routes);
    fixture.detectChanges();
    http.expectOne(equipes).flush([{ identifiant: 'e-1', libelle: 'Équipe SAD', membres: ['inf.a', 'inf.b'] }]);
    await stabiliser();
    http.expectOne(urlApi('/api/referentiels/motif-de-transfert'))
      .flush([{ id: 'm-1', code: 'ABSENCE_DE_L_INTERVENANT', libelle: 'Absence de l’intervenant' }]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('lit un plan : la route, ses étapes, le schéma, et les interventions non affectées avec leur raison', async () => {
    const jour = racine().querySelector<HTMLInputElement>('#routes-jour')!;
    jour.value = '2026-11-24';
    jour.dispatchEvent(new Event('input'));
    bouton('Lire le plan').click();
    const lecture = http.expectOne((r) => r.url === routes);
    expect(lecture.request.params.get('jour')).toBe('2026-11-24');
    lecture.flush(plan);
    await stabiliser();

    expect(racine().textContent).toContain('Version 1 — Optimisation');
    expect(racine().textContent).toContain('Route de inf.a');
    expect(racine().querySelector('tbody')!.textContent).toContain('12, rue des Érables');
    expect(racine().querySelectorAll('svg circle').length).toBe(1);
    expect(racine().querySelector('.exceptions')!.textContent).toContain('n’a pas pu être localisée');
    expect(bouton('Relancer')).toBeTruthy();
  });

  it('applique le plan aux assignations avec un motif, et dit ce qui est laissé tel quel (critère 6.5)', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(plan);
    await stabiliser();
    expect(bouton('Appliquer aux assignations').disabled).toBeTrue();
    const motif = racine().querySelector<HTMLSelectElement>('#application-motif')!;
    motif.value = 'm-1';
    motif.dispatchEvent(new Event('change'));
    const precision = racine().querySelector<HTMLInputElement>('#application-precision')!;
    precision.value = ' Grippe ';
    precision.dispatchEvent(new Event('input'));
    const acceptation = racine().querySelector<HTMLInputElement>('#application-acceptation')!;
    acceptation.value = 'Validé';
    acceptation.dispatchEvent(new Event('input'));
    await stabiliser();
    bouton('Appliquer aux assignations').click();
    const application = http.expectOne(`${routes}/application`);
    expect(application.request.body).toEqual(jasmine.objectContaining({ motif: 'm-1', precision: 'Grippe',
      motifDAcceptation: 'Validé' }));
    application.flush({ version: 1, changements: [{ occurrence: 'o-1', sortant: 'inf.b', entrant: 'inf.a' }],
      maintenues: [{ occurrence: 'o-3', intervenant: 'inf.a', raison: 'CONJOINTE',
        enClair: 'Intervention conjointe : à réaffecter à la main.' }], avertissementsAcceptes: [], avisEmis: 2 });
    await stabiliser();
    expect(racine().textContent).toContain('1 intervention(s) réaffectée(s), 2 avis envoyé(s)');
    expect(racine().textContent).toContain('à réaffecter à la main');
    expect(succes).toHaveBeenCalled();

    precision.value = '';
    precision.dispatchEvent(new Event('input'));
    acceptation.value = '';
    acceptation.dispatchEvent(new Event('input'));
    bouton('Appliquer aux assignations').click();
    const refusee = http.expectOne(`${routes}/application`);
    expect(refusee.request.body).toEqual(jasmine.objectContaining({ precision: null, motifDAcceptation: null }));
    refusee.flush({ detail: 'Avertissements' }, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(bouton('Appliquer aux assignations').disabled).toBeFalse();
  });

  it('sans plan, le dit; une lecture refusée laisse l’écran sans plan', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(null, { status: 204, statusText: 'Aucun' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun plan pour cette équipe');
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelector('table')).toBeNull();
  });

  it('optimise avec un motif de réaffectation, puis verrouille et libère une visite', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const motif = racine().querySelector<HTMLInputElement>('#routes-motif')!;
    motif.value = 'Absence de inf.b';
    motif.dispatchEvent(new Event('input'));
    bouton('Optimiser les routes').click();
    const optimisation = http.expectOne(`${routes}/optimisation`);
    expect(optimisation.request.body).toEqual({ jour: jasmine.any(String), motif: 'Absence de inf.b' });
    optimisation.flush({ ...plan, version: 2, origine: 'Réaffectation', nonAffectees: [], verrous: { 'o-1': 'inf.b' } });
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().textContent).toContain('Toutes les interventions du jour ont une route.');
    const verrou = racine().querySelector<HTMLSelectElement>('#verrou-o-1')!;
    expect(verrou.value).toBe('inf.b');

    verrou.value = 'inf.a';
    verrou.dispatchEvent(new Event('change'));
    http.expectOne(`${routes}/verrous`).flush(null);
    await stabiliser();
    verrou.value = '';
    verrou.dispatchEvent(new Event('change'));
    const libere = http.expectOne(`${routes}/verrous`);
    expect(libere.request.body).toEqual({ occurrence: 'o-1', intervenant: null });
    libere.flush(null);
    await stabiliser();
    expect(succes).toHaveBeenCalledTimes(3);
  });

  it('une optimisation ou un verrou refusés ne figent pas l’écran', async () => {
    bouton('Optimiser les routes').click();
    http.expectOne(`${routes}/optimisation`).flush({}, { status: 500, statusText: 'Moteur indisponible' });
    await stabiliser();
    expect(bouton('Optimiser les routes').disabled).toBeFalse();
    const ecran = fixture.componentInstance as unknown as Record<string, (...a: unknown[]) => Promise<void>>;
    void ecran['verrouiller'].call(fixture.componentInstance, 'o-1', 'inf.a');
    http.expectOne(`${routes}/verrous`).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
  });
});

describe('Routes de l’équipe — sans équipe', () => {
  it('une liste d’équipes illisible laisse le choix vide', async () => {
    TestBed.configureTestingModule({ imports: [Routes], providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Routes);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/planification/equipes')).flush({}, { status: 500, statusText: 'Erreur' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    http.expectOne(urlApi('/api/referentiels/motif-de-transfert')).flush({}, { status: 500, statusText: 'Erreur' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('#application-motif option').length).toBe(0);
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('#routes-equipe option').length).toBe(0);
    http.verify();
  });
});
