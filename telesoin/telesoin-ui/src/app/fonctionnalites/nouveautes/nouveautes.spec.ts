import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Nouveautes, VueNouveautes } from './nouveautes';

const NOUVEAUTES: VueNouveautes = {
  version: { numero: '0.1.0-SNAPSHOT', commit: '5354a8b', construiteLe: '2026-11-17T19:48:43Z' },
  notes: [
    {
      date: '2026-11-17',
      commit: 'cd2ac48',
      titre: 'FONC-S08 : événements de sécurité',
      references: ['FONC-S08'],
    },
    { date: '2026-11-16', commit: '1f50b5d', titre: 'Registre unique des établissements', references: [] },
  ],
};

async function stabiliser<T>(fixture: ComponentFixture<T>): Promise<void> {
  await new Promise((resolution) => setTimeout(resolution, 0));
  fixture.detectChanges();
  await fixture.whenStable();
}

/** Nouveautés (FONC-S12) : la version servie et les notes de livraison, sans rien deviner. */
describe('Nouveautés', () => {
  let fixture: ComponentFixture<Nouveautes>;
  let http: HttpTestingController;
  let page: HTMLElement;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [Nouveautes],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Nouveautes);
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  it('dit qu’il charge tant que la réponse n’est pas venue', () => {
    expect(page.textContent).toContain('Chargement des nouveautés…');
    http.expectOne(urlApi('/api/nouveautes')).flush(NOUVEAUTES);
  });

  it('affiche la version, son commit, et les notes avec leurs exigences', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush(NOUVEAUTES);
    await stabiliser(fixture);

    expect(page.textContent).toContain('0.1.0-SNAPSHOT');
    expect(page.textContent).toContain('5354a8b');
    expect(page.querySelector('time[datetime="2026-11-17T19:48:43Z"]')).not.toBeNull();
    const notes = page.querySelectorAll('.note');
    expect(notes.length).toBe(2);
    expect(notes[0]!.textContent).toContain('FONC-S08 : événements de sécurité');
    expect(notes[0]!.querySelector('[aria-label="Exigences livrées"]')!.textContent).toContain('FONC-S08');
    expect(notes[1]!.querySelector('[aria-label="Exigences livrées"]')).toBeNull();
    expect(page.querySelector('[role="status"]')!.textContent).toContain('Version 0.1.0-SNAPSHOT, 2 notes de livraison.');
  });

  it('dit inconnus le commit et la date que la construction ignore', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush({
      version: { numero: '0.2.0', commit: null, construiteLe: null },
      notes: [NOUVEAUTES.notes[0]],
    });
    await stabiliser(fixture);

    expect(page.textContent).toContain('Inconnu : construite hors du dépôt git');
    expect(page.querySelector('.version time')).toBeNull();
    expect(page.querySelector('[role="status"]')!.textContent).toContain('1 note de livraison.');
  });

  it('dit les nouveautés indisponibles quand le serveur ne répond pas', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush('panne', { status: 503, statusText: 'Panne' });
    await stabiliser(fixture);

    expect(page.textContent).toContain('Les nouveautés sont indisponibles pour le moment.');
    expect(page.querySelector('.note')).toBeNull();
  });
});
