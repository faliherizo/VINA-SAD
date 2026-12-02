import { Component } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { Session } from '../noyau/session';
import { ThemeDeLInterface } from '../noyau/theme-de-l-interface';
import { EtatDeLaCoquille } from './etat-de-la-coquille';
import { PanneauDuCompte } from './panneau-du-compte';

@Component({ imports: [PanneauDuCompte], template: '<ts-panneau-du-compte />' })
class Page {}

/** US-568 : le panneau du compte — identité, profil, aide de l'écran, thème, nouveautés, déconnexion. */
describe('Panneau du compte', () => {
  function connecter(...roles: Role[]): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'u', nomAffichage: 'Julie Tremblay', etablissement: 'E', nomEtablissement: 'CISSS de la Gaspésie', roles,
    });
  }

  async function ouvrir(adresse: string): Promise<HTMLElement> {
    const visite = await RouterTestingHarness.create(adresse);
    visite.fixture.detectChanges();
    return visite.routeNativeElement!;
  }

  const gestes = (racine: HTMLElement) =>
    [...racine.querySelectorAll('.compte__gestes a, .compte__gestes button')].map((geste) => geste.textContent?.trim());

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([{ path: '**', component: Page }]), EtatDeLaCoquille],
    });
  });

  afterEach(() => document.documentElement.removeAttribute('data-theme'));

  it('dit qui est connecté et offre le profil, l’aide, les nouveautés, le thème et la déconnexion', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const racine = await ouvrir('/accueil');
    expect(racine.querySelector('section')?.getAttribute('aria-label')).toBe('Votre compte');
    expect(racine.querySelector('.compte__identite')?.textContent).toContain('Julie Tremblay');
    expect(racine.querySelector('.compte__identite')?.textContent).toContain('CISSS de la Gaspésie');
    expect(gestes(racine)).toEqual(['Mon compte', "Mode d'emploi", 'Nouveautés', 'Demandes de soutien', 'Thème système', 'Se déconnecter']);
  });

  it('ouvre le mode d’emploi à la section de l’écran courant, et le nomme ainsi', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const visite = await RouterTestingHarness.create('/taches');
    visite.fixture.detectChanges();
    let aide = visite.routeNativeElement!.querySelector<HTMLAnchorElement>('a[href^="/aide"]')!;
    expect(aide.getAttribute('href')).toBe('/aide?ecran=%2Ftaches');
    expect(aide.getAttribute('aria-label')).toBe("Mode d'emploi de cet écran");

    await visite.navigateByUrl('/accueil');
    visite.fixture.detectChanges();
    aide = visite.routeNativeElement!.querySelector<HTMLAnchorElement>('a[href^="/aide"]')!;
    expect(aide.getAttribute('href')).toBe('/aide');
    expect(aide.hasAttribute('aria-label')).toBeFalse();
  });

  it('change le thème, en nommant celui en vigueur', async () => {
    connecter('ROLE_TS_USAGER');
    const racine = await ouvrir('/accueil');
    const bouton = [...racine.querySelectorAll('button')].find((candidat) => candidat.textContent?.includes('Thème'))!;
    expect(bouton.getAttribute('aria-label')).toBe('Thème : Thème système. Changer de thème.');
    bouton.click();
    expect(TestBed.inject(ThemeDeLInterface).theme()).toBe('clair');
  });

  it('déconnecte, referme les panneaux et ramène à la connexion', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const racine = await ouvrir('/accueil');
    const terminer = spyOn(TestBed.inject(Session), 'terminer');
    const naviguer = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const etat = TestBed.inject(EtatDeLaCoquille);
    etat.basculerLeCompte();
    [...racine.querySelectorAll('button')].find((bouton) => bouton.textContent?.trim() === 'Se déconnecter')!.click();
    expect(terminer).toHaveBeenCalled();
    expect(naviguer).toHaveBeenCalledWith(['/connexion']);
    expect(etat.compte()).toBeFalse();
  });

  it('n’affiche pas d’identité sans session', async () => {
    const racine = await ouvrir('/accueil');
    expect(racine.querySelector('.compte__identite')).toBeNull();
  });
});
