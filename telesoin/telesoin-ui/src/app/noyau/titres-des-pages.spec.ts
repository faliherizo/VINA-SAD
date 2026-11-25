import { Component } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { Routes, TitleStrategy, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { routes } from '../app.routes';
import { LibellesDeLInterface } from './libelles';
import { TitresDesPages, cleDuTitre } from './titres-des-pages';

@Component({ template: '' })
class Vide {}

function titres(declarees: Routes): string[] {
  return declarees.flatMap((route) => [
    ...(typeof route.title === 'string' ? [route.title] : []),
    ...titres(route.children ?? []),
  ]);
}

describe('Titres des pages (WCAG 2.4.2, ADR-0108)', () => {
  it('chaque titre déclaré par une route passe par une clé', () => {
    expect(titres(routes).length).toBeGreaterThan(80);
    expect(titres(routes).filter((titre) => cleDuTitre(titre) === undefined)).toEqual([]);
  });

  it('suit la langue servie, sans navigation; un titre inconnu reste tel quel', async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: TitleStrategy, useExisting: TitresDesPages },
        provideRouter([
          { path: 'agenda', title: 'Agenda — VINA TÉLÉSOIN', component: Vide },
          { path: 'produit', title: 'VINA TÉLÉSOIN — soins virtuels à domicile', component: Vide },
          { path: 'autre', title: 'Autre', component: Vide },
          { path: 'sans', component: Vide },
        ]),
      ],
    });
    const titre = TestBed.inject(Title);
    const visite = await RouterTestingHarness.create('/agenda');
    TestBed.tick();
    expect(titre.getTitle()).toBe('Agenda — VINA TÉLÉSOIN');

    const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
    TestBed.inject(HttpTestingController)
      .expectOne((requete) => requete.url.endsWith('/api/interface/libelles'))
      .flush({ 'titre.agenda': 'Calendar', 'titre.vina-telesoin-soins-virtuels-a-domicile': 'VINA TÉLÉSOIN — virtual care at home' });
    await choix;
    TestBed.tick();
    expect(titre.getTitle()).toBe('Calendar — VINA TÉLÉSOIN');

    await visite.navigateByUrl('/produit');
    TestBed.tick();
    expect(titre.getTitle()).toBe('VINA TÉLÉSOIN — virtual care at home');
    await visite.navigateByUrl('/autre');
    TestBed.tick();
    expect(titre.getTitle()).toBe('Autre');
    await visite.navigateByUrl('/sans');
    TestBed.tick();
    expect(titre.getTitle()).withContext('une route sans titre garde le précédent').toBe('Autre');
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });
});
