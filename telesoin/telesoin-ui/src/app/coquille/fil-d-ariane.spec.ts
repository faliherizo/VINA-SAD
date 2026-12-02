import { Component } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { FilDAriane } from './fil-d-ariane';

@Component({ imports: [FilDAriane], template: '<ts-fil-d-ariane /><h1>Titre</h1>' })
class Page {}

/** US-568 : le fil d'Ariane des pages de second niveau, sans lien sur la page courante. */
describe('Fil d’Ariane', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'cohorte', title: 'Cohorte suivie — VINA TÉLÉSOIN', component: Page },
          { path: '**', component: Page },
        ]),
      ],
    });
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'CISSS', roles: ['ROLE_TS_INTERVENANT'],
    });
  });

  it('mène de la rubrique à la page, nommée et marquée comme courante', async () => {
    const visite = await RouterTestingHarness.create('/cohorte');
    visite.fixture.detectChanges();
    const nav = visite.routeNativeElement!.querySelector('nav')!;
    expect(nav.getAttribute('aria-label')).toBe('Fil d’Ariane');
    const lien = nav.querySelector('a')!;
    expect(lien.textContent?.trim()).toBe('Usagers');
    expect(lien.getAttribute('href')).toBe('/rubriques/usagers');
    expect(nav.querySelector('[aria-current="page"]')?.textContent).toBe('Cohorte suivie');
    expect(nav.querySelectorAll('li').length).toBe(2);
  });

  it('ne s’affiche pas sur une page de premier niveau', async () => {
    const visite = await RouterTestingHarness.create('/accueil');
    visite.fixture.detectChanges();
    expect(visite.routeNativeElement!.querySelector('nav')).toBeNull();
  });
});
