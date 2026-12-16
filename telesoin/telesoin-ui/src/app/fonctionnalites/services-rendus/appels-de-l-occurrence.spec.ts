import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { AppelsDeLOccurrence, AppelsDeLOccurrenceEncart, HeuresDeLAppel } from './appels-de-l-occurrence';
import { commeLApi } from '../../noyau/reponses-de-l-api.spec';

/** Appels reliés à une occurrence planifiée (critère 5.8, ADR-0074). */
describe('Appels de l’occurrence', () => {
  let fixture: ComponentFixture<AppelsDeLOccurrenceEncart>;
  let http: HttpTestingController;
  const url = urlApi('/api/services-rendus/occurrences/o-1/appels');
  const abouti = { appel: 'a-1', ouvertA: '2027-03-01T09:02', debut: '2027-03-01T09:03', fin: '2027-03-01T09:28',
    minutes: 25, avecVideo: true };
  const manque = commeLApi({ appel: 'a-2', ouvertA: '2027-03-01T11:00', debut: null, fin: null, minutes: null, avecVideo: false });
  const avant: AppelsDeLOccurrence = { occurrence: 'o-1', relies: [], candidats: [abouti, manque] };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => (b.getAttribute('aria-label') ?? b.textContent ?? '').includes(texte))!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [AppelsDeLOccurrenceEncart],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AppelsDeLOccurrenceEncart);
    fixture.componentRef.setInput('occurrence', 'o-1');
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('propose les appels du jour, en relie un, et en reprend les heures', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const heures: HeuresDeLAppel[] = [];
    fixture.componentInstance.heures.subscribe((reprises) => heures.push(reprises));
    http.expectOne(url).flush(avant);
    await stabiliser();
    const aRelier = racine().querySelector('[aria-label="Appels à relier"]')!;
    expect(aRelier.textContent).toContain('Appel vidéo de 09:03 à 09:28 (25 min)');
    expect(aRelier.textContent).toContain('Appel audio ouvert à 11:00, sans conversation');

    bouton('Relier l’appel ouvert à 09:02').click();
    const liaison = http.expectOne(url);
    expect(liaison.request.method).toBe('POST');
    expect(liaison.request.body).toEqual({ appel: 'a-1' });
    liaison.flush({ occurrence: 'o-1', relies: [abouti, manque], candidats: [] });
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().querySelector('[aria-label="Appels à relier"]')).toBeNull();
    expect(racine().querySelectorAll('[aria-label="Appels reliés à l\'occurrence"] button').length)
      .withContext('un appel sans conversation n’a pas d’heures à reprendre').toBe(1);

    bouton('Reprendre ces heures').click();
    expect(heures).toEqual([{ debut: '2027-03-01T09:03', fin: '2027-03-01T09:28', minutes: 25 }]);
  });

  it('sans appel ce jour-là ou sans droit, rien ne s’affiche; un refus de liaison laisse l’encart tel quel', async () => {
    http.expectOne(url).flush({ occurrence: 'o-1', relies: [], candidats: [] });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();
  });

  it('un refus de liaison laisse les appels proposés', async () => {
    http.expectOne(url).flush(avant);
    await stabiliser();
    bouton('Relier l’appel ouvert à 11:00').click();
    http.expectOne(url).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('[aria-label="Appels à relier"]')).not.toBeNull();
  });

  it('une lecture refusée masque l’encart', async () => {
    http.expectOne(url).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();
  });
});
