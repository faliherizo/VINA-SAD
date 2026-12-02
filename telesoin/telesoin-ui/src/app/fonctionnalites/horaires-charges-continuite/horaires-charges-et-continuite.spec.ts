import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterLink, provideRouter } from '@angular/router';

import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { HorairesChargesEtContinuite } from './horaires-charges-et-continuite';
import { VueDeLEquipe, ongletDeLaVue, ongletsOfferts } from './vues-de-l-equipe';

/** Doublures des écrans réunis : la page les range, elle ne les éprouve pas (chacun garde ses essais). */
@Component({ selector: 'ts-disponibilites-de-l-equipe', template: '<h1>Disponibilités</h1>' })
class DisponibilitesDouble {}
@Component({ selector: 'ts-horaires', template: '<h1>Gestion des horaires</h1>' })
class HorairesDouble {}
@Component({ selector: 'ts-mon-horaire', template: '<h1>Mon horaire</h1>' })
class MonHoraireDouble {}
@Component({ selector: 'ts-charge-de-travail', template: '<h1>Charge de travail</h1>' })
class ChargeDouble {}
@Component({ selector: 'ts-charges-de-cas', template: '<h1>Charges de cas</h1>' })
class ChargesDeCasDouble {}
@Component({ selector: 'ts-continuite', template: '<h1>Continuité des suivis</h1>' })
class ContinuiteDouble {}
@Component({ selector: 'ts-changements-de-situation', template: '<h1>Changements de situation</h1>' })
class ChangementsDouble {}
@Component({ selector: 'ts-absences-et-continuite', template: '<aside>Panneau</aside>' })
class PanneauDouble {}

const TOUS = [
  '/disponibilites-de-l-equipe', '/horaires', '/mon-horaire', '/charge-de-travail', '/charges-de-cas', '/continuite',
  '/changements-de-situation',
];

/** US-576 (maquette E10) : la page réunit sept écrans en trois onglets, chacun gardé à son adresse. */
describe('Horaires, charges et continuité', () => {
  let offerts: Set<string>;

  beforeEach(() => {
    offerts = new Set(TOUS);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: NavigationOfferte, useValue: { estOffert: (chemin: string) => offerts.has(chemin) } },
      ],
    });
    TestBed.overrideComponent(HorairesChargesEtContinuite, {
      set: {
        imports: [
          DisponibilitesDouble, HorairesDouble, MonHoraireDouble, ChargeDouble, ChargesDeCasDouble, ContinuiteDouble,
          ChangementsDouble, PanneauDouble, RouterLink,
        ],
      },
    });
  });

  function monter(vue: VueDeLEquipe): ComponentFixture<HorairesChargesEtContinuite> {
    const fixture = TestBed.createComponent(HorairesChargesEtContinuite);
    fixture.componentRef.setInput('vue', vue);
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<HorairesChargesEtContinuite>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function liens(fixture: ComponentFixture<HorairesChargesEtContinuite>, nom: string): HTMLAnchorElement[] {
    return [...page(fixture).querySelectorAll<HTMLAnchorElement>(`nav[aria-label="${nom}"] a`)];
  }

  it('trois onglets, l’onglet courant marqué; les vues de l’onglet, la vue courante est la page', () => {
    const fixture = monter('charges-de-cas');

    const onglets = liens(fixture, 'Horaires, charges et continuité');
    expect(onglets.map((lien) => lien.textContent?.trim())).toEqual(['Horaires et disponibilités', 'Charges', 'Continuité']);
    expect(onglets.map((lien) => lien.getAttribute('href'))).toEqual(['/disponibilites-de-l-equipe', '/charge-de-travail', '/continuite']);
    expect(onglets.map((lien) => lien.getAttribute('aria-current'))).toEqual([null, 'true', null]);
    expect(onglets[1].classList).toContain('actif');

    const vues = liens(fixture, 'Vues de l’onglet Charges');
    expect(vues.map((lien) => lien.textContent?.trim())).toEqual(['Charge de travail', 'Charges de cas']);
    expect(vues.map((lien) => lien.getAttribute('aria-current'))).toEqual([null, 'page']);
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Charges de cas');
    expect(page(fixture).querySelector('ts-absences-et-continuite')).withContext('panneau à côté des charges').not.toBeNull();
  });

  it('l’onglet qui mène à la vue affichée est la page même', () => {
    const fixture = monter('charge-de-travail');
    expect(liens(fixture, 'Horaires, charges et continuité')[1].getAttribute('aria-current')).toBe('page');
  });

  for (const [vue, titre, panneau] of [
    ['disponibilites', 'Disponibilités', true],
    ['horaires', 'Gestion des horaires', true],
    ['mon-horaire', 'Mon horaire', false],
    ['continuite', 'Continuité des suivis', false],
    ['changements-de-situation', 'Changements de situation', false],
  ] as const) {
    it(`rend la vue « ${vue} » telle quelle${panneau ? ', avec le panneau' : ', sans panneau'}`, () => {
      const fixture = monter(vue);
      expect(page(fixture).querySelector('h1')?.textContent).toBe(titre);
      expect(page(fixture).querySelector('ts-absences-et-continuite') !== null).toBe(panneau);
      expect(page(fixture).querySelector('.disposition')!.classList.contains('disposition--avec-panneau')).toBe(panneau);
    });
  }

  it('une vue non offerte n’est pas proposée; un onglet sans vue offerte disparaît', () => {
    offerts = new Set(['/mon-horaire', '/charge-de-travail']);
    const fixture = monter('charge-de-travail');
    expect(liens(fixture, 'Horaires, charges et continuité').map((lien) => lien.getAttribute('href')))
      .toEqual(['/mon-horaire', '/charge-de-travail']);
    expect(page(fixture).querySelector('nav.sous-vues')).withContext('une seule vue dans l’onglet').toBeNull();
    expect(page(fixture).querySelector('ts-absences-et-continuite')).withContext('rien à dire au panneau').toBeNull();
  });

  it('une seule vue offerte — l’intervenante et son horaire — : aucune navigation', () => {
    offerts = new Set(['/mon-horaire']);
    const fixture = monter('mon-horaire');
    expect(page(fixture).querySelector('nav')).toBeNull();
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Mon horaire');
  });

  it('sans vue donnée par la route, c’est « Mon horaire »', () => {
    const fixture = TestBed.createComponent(HorairesChargesEtContinuite);
    fixture.detectChanges();
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Mon horaire');
  });

  it('le rangement : onglets offerts et onglet de chaque vue', () => {
    expect(ongletsOfferts(() => false)).toEqual([]);
    expect(ongletsOfferts((chemin) => chemin === '/changements-de-situation')).toEqual([
      { onglet: 'continuite', chemin: '/changements-de-situation', vues: [{ vue: 'changements-de-situation', chemin: '/changements-de-situation' }] },
    ]);
    expect(ongletDeLaVue('mon-horaire')).toBe('horaires');
    expect(ongletDeLaVue('charges-de-cas')).toBe('charges');
    expect(ongletDeLaVue('changements-de-situation')).toBe('continuite');
  });
});
