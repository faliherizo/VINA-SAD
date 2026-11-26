import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { LibellesDeLInterface } from '../../noyau/libelles';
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

  afterEach(() => {
    http.verify();
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  it('ADR-0122 — relue en anglais; une note sans version anglaise et les notes de livraison s’annoncent en français', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush(NOUVEAUTES);
    await stabiliser(fixture);
    expect(page.querySelector('.note__titre')!.hasAttribute('lang')).toBeFalse();

    const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
    http.expectOne(urlApi('/api/interface/libelles')).flush({
      'ecran.nouveautes.note-en-francais': 'This note has no English version: it is shown in French.',
    });
    await choix;
    fixture.detectChanges();
    const element = { rubrique: 'NOUVEAUTE', publicVise: 'UTILISATEURS', texte: 'JSON Lines export' };
    http.expectOne(urlApi('/api/nouveautes')).flush({
      ...NOUVEAUTES,
      notesDeVersion: [
        { numeroDeVersion: '2.4.0', titre: 'December release', publieeLe: '2026-12-01', dateDEffet: '2026-12-08',
          enVigueur: false, elements: [element], langue: 'en' },
        { numeroDeVersion: '2.3.0', titre: 'Mise à jour de novembre', publieeLe: '2026-11-01', dateDEffet: '2026-11-08',
          enVigueur: true, elements: [{ ...element, texte: 'Menu réorganisé' }], langue: 'fr' },
        { numeroDeVersion: '2.2.0', titre: 'Ancienne', publieeLe: '2026-10-01', dateDEffet: '2026-10-08',
          enVigueur: true, elements: [{ ...element, texte: 'Rien' }] },
      ],
    });
    await stabiliser(fixture);

    const annonces = page.querySelectorAll('.annonce');
    expect(annonces[0]!.querySelector('h3 span')!.hasAttribute('lang')).toBeFalse();
    expect(annonces[0]!.querySelector('.annonce__elements')!.hasAttribute('lang')).toBeFalse();
    expect(annonces[0]!.textContent).not.toContain('This note has no English version');
    expect(annonces[1]!.querySelector('h3 span')!.getAttribute('lang')).toBe('fr');
    expect(annonces[1]!.querySelector('.annonce__elements')!.getAttribute('lang')).toBe('fr');
    expect(annonces[1]!.textContent).toContain('This note has no English version: it is shown in French.');
    expect(annonces[2]!.querySelector('h3 span')!.getAttribute('lang')).withContext('serveur antérieur').toBe('fr');
    expect(page.querySelector('.note__titre')!.getAttribute('lang')).toBe('fr');
    expect(page.getAttribute('lang')).toBe('en');
  });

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

  it('Devis 15.3 — présente chaque note de version par rubrique et par public, avec sa date d’effet', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush({
      ...NOUVEAUTES,
      notesDeVersion: [
        {
          numeroDeVersion: '2.4.0',
          titre: 'Mise à jour de décembre',
          publieeLe: '2026-12-01',
          dateDEffet: '2026-12-08',
          enVigueur: false,
          elements: [
            { rubrique: 'NOUVEAUTE', publicVise: 'UTILISATEURS', texte: 'Export JSON Lines' },
            { rubrique: 'ACTION_ATTENDUE', publicVise: 'ADMINISTRATEURS', texte: 'Relire le dictionnaire' },
            { rubrique: 'ACTION_ATTENDUE', publicVise: 'UTILISATEURS', texte: 'Se reconnecter' },
          ],
        },
        {
          numeroDeVersion: '2.3.0',
          titre: 'Mise à jour de novembre',
          publieeLe: '2026-11-01',
          dateDEffet: '2026-11-08',
          enVigueur: true,
          elements: [{ rubrique: 'MODIFICATION', publicVise: 'UTILISATEURS', texte: 'Menu réorganisé' }],
        },
      ],
    });
    await stabiliser(fixture);

    const annonces = page.querySelectorAll('.annonce');
    expect(annonces.length).toBe(2);
    expect(annonces[0]!.querySelector('h3')!.textContent).toContain('Version 2.4.0 — Mise à jour de décembre');
    expect(annonces[0]!.querySelector('.ts-badge')!.textContent).toContain('À venir');
    expect(annonces[0]!.querySelector('time[datetime="2026-12-08"]')).not.toBeNull();
    const rubriques = Array.from(annonces[0]!.querySelectorAll('h4')).map((titre) => titre.textContent?.trim());
    expect(rubriques).toEqual(['Nouveautés', 'Actions attendues']);
    const publics = Array.from(annonces[0]!.querySelectorAll('.annonce__public')).map((p) => p.textContent?.trim());
    expect(publics).toEqual(['Pour les utilisateurs', 'Pour les utilisateurs', 'Pour les administrateurs']);
    expect(annonces[1]!.querySelector('.ts-badge')!.textContent).toContain('En vigueur');
    expect(page.querySelector('[role="status"]')!.textContent)
      .toContain('Version 0.1.0-SNAPSHOT, 2 notes de livraison, 2 notes de version.');
  });

  it('dit qu’aucune note de version n’est publiée, même d’un serveur qui n’en connaît pas', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush({
      ...NOUVEAUTES,
      notesDeVersion: [
        {
          numeroDeVersion: '2.4.0', titre: 'Unique', publieeLe: '2026-12-01', dateDEffet: '2026-12-08',
          enVigueur: false, elements: [],
        },
      ],
    });
    await stabiliser(fixture);
    expect(page.querySelector('[role="status"]')!.textContent).toContain('1 note de version.');

    fixture.destroy();
    fixture = TestBed.createComponent(Nouveautes);
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne(urlApi('/api/nouveautes')).flush(NOUVEAUTES);
    await stabiliser(fixture);
    expect(page.textContent).toContain('Aucune note de version publiée pour le moment.');
  });

  it('dit les nouveautés indisponibles quand le serveur ne répond pas', async () => {
    http.expectOne(urlApi('/api/nouveautes')).flush('panne', { status: 503, statusText: 'Panne' });
    await stabiliser(fixture);

    expect(page.textContent).toContain('Les nouveautés sont indisponibles pour le moment.');
    expect(page.querySelector('.note')).toBeNull();
  });
});
