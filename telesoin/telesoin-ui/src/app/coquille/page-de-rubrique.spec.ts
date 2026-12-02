import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { PageDeRubrique } from './page-de-rubrique';

/** US-568 : la page d'atterrissage d'une rubrique liste ses destinations offertes. */
describe('Page d’une rubrique', () => {
  let fixture: ComponentFixture<PageDeRubrique>;

  function ouvrir(cle: string, ...roles: Role[]): HTMLElement {
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'C', roles });
    fixture = TestBed.createComponent(PageDeRubrique);
    fixture.componentRef.setInput('cle', cle);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [PageDeRubrique],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
  });

  it('titre la page du nom de la rubrique et liste ses destinations avec leur phrase', () => {
    const page = ouvrir('usagers', 'ROLE_TS_INTERVENANT');
    expect(page.querySelectorAll('h1').length).toBe(1);
    expect(page.querySelector('h1')?.textContent).toBe('Usagers');
    expect(page.querySelector('.ts-entete-page__precision')?.textContent).toContain('Trouver, inscrire et suivre');
    const liens = [...page.querySelectorAll<HTMLAnchorElement>('a.destination')];
    expect(liens[0].getAttribute('href')).toBe('/registre-usagers');
    expect(liens[0].textContent).toContain('Registre, rapatriement du dossier clinique');
  });

  it('ne sous-titre pas une rubrique dont les destinations viennent d’un seul groupe du plan', () => {
    const page = ouvrir('demandes', 'ROLE_TS_INTERVENANT');
    expect(page.querySelectorAll('a.destination').length).toBe(2);
    expect(page.querySelector('h2')).toBeNull();
    expect(page.querySelector('section')?.hasAttribute('aria-labelledby')).toBeFalse();
  });

  it('sépare sous leur nom les groupes du plan d’une rubrique hétérogène', () => {
    const page = ouvrir('administration', 'ROLE_TS_INTERVENANT');
    expect([...page.querySelectorAll('h2')].map((titre) => titre.textContent)).toEqual(['Configuration', 'Équipement']);
    const section = page.querySelector('section')!;
    expect(section.getAttribute('aria-labelledby')).toBe(page.querySelector('h2')!.id);
  });

  it('dit qu’une rubrique n’est pas offerte, et ramène à l’accueil', () => {
    const page = ouvrir('indicateurs', 'ROLE_TS_INTERVENANT');
    expect(page.querySelector('h1')?.textContent).toBe('Cette rubrique ne vous est pas offerte, ou n’existe pas.');
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/accueil');
  });

  it('omet la phrase d’une rubrique qui n’en a pas', () => {
    const page = ouvrir('journee', 'ROLE_TS_INTERVENANT');
    expect(page.querySelector('h1')?.textContent).toBe('Ma journée');
    expect(page.querySelector('.ts-entete-page__precision')).toBeNull();
  });
});
