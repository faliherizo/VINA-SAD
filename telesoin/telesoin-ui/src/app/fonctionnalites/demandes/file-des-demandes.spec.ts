import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { FileDesDemandes } from './file-des-demandes';
import { Demande } from './service-demandes';

/** Une demande de la file, aux valeurs fictives. */
export function demandeDEssai(identifiant: string, autres: Partial<Demande> = {}): Demande {
  return {
    identifiant,
    usager: 'u-' + identifiant,
    nomUsager: 'Arsenault, Gérard',
    service: { id: 's1', code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers', active: true },
    programme: null,
    territoire: 'GASPE',
    provenance: { id: 'p1', code: 'CH', libelle: 'Centre hospitalier', active: true },
    priorite: { id: 'r1', code: 'REGULIERE', libelle: 'Régulière', active: true },
    urgente: false,
    objet: 'Soins de plaie',
    elementsManquants: null,
    recueA: '2027-03-01T15:00:00Z',
    echeance: null,
    echue: false,
    equipe: { identifiant: 'e1', libelle: 'SAD Nord' },
    intervenant: null,
    etat: 'RECUE',
    libelleEtat: 'Reçue',
    nature: 'NOUVELLE',
    transitions: [],
    premiereInterventionA: null,
    ...autres,
  };
}

/**
 * File de travail des demandes (critère 2.1, US-574, maquette E02) : catégories comptées, filtres service et
 * territoire lus en base, tableau dans l'ordre du serveur, mots plutôt que couleurs, page suivante qui garde le fil.
 */
describe('File des demandes', () => {
  let fixture: ComponentFixture<FileDesDemandes>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const territoires = [
    { code: 'GASPE', libelle: 'RLS de La Côte-de-Gaspé', pointsDeService: 1, actif: true },
    { code: 'ROCHER', libelle: 'RLS du Rocher-Percé', pointsDeService: 0, actif: false },
  ];

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function page(elements: Demande[], total = elements.length, numeroPage = 0) {
    return { elements, numeroPage, taillePage: 25, total };
  }

  async function servirLaFile(elements: Demande[], total = elements.length, numeroPage = 0): Promise<URLSearchParams> {
    const requete = http.expectOne((r) => r.url === urlApi('/api/demandes'));
    const parametres = new URLSearchParams(requete.request.params.toString());
    requete.flush(page(elements, total, numeroPage));
    http.expectOne(urlApi('/api/demandes/compteurs')).flush({ OUVERTES: total, URGENTES: 1 });
    await stabiliser();
    return parametres;
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  function choisir(selecteur: string, valeur: string): void {
    const liste = racine().querySelector<HTMLSelectElement>(selecteur)!;
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [FileDesDemandes],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FileDesDemandes);
    fixture.detectChanges();
    expect(racine().querySelector('.ts-squelette')).not.toBeNull();
    expect(racine().textContent).toContain('Lecture de la file…');
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush([{ id: 's1', code: 'SI', libelle: 'Soins infirmiers', active: true }]);
    http.expectOne(urlApi('/api/organisation/territoires')).flush(territoires);
  });

  afterEach(() => http.verify());

  it('dit chaque demande en mots, dans l’ordre du serveur, avec les catégories comptées', async () => {
    await servirLaFile([
      demandeDEssai('d1', { urgente: true, echeance: '2027-03-02T15:00:00Z', echue: true, elementsManquants: 'Ordonnance' }),
      demandeDEssai('d2', { intervenant: 'inf.roy' }),
    ], 24);

    const rangees = racine().querySelectorAll('tbody tr');
    expect(rangees.length).toBe(2);
    expect(rangees[0].textContent).toContain('Urgente');
    expect(rangees[0].textContent).toContain('échue');
    expect(rangees[0].textContent).toContain('Incomplète : Ordonnance');
    expect(rangees[0].textContent).toContain('Non assignée (SAD Nord)');
    expect(rangees[1].textContent).toContain('inf.roy (SAD Nord)');
    expect(rangees[1].textContent).toContain('Aucune');
    expect(rangees[0].querySelector('a')!.getAttribute('href')).toBe('/demandes/d1');
    expect(rangees[0].querySelector('td')!.getAttribute('data-titre')).toBe('Priorité');
    expect(racine().querySelector('caption')!.textContent).toContain('Demandes — Toutes');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('2 demande(s) affichée(s) sur 24.');
    // Une liste nommée garde son rôle : un rôle « group » orphelinait ses éléments (WCAG 1.3.1).
    const categories = racine().querySelector('ul.filtres')!;
    expect(categories.hasAttribute('role')).toBeFalse();
    expect(categories.getAttribute('aria-label')).toBe('Catégories de la file');
    expect(bouton('Urgentes').textContent).toContain('Urgentes (1)');
    expect(bouton('Toutes').getAttribute('aria-pressed')).toBe('true');
    expect(bouton('Échues').textContent).toContain('(0)');
    const options = Array.from(racine().querySelectorAll<HTMLOptionElement>('#file-territoire option')).map((o) => o.textContent?.trim());
    expect(options).toEqual(['Tous les territoires', 'RLS de La Côte-de-Gaspé', 'RLS du Rocher-Percé (désactivé)']);
  });

  it('filtre par catégorie, service et territoire, chaque fois depuis la première page (US-574, Q-E02-1)', async () => {
    await servirLaFile([demandeDEssai('d1')]);

    bouton('Urgentes').click();
    let parametres = await servirLaFile([demandeDEssai('d1', { urgente: true })]);
    expect(parametres.get('categorie')).toBe('URGENTES');
    expect(bouton('Urgentes').getAttribute('aria-pressed')).toBe('true');
    expect(racine().querySelector('caption')!.textContent).toContain('Demandes — Urgentes');

    choisir('#file-service', 's1');
    parametres = await servirLaFile([demandeDEssai('d1')]);
    expect(parametres.get('service')).toBe('s1');

    choisir('#file-territoire', 'GASPE');
    parametres = await servirLaFile([]);
    expect(parametres.get('territoire')).toBe('GASPE');
    expect(parametres.get('service')).toBe('s1');
    expect(parametres.get('page')).toBe('0');
    expect(racine().textContent).toContain('Aucune demande dans cette catégorie.');
    expect(racine().querySelector('table')).toBeNull();
  });

  it('ajoute la page suivante et porte le focus sur la première demande ajoutée', async () => {
    await servirLaFile([demandeDEssai('d1')], 30);
    bouton('Afficher plus de demandes').click();
    const parametres = await servirLaFile([demandeDEssai('d2')], 30, 1);
    expect(parametres.get('page')).toBe('1');
    await stabiliser();
    expect(racine().querySelectorAll('tbody tr').length).toBe(2);
    expect(document.activeElement?.id).toBe('demande-d2');
    expect(racine().textContent).not.toContain('Afficher plus de demandes');
  });

  it('une page suivante vide ne déplace pas le focus', async () => {
    await servirLaFile([demandeDEssai('d1')], 30);
    bouton('Afficher plus de demandes').click();
    await servirLaFile([], 30, 1);
    expect(racine().querySelectorAll('tbody tr').length).toBe(1);
  });

  it('en panne, le dit, garde les filtres, et réessaie', async () => {
    await servirLaFile([demandeDEssai('d1')]);
    choisir('#file-territoire', 'GASPE');
    http.expectOne((r) => r.url === urlApi('/api/demandes')).flush({}, { status: 500, statusText: 'Panne' });
    http.expectOne(urlApi('/api/demandes/compteurs')).flush({});
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('La file n\'a pas pu être lue');
    expect(racine().querySelector<HTMLSelectElement>('#file-territoire')!.value).toBe('GASPE');

    bouton('Réessayer').click();
    const parametres = await servirLaFile([demandeDEssai('d1')]);
    expect(parametres.get('territoire')).toBe('GASPE');
    expect(racine().querySelector('[role="alert"]')).toBeNull();
  });

  it('relit la file quand une demande vient d’être reçue', async () => {
    await servirLaFile([demandeDEssai('d1')]);
    fixture.componentRef.setInput('version', 1);
    fixture.detectChanges();
    await servirLaFile([demandeDEssai('d0'), demandeDEssai('d1')]);
    expect(racine().querySelectorAll('tbody tr').length).toBe(2);
  });
});

describe('File des demandes, sans territoires lisibles ni services', () => {
  it('n’offre pas le filtre territoire, et la file reste lisible', async () => {
    TestBed.configureTestingModule({
      imports: [FileDesDemandes],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FileDesDemandes);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush({}, { status: 500, statusText: 'Panne' });
    http.expectOne(urlApi('/api/organisation/territoires')).flush({}, { status: 403, statusText: 'Refusé' });
    http.expectOne((r) => r.url === urlApi('/api/demandes')).flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
    http.expectOne(urlApi('/api/demandes/compteurs')).flush({});
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    const racine = fixture.nativeElement as HTMLElement;
    expect(racine.querySelector('#file-territoire')).toBeNull();
    expect(racine.querySelectorAll('#file-service option').length).toBe(1);
    http.verify();
  });
});
