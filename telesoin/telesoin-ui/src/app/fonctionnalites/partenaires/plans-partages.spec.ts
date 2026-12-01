import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { PlanAuPortail, PlanPartage, PlansPartages } from './plans-partages';

/** Addenda 1, Q18 (ADR-0178) : au portail, le partenaire lit les plans qui lui sont ouverts, sans pouvoir les écrire. */
describe('Plans partagés au portail', () => {
  let fixture: ComponentFixture<PlansPartages>;
  let http: HttpTestingController;
  const liste = urlApi('/api/portail-partenaire/plans');
  const plan: PlanAuPortail = { acces: 'a-1', usager: 'Tremblay, Louise', type: 'PSI', titre: 'PSI de Louise',
    role: 'Aide à l’hygiène', jusquAu: '2027-04-10', portee: 'ELEMENTS_QUI_LE_CONCERNENT' };
  const lu: PlanPartage = { plan, version: 2, enVigueurLe: '2027-03-01', planComplet: false, elements: [
    { problematique: 'Autonomie', objectif: 'Hygiène assurée', moyens: 'Bain deux fois par semaine',
      responsables: ['Partenaire : EÉSAD de la Côte'], echeance: '2027-06-01', etat: 'Actif', resultatAttendu: 'Bain sans aide' },
    { problematique: 'Autonomie', objectif: 'Rangement', moyens: 'Visite', responsables: [], echeance: null, etat: 'Actif',
      resultatAttendu: null },
  ] };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(): void {
    TestBed.configureTestingModule({ imports: [PlansPartages],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PlansPartages);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('liste les plans ouverts, en lit un en lecture seule — aucun champ, aucun geste d’écriture — et le referme', async () => {
    creer();
    http.expectOne(liste).flush([plan]);
    await stabiliser();
    expect(racine().textContent).toContain('PSI de Louise');
    expect(racine().textContent).toContain('PSI — Tremblay, Louise');
    expect(racine().textContent).toContain('Votre rôle : Aide à l’hygiène.');

    const lire = racine().querySelector<HTMLButtonElement>('[aria-label="Lire le plan « PSI de Louise »"]')!;
    expect(lire.getAttribute('aria-expanded')).toBe('false');
    lire.click();
    const lecture = http.expectOne(urlApi('/api/portail-partenaire/plans/a-1'));
    expect(lecture.request.method).toBe('GET');
    lecture.flush(lu);
    await stabiliser();
    await stabiliser();
    expect(lire.getAttribute('aria-expanded')).toBe('true');
    expect(racine().textContent).toContain('Lecture seule');
    expect(racine().textContent).toContain('Vous lisez les éléments qui vous concernent.');
    expect(racine().textContent).toContain('Partenaire : EÉSAD de la Côte');
    expect(racine().textContent).toContain('Bain sans aide');
    expect(racine().textContent).toContain('Non précisé');
    expect(racine().textContent).toContain('Aucune');
    expect(racine().querySelectorAll('input, textarea, select, form').length).toBe(0);
    expect(document.activeElement?.id).toBe('titre-plan-partage');

    Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((bouton) =>
      bouton.textContent?.includes('Fermer le plan'))!.click();
    fixture.detectChanges();
    expect(racine().querySelector('article')).toBeNull();
  });

  it('le plan complet se dit, l’absence d’élément aussi; un accès retiré depuis l’affichage ne montre rien', async () => {
    creer();
    http.expectOne(liste).flush([plan]);
    await stabiliser();
    const lire = racine().querySelector<HTMLButtonElement>('[aria-label="Lire le plan « PSI de Louise »"]')!;
    lire.click();
    http.expectOne(urlApi('/api/portail-partenaire/plans/a-1')).flush({ ...lu, planComplet: true, elements: [] });
    await stabiliser();
    expect(racine().textContent).toContain('Vous lisez le plan complet.');
    expect(racine().textContent).toContain('Aucun élément de la version en vigueur ne vous concerne.');

    lire.click();
    http.expectOne(urlApi('/api/portail-partenaire/plans/a-1')).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelector('article')).toBeNull();
  });

  it('fonction fermée au type : la liste reste vide', async () => {
    creer();
    http.expectOne(liste).flush({}, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun plan partagé avec vous.');
  });
});
