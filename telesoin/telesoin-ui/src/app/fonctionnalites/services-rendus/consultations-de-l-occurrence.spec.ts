import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ConsultationsDeLOccurrence, ConsultationsDeLOccurrenceEncart } from './consultations-de-l-occurrence';

/** Consultations consignées reliées à une occurrence planifiée (critère 5.8, ADR-0076). */
describe('Consultations de l’occurrence', () => {
  let fixture: ComponentFixture<ConsultationsDeLOccurrenceEncart>;
  let http: HttpTestingController;
  const url = urlApi('/api/services-rendus/occurrences/o-1/consultations');
  const suivi = { consultation: 'c-1', realiseeA: '2027-03-01T09:10', motif: 'Suivi de plaie', auteur: 'inf.a' };
  const sansMotif = { consultation: 'c-2', realiseeA: '2027-03-01T14:00', motif: '', auteur: 'inf.b' };
  const avant: ConsultationsDeLOccurrence = { occurrence: 'o-1', reliees: [], candidates: [suivi, sansMotif] };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(etiquette: string): HTMLButtonElement {
    return racine().querySelector<HTMLButtonElement>(`[aria-label="${etiquette}"]`)!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ConsultationsDeLOccurrenceEncart],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ConsultationsDeLOccurrenceEncart);
    fixture.componentRef.setInput('occurrence', 'o-1');
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('propose les consultations du jour et en relie une', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(url).flush(avant);
    await stabiliser();
    const aRelier = racine().querySelector('[aria-label="Consultations à relier"]')!;
    expect(aRelier.textContent).toContain('Consultation de 09:10 par inf.a — Suivi de plaie');
    expect(aRelier.textContent).toContain('Consultation de 14:00 par inf.b');

    bouton('Relier la consultation de 09:10').click();
    const liaison = http.expectOne(url);
    expect(liaison.request.method).toBe('POST');
    expect(liaison.request.body).toEqual({ consultation: 'c-1' });
    liaison.flush({ occurrence: 'o-1', reliees: [suivi], candidates: [sansMotif] });
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().querySelector('[aria-label="Consultations reliées à l\'occurrence"]')!.textContent)
      .toContain('Reliée : Consultation de 09:10');
  });

  it('un refus de liaison laisse les consultations proposées', async () => {
    http.expectOne(url).flush(avant);
    await stabiliser();
    bouton('Relier la consultation de 14:00').click();
    http.expectOne(url).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('[aria-label="Consultations à relier"]')).not.toBeNull();
  });

  it('sans consultation ce jour-là ou sans droit, rien ne s’affiche', async () => {
    http.expectOne(url).flush({ occurrence: 'o-1', reliees: [], candidates: [] });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();
  });

  it('une lecture refusée masque l’encart', async () => {
    http.expectOne(url).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();
  });
});
