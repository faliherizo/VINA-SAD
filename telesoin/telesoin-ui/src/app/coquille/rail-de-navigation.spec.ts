import { Component } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { RailDeNavigation } from './rail-de-navigation';

@Component({ imports: [RailDeNavigation], template: '<ts-rail-de-navigation />' })
class Page {}

/** US-568 : le rail des rubriques offertes, la rubrique courante dépliée, l'administration à part. */
describe('Rail de navigation', () => {
  function connecter(...roles: Role[]): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'CISSS', roles,
    });
  }

  async function ouvrir(adresse: string): Promise<HTMLElement> {
    const visite = await RouterTestingHarness.create(adresse);
    visite.fixture.detectChanges();
    return visite.routeNativeElement!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: '**', component: Page }]),
      ],
    });
  });

  const liens = (racine: HTMLElement, selecteur: string) =>
    [...racine.querySelectorAll<HTMLAnchorElement>(selecteur)].map((lien) => lien.textContent?.trim());

  it('liste les rubriques du rôle dans une navigation nommée, l’administration séparée en bas', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const racine = await ouvrir('/accueil');
    expect(racine.querySelector('nav')?.getAttribute('aria-label')).toBe('Navigation principale');
    expect(liens(racine, '.rail__liste:not(.rail__liste--administration) > .rail__rubrique > .rail__lien'))
      .toEqual(['Ma journée', 'Demandes', 'Usagers', 'Agenda et tournées', 'Partenaires']);
    expect(liens(racine, '.rail__liste--administration .rail__lien')).toEqual(['Administration']);
  });

  it('ne range ni la messagerie ni les échanges dans le rail : l’entrée « Messages » de la barre y mène (US-580)', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const racine = await ouvrir('/echanges');
    expect(racine.querySelector('[aria-current]')).toBeNull();
    expect(racine.querySelector('a[href="/echanges"], a[href="/messagerie"]')).toBeNull();
  });

  it('marque la rubrique courante comme page sur sa propre page, et déplie ses destinations', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const racine = await ouvrir('/accueil');
    const journee = racine.querySelector<HTMLAnchorElement>('[data-rubrique="journee"] .rail__lien')!;
    expect(journee.getAttribute('aria-current')).toBe('page');
    expect(journee.classList).toContain('rail__lien--courant');
    expect(liens(racine, '[data-rubrique="journee"] .rail__destination'))
      .toEqual(['Tableau de bord', 'Tâches', 'À cosigner ou approuver', 'Lectures à relire']);
    expect(racine.querySelector('[data-rubrique="usagers"] .rail__lien')?.hasAttribute('aria-current')).toBeFalse();
    expect(racine.querySelector('[data-rubrique="usagers"] .rail__destinations')).toBeNull();
  });

  it('marque la rubrique d’une page plus basse comme emplacement, et sa destination comme page', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const racine = await ouvrir('/cohorte');
    expect(racine.querySelector('[data-rubrique="usagers"] .rail__lien')?.getAttribute('aria-current')).toBe('true');
    const cohorte = [...racine.querySelectorAll<HTMLAnchorElement>('.rail__destination')]
      .find((lien) => lien.getAttribute('href') === '/cohorte')!;
    expect(cohorte.getAttribute('aria-current')).toBe('page');
  });

  it('ne marque qu’une destination comme page courante, la plus précise (US-628)', async () => {
    connecter('ROLE_TS_SUPER_ADMIN');
    const racine = await ouvrir('/exploitation/modules');
    const courantes = [...racine.querySelectorAll<HTMLAnchorElement>('.rail__destination[aria-current="page"]')];
    expect(courantes.map((lien) => lien.getAttribute('href'))).toEqual(['/exploitation/modules']);
    expect(racine.querySelectorAll('.rail__destination--active').length).toBe(1);
  });

  it('déplie la destination unique d’une rubrique qui s’ouvre sur sa page propre : l’usagère y trouve son suivi', async () => {
    connecter('ROLE_TS_USAGER');
    const racine = await ouvrir('/accueil');
    expect(liens(racine, '.rail__lien')).toEqual(['Accueil']);
    expect(liens(racine, '[data-rubrique="journee"] .rail__destination')).toEqual(['Mon suivi']);
  });

  it('ne déplie pas une rubrique d’une seule destination, et n’affiche pas d’administration à qui n’en a pas', async () => {
    connecter('ROLE_TS_PARTENAIRE');
    const racine = await ouvrir('/portail-partenaire');
    expect(liens(racine, '.rail__lien')).toEqual(['Accueil', 'Partenaires']);
    expect(racine.querySelector('[data-rubrique="partenaires"] .rail__lien')?.getAttribute('href')).toBe('/portail-partenaire');
    expect(racine.querySelector('.rail__destinations')).toBeNull();
    expect(racine.querySelector('.rail__liste--administration')).toBeNull();
  });
});
