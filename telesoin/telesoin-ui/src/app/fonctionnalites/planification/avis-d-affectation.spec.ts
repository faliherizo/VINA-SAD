import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { AvisDAffectation, AvisDAffectationEncart, enClair } from './avis-d-affectation';

/** Avis d'affectation de l'intervenant (critère 6.5, ADR-0069) : lecture, prise de connaissance, rien sans avis. */
describe('Avis d’affectation', () => {
  let fixture: ComponentFixture<AvisDAffectationEncart>;
  let http: HttpTestingController;
  const url = urlApi('/api/planification/mes-avis-d-affectation');
  const confiee: AvisDAffectation = {
    identifiant: 'a-1', occurrence: 'o-1', debut: '2026-11-24T10:00', nature: 'CONFIEE',
    natureEnClair: 'Intervention qui vous est confiée', motif: 'Plan de routes — Absence de l’intervenant',
    par: 'pilote', le: '2026-11-23T15:00', prisEnConnaissance: false,
  };
  const retiree: AvisDAffectation = { ...confiee, identifiant: 'a-2', nature: 'RETIREE',
    natureEnClair: 'Intervention qui vous est retirée', prisEnConnaissance: true };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [AvisDAffectationEncart],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AvisDAffectationEncart);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre les avis, le nombre à lire, et marque lu celui dont on prend connaissance', async () => {
    http.expectOne(url).flush([confiee, retiree]);
    await stabiliser();
    expect(racine().textContent).toContain('1 avis à lire');
    expect(racine().textContent).toContain('Intervention qui vous est confiée — 2026-11-24 à 10 h 00');
    expect(racine().textContent).toContain('Lu');
    const bouton = racine().querySelector<HTMLButtonElement>('button')!;
    expect(bouton.getAttribute('aria-label')).toContain('confiée');
    bouton.click();
    http.expectOne(`${url}/a-1/prise-de-connaissance`).flush({ ...confiee, prisEnConnaissance: true });
    await stabiliser();
    expect(racine().textContent).toContain('0 avis à lire');
    expect(racine().querySelector('button')).toBeNull();
  });

  it('un refus de prise de connaissance laisse l’avis à lire', async () => {
    http.expectOne(url).flush([confiee]);
    await stabiliser();
    racine().querySelector<HTMLButtonElement>('button')!.click();
    http.expectOne(`${url}/a-1/prise-de-connaissance`).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().textContent).toContain('1 avis à lire');
  });

  it('sans avis, ou si la lecture échoue, rien ne s’affiche', async () => {
    http.expectOne(url).flush({}, { status: 403, statusText: 'Refusé' });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();
  });

  it('écrit un instant local en clair, minuit compris', () => {
    http.expectOne(url).flush([]);
    expect(enClair('2026-11-24T09:05')).toBe('2026-11-24 à 09 h 05');
    expect(enClair('2026-11-24')).toBe('2026-11-24 à 00 h 00');
  });
});
