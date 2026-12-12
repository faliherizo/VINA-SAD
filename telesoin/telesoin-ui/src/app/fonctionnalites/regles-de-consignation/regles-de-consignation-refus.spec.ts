import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ReglesDeConsignation } from './regles-de-consignation';

/** Soumissions vides, référentiel refusé et valeurs hors catalogue : rien ne part, rien ne casse. */
describe('Règles de consignation — gardes', () => {
  let fixture: ComponentFixture<ReglesDeConsignation>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => (racine().textContent ?? '').replace(/\s+/g, ' ');
  const bouton = (libelle: string): HTMLButtonElement =>
    [...racine().querySelectorAll('button')].find((candidat) => candidat.textContent?.includes(libelle))!;

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  const soumettre = (rang: number): void => {
    racine().querySelectorAll('form')[rang].dispatchEvent(new Event('submit', { cancelable: true }));
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [ReglesDeConsignation],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ReglesDeConsignation);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/consignation/references')).flush([]);
    http.expectOne(urlApi('/api/referentiels/profession')).flush(null, { status: 403, statusText: 'Refusé' });
    await stabiliser();
    http.expectOne(urlApi('/api/consignation/regles')).flush([]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('le référentiel des professions refusé : aucun champ à cocher, l’écran reste', () => {
    expect(racine().querySelectorAll('.champs input[type="checkbox"]').length).toBe(0);
    expect(texte()).toContain('Définir une règle');
  });

  it('une soumission au clavier ne contourne pas les champs vides', async () => {
    soumettre(0);
    soumettre(1);
    await stabiliser();
    http.expectNone(() => true);
    expect(racine().querySelector('[role="status"]')!.textContent).toBe('');
  });

  it('un compte affiché sans champ choisi n’en reconnaît aucun', async () => {
    saisir('#compte-vise', ' inf.roy ');
    await new Promise((fin) => setTimeout(fin, 300));
    // La recherche des suggestions échoue : l'écran le dit, et la saisie libre reste possible.
    http.expectOne((requete) => requete.url === urlApi('/api/organisation/intervenants-connus'))
      .flush('refus', { status: 403, statusText: 'Refusé' });
    await stabiliser();
    expect(racine().querySelector('#compte-vise-etat')!.textContent).toContain('La recherche n’a pas abouti');
    soumettre(1);
    http.expectOne(urlApi('/api/consignation/comptes/inf.roy/champs'))
      .flush({ compte: 'inf.roy', champs: [], mouvements: [] });
    await stabiliser();
    soumettre(2);
    await stabiliser();
    http.expectNone(() => true);
    expect(racine().querySelector('[role="status"]')!.textContent).toBe('Champs de inf.roy affichés.');
  });
});
