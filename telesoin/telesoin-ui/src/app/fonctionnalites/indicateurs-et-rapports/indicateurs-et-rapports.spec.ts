import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterLink, provideRouter } from '@angular/router';

import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { IndicateursEtRapports } from './indicateurs-et-rapports';
import { VUES_DES_INDICATEURS, VueDesIndicateurs, vuesDesIndicateursOffertes } from './vues-des-indicateurs';

/** Doublures des écrans réunis : la page les range, elle ne les éprouve pas (chacun garde ses essais). */
@Component({ selector: 'ts-cibles-d-indicateurs', template: '<h1>Cibles {{ onglet() }}</h1>' })
class CiblesDouble {
  readonly onglet = input(false);
}
@Component({ selector: 'ts-rapports', template: '<h1>Rapports</h1>' })
class RapportsDouble {}
@Component({ selector: 'ts-constructeur-de-rapports', template: '<h1>Constructeur de rapports</h1>' })
class ConstructeurDouble {}
@Component({ selector: 'ts-tableaux-de-bord', template: '<h1>Tableaux de bord analytiques</h1>' })
class TableauxDouble {}
@Component({ selector: 'ts-dictionnaire-de-donnees', template: '<h1>Dictionnaire de données</h1>' })
class DictionnaireDouble {}
@Component({ selector: 'ts-extraction', template: '<h1>Extraction</h1>' })
class ExtractionDouble {}
@Component({ selector: 'ts-utilisation', template: '<h1>Utilisation</h1>' })
class UtilisationDouble {}

const TOUS = ['/rapports', '/constructeur-de-rapports', '/tableaux-de-bord', '/dictionnaire-de-donnees', '/extraction', '/utilisation'];

/** US-579 (maquette E14) : les cibles en tête, puis les écrans d'indicateurs, chacun gardé à son adresse. */
describe('Indicateurs et rapports', () => {
  let offerts: Set<string>;

  beforeEach(() => {
    offerts = new Set(TOUS);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: NavigationOfferte, useValue: { estOffert: (chemin: string) => offerts.has(chemin) } },
      ],
    });
    TestBed.overrideComponent(IndicateursEtRapports, {
      set: {
        imports: [CiblesDouble, RapportsDouble, ConstructeurDouble, TableauxDouble, DictionnaireDouble, ExtractionDouble,
          UtilisationDouble, RouterLink],
      },
    });
  });

  function monter(vue?: VueDesIndicateurs): ComponentFixture<IndicateursEtRapports> {
    const fixture = TestBed.createComponent(IndicateursEtRapports);
    if (vue !== undefined) {
      fixture.componentRef.setInput('vue', vue);
    }
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<IndicateursEtRapports>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  it('met les cibles en tête de la barre des vues, nommée, chaque vue à son adresse', () => {
    const lue = page(monter('cibles'));
    const barre = lue.querySelector('nav')!;
    expect(barre.getAttribute('aria-label')).toBe('Indicateurs et rapports');
    const liens = [...barre.querySelectorAll('a')];
    expect(liens.map((lien) => lien.textContent)).toEqual(['Cibles de Santé Québec', 'Rapports', 'Constructeur',
      'Tableaux de bord', 'Dictionnaire', 'Extraction', 'Utilisation']);
    expect(liens.map((lien) => lien.getAttribute('href'))).toEqual(VUES_DES_INDICATEURS.map((vue) => vue.chemin));
    expect(liens[0].getAttribute('aria-current')).toBe('page');
    expect(liens.filter((lien) => lien.hasAttribute('aria-current')).length).toBe(1);
  });

  it('rend les cibles dans leur onglet, et chaque écran réuni sous sa vue', () => {
    expect(page(monter('cibles')).querySelector('h1')?.textContent).toBe('Cibles true');
    const attendus: [VueDesIndicateurs, string][] = [
      ['rapports', 'Rapports'], ['constructeur', 'Constructeur de rapports'], ['tableaux-de-bord', 'Tableaux de bord analytiques'],
      ['dictionnaire', 'Dictionnaire de données'], ['extraction', 'Extraction'], ['utilisation', 'Utilisation'],
    ];
    for (const [vue, titre] of attendus) {
      const lue = page(monter(vue));
      expect(lue.querySelectorAll('h1').length).withContext(vue).toBe(1);
      expect(lue.querySelector('h1')?.textContent).withContext(vue).toBe(titre);
      expect(lue.querySelector('a[aria-current="page"]')?.getAttribute('href'))
        .toBe(VUES_DES_INDICATEURS.find((offerte) => offerte.vue === vue)!.chemin);
    }
  });

  it('ouvre les rapports par défaut', () => {
    expect(page(monter()).querySelector('h1')?.textContent).toBe('Rapports');
  });

  it('ne montre que les vues offertes : les cibles suivent l’offre des rapports', () => {
    offerts = new Set(['/rapports', '/extraction']);
    const liens = [...page(monter('rapports')).querySelectorAll('nav a')].map((lien) => lien.textContent);
    expect(liens).toEqual(['Cibles de Santé Québec', 'Rapports', 'Extraction']);
  });

  it('sans barre quand une seule vue est offerte', () => {
    offerts = new Set(['/extraction']);
    const lue = page(monter('extraction'));
    expect(lue.querySelector('nav')).toBeNull();
    expect(lue.querySelector('h1')?.textContent).toBe('Extraction');
  });

  it('dit les vues offertes dans l’ordre de la barre', () => {
    expect(vuesDesIndicateursOffertes(() => false)).toEqual([]);
    expect(vuesDesIndicateursOffertes((chemin) => chemin === '/utilisation').map((vue) => vue.vue)).toEqual(['utilisation']);
  });
});
