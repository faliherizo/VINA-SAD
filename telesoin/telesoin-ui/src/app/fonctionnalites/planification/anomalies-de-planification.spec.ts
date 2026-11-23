import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { AnomaliesDePlanification, VueAnomalies } from './anomalies-de-planification';

/** Anomalies de planification signalées aux responsables (critère 6.7, ADR-0072). */
describe('Anomalies de planification', () => {
  let fixture: ComponentFixture<AnomaliesDePlanification>;
  let http: HttpTestingController;
  const url = urlApi('/api/planification/equipes/e-1/anomalies');
  const releve: VueAnomalies = {
    du: '2026-11-23', au: '2026-11-29', anomalies: [
      { occurrence: 'o-1', jour: '2026-11-24', debut: '2026-11-24T09:00', lieu: null, nature: 'IMPOSSIBLE_A_PLACER',
        enClair: 'Aucune route n\'a pu accueillir l\'intervention', intervenant: null, autre: null,
        raison: 'L\'adresse du lieu n\'a pas pu être localisée.' },
      { occurrence: 'o-2', jour: '2026-11-24', debut: '2026-11-24T09:30', lieu: '150, avenue Rouleau',
        nature: 'CHEVAUCHEMENT', enClair: 'Deux interventions prévues du même intervenant se chevauchent',
        intervenant: 'inf.a', autre: '2026-11-24T09:00', raison: null },
    ],
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function relever(): void {
    racine().querySelector<HTMLButtonElement>('button')!.click();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [AnomaliesDePlanification],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AnomaliesDePlanification);
    fixture.componentRef.setInput('equipe', 'e-1');
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('relève les anomalies et dit chacune en mots : raison, intervenant, intervention chevauchée', async () => {
    relever();
    http.expectOne(url).flush(releve);
    await stabiliser();
    expect(racine().textContent).toContain('Du 2026-11-23 au 2026-11-29 : 2 anomalie(s).');
    const elements = racine().querySelectorAll('li');
    expect(elements[0].textContent).toContain('2026-11-24 à 09:00');
    expect(elements[0].textContent).toContain('Lieu inconnu');
    expect(elements[0].textContent).toContain('n\'a pas pu être localisée');
    expect(elements[1].textContent).toContain('inf.a');
    expect(elements[1].textContent).toContain('avec l\'intervention de 2026-11-24 à 09:00');
  });

  it('sans anomalie, rien n\'est listé; un refus efface le relevé', async () => {
    relever();
    http.expectOne(url).flush({ ...releve, anomalies: [] });
    await stabiliser();
    expect(racine().textContent).toContain('0 anomalie(s)');
    expect(racine().querySelector('ul')).toBeNull();
    relever();
    http.expectOne(url).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().querySelector('[role="status"]')).toBeNull();
  });
});
