import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterLink, provideRouter } from '@angular/router';

import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { PartenairesDeLEtablissement, VueDesPartenaires } from './partenaires-de-l-etablissement';

/** Doublures des écrans réunis : la page les range, elle ne les éprouve pas. */
@Component({ selector: 'ts-repertoire-des-partenaires', template: '<h1>Répertoire des partenaires</h1>' })
class RepertoireDouble {}
@Component({ selector: 'ts-mandats-des-partenaires', template: '<h1>Mandats des partenaires</h1>' })
class MandatsDouble {}

/** US-578 (maquette E13 a) : le répertoire et les mandats en cours, deux vues de la page « Partenaires ». */
describe('Partenaires de l’établissement', () => {
  let offerts: Set<string>;

  beforeEach(() => {
    offerts = new Set(['/partenaires', '/mandats-partenaires']);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: NavigationOfferte, useValue: { estOffert: (chemin: string) => offerts.has(chemin) } },
      ],
    });
    TestBed.overrideComponent(PartenairesDeLEtablissement, {
      set: { imports: [RepertoireDouble, MandatsDouble, RouterLink] },
    });
  });

  function monter(vue?: VueDesPartenaires): ComponentFixture<PartenairesDeLEtablissement> {
    const fixture = TestBed.createComponent(PartenairesDeLEtablissement);
    if (vue) {
      fixture.componentRef.setInput('vue', vue);
    }
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<PartenairesDeLEtablissement>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function liens(fixture: ComponentFixture<PartenairesDeLEtablissement>): HTMLAnchorElement[] {
    return [...page(fixture).querySelectorAll<HTMLAnchorElement>('nav[aria-label="Vues de la page Partenaires"] a')];
  }

  it('deux vues à leur adresse; la vue des mandats est la page courante', () => {
    const fixture = monter('mandats');
    const vues = liens(fixture);
    expect(vues.map((lien) => lien.textContent?.trim())).toEqual(['Répertoire', 'Mandats en cours']);
    expect(vues.map((lien) => lien.getAttribute('href'))).toEqual(['/partenaires', '/mandats-partenaires']);
    expect(vues.map((lien) => lien.getAttribute('aria-current'))).toEqual([null, 'page']);
    expect(vues[1].classList).toContain('actif');
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Mandats des partenaires');
  });

  it('sans vue donnée par la route, c’est le répertoire', () => {
    const fixture = monter();
    expect(liens(fixture).map((lien) => lien.getAttribute('aria-current'))).toEqual(['page', null]);
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Répertoire des partenaires');
  });

  it('une seule vue offerte : aucune navigation, l’écran seul', () => {
    offerts = new Set(['/mandats-partenaires']);
    const fixture = monter('mandats');
    expect(page(fixture).querySelector('nav')).toBeNull();
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Mandats des partenaires');
  });
});
