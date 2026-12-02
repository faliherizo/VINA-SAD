import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { DestinationOfferte } from '../../noyau/rubriques';
import { PageDeLAdministration } from './page-de-l-administration';

function reglage(chemin: string, libelle: string, precision = `À quoi sert ${libelle}`): DestinationOfferte {
  return { chemin, libelle, precision, groupe: 'Administration' };
}

const OFFERTS = [
  reglage('/organisation', 'Organisation'),
  reglage('/referentiels', 'Référentiels', 'Les listes de valeurs'),
  reglage('/roles', 'Rôles et permissions'),
  reglage('/exploitation/modules', 'Modules'),
];

/** US-579 (maquette E15) : l'espace « Administration », par familles, avec la recherche d'un réglage. */
describe('Page de l’administration', () => {
  let destinations: readonly DestinationOfferte[];
  let plansOfferts: boolean;
  let fixture: ComponentFixture<PageDeLAdministration>;

  function ouvrir(...roles: Role[]): HTMLElement {
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'C', roles });
    fixture = TestBed.createComponent(PageDeLAdministration);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function chercher(page: HTMLElement, terme: string): void {
    const champ = page.querySelector<HTMLInputElement>('#recherche-reglage')!;
    champ.value = terme;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function familles(page: HTMLElement): string[] {
    return [...page.querySelectorAll('.famille__nom')].map((nom) => nom.textContent ?? '');
  }

  beforeEach(() => {
    destinations = OFFERTS;
    plansOfferts = false;
    TestBed.configureTestingModule({
      imports: [PageDeLAdministration],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: NavigationOfferte,
          useValue: {
            rubrique: (cle: string) => (cle === 'administration' && destinations.length > 0 ? { destinations } : null),
            estOffert: (chemin: string) => chemin === '/plans-d-intervention' && plansOfferts,
          },
        },
      ],
    });
  });

  it('titre la page, puis présente les réglages par familles, dépliées, chacun avec sa phrase', () => {
    const page = ouvrir('ROLE_TS_ADMINISTRATION');
    expect(page.querySelector('h1')?.textContent).toBe('Administration');
    expect(page.querySelector('nav')?.getAttribute('aria-label')).toBe('Écrans de l’administration');
    expect(familles(page)).toEqual(['Établissement', 'Listes et libellés', 'Accès et partenaires', 'Exploitation']);
    expect([...page.querySelectorAll('h2 button')].every((bouton) => bouton.getAttribute('aria-expanded') === 'true')).toBeTrue();
    expect(page.querySelector('.famille__nombre')?.textContent).toBe('1 écran(s)');
    const lien = page.querySelector<HTMLAnchorElement>('a.reglage')!;
    expect(lien.getAttribute('href')).toBe('/organisation');
    expect(lien.textContent).toContain('À quoi sert Organisation');
    expect(page.querySelector('[role="status"]')?.textContent).toBe('');
  });

  it('replie et déplie une famille au bouton de son titre, relié à sa liste', () => {
    const page = ouvrir('ROLE_TS_ADMINISTRATION');
    const bouton = page.querySelector<HTMLButtonElement>('h2 button')!;
    const liste = page.querySelector(`#${bouton.getAttribute('aria-controls')}`)!;
    bouton.click();
    fixture.detectChanges();
    expect(bouton.getAttribute('aria-expanded')).toBe('false');
    expect(liste.hasAttribute('hidden')).toBeTrue();
    bouton.click();
    fixture.detectChanges();
    expect(bouton.getAttribute('aria-expanded')).toBe('true');
    expect(liste.hasAttribute('hidden')).toBeFalse();
  });

  it('filtre les réglages à la recherche, déplie ce qui répond et annonce le nombre', () => {
    const page = ouvrir('ROLE_TS_ADMINISTRATION');
    page.querySelector<HTMLButtonElement>('h2 button')!.click();
    fixture.detectChanges();
    chercher(page, 'valeurs');
    expect(familles(page)).toEqual(['Listes et libellés']);
    expect(page.querySelector('[role="status"]')?.textContent).toBe('1 réglage(s) correspondent.');

    chercher(page, 'zzz');
    expect(familles(page)).toEqual([]);
    expect(page.querySelector('h1')?.textContent).toBe('Administration');
    expect(page.querySelector('[role="status"]')?.textContent).toBe('Aucun réglage ne correspond à « zzz ». Retirez un mot pour élargir.');

    chercher(page, 'organisation');
    expect(page.querySelector('h2 button')?.getAttribute('aria-expanded')).toBe('true');
  });

  it('ajoute les types et gabarits de plan aux outils cliniques, à qui peut configurer les plans', () => {
    plansOfferts = true;
    const page = ouvrir('ROLE_TS_PILOTAGE');
    expect(familles(page)).toContain('Outils cliniques');
    const lien = page.querySelector<HTMLAnchorElement>('a[href="/parametrage/types-de-plan"]');
    expect(lien?.textContent).toContain('Types et gabarits de plan');
  });

  it('ne propose pas les types de plan sans l’écran des plans', () => {
    expect(ouvrir('ROLE_TS_PILOTAGE').querySelector('a[href="/parametrage/types-de-plan"]')).toBeNull();
  });

  it('ne propose pas les types de plan sans la permission de configurer les plans', () => {
    plansOfferts = true;
    expect(ouvrir('ROLE_TS_ADMINISTRATION').querySelector('a[href="/parametrage/types-de-plan"]')).toBeNull();
  });

  it('sans aucun réglage offert, le dit et ramène à l’accueil', () => {
    destinations = [];
    plansOfferts = true;
    const page = ouvrir('ROLE_TS_INTERVENANT');
    expect(page.querySelector('h1')?.textContent).toBe('Aucun réglage ne vous est offert.');
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/accueil');
  });
});
