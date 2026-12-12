import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { RouterLink, provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { TypesDePlan } from './types-de-plan';

/** Doublures des deux cartes réunies : elles gardent leurs propres essais. */
@Component({ selector: 'ts-ciblage-des-types-de-plan', template: '<h2>Ciblage des types de plan</h2>' })
class CiblageDouble {}
@Component({ selector: 'ts-gabarits-de-plan', template: '<h2>Gabarits de plan</h2>' })
class GabaritsDouble {}

/** US-579 : la configuration des types et des gabarits de plan, passée de l'écran des plans à l'administration. */
describe('Types et gabarits de plan', () => {
  function ouvrir(...roles: Role[]): HTMLElement {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    TestBed.overrideComponent(TypesDePlan, { set: { imports: [CiblageDouble, GabaritsDouble, RouterLink] } });
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'C', roles });
    const fixture = TestBed.createComponent(TypesDePlan);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('titre la page et rend le ciblage puis les gabarits pour le pilotage', () => {
    const page = ouvrir('ROLE_TS_PILOTAGE');
    expect(page.querySelector('h1')?.textContent).toBe('Types et gabarits de plan');
    expect([...page.querySelectorAll('h2')].map((titre) => titre.textContent)).toEqual(['Ciblage des types de plan', 'Gabarits de plan']);
  });

  it('rend aussi le ciblage et les gabarits à l’administration de l’établissement (US-635)', () => {
    const page = ouvrir('ROLE_TS_ADMINISTRATION');
    expect([...page.querySelectorAll('h2')].map((titre) => titre.textContent)).toEqual(['Ciblage des types de plan', 'Gabarits de plan']);
  });

  it('sans la permission de configurer les plans, le dit et ramène à l’administration', () => {
    const page = ouvrir('ROLE_TS_INTERVENANT');
    expect(page.querySelector('h2')).toBeNull();
    expect(page.querySelector('[role="status"]')?.textContent).toBe("La configuration des types de plan est réservée au pilotage clinique et à l'administration de l'établissement.");
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/rubriques/administration');
  });
});
