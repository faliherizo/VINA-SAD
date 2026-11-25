import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { LibellesDeLInterface } from '../noyau/libelles';
import { BadgeNiveau } from './badge-niveau';
import { cleDuNiveau } from './libelles-des-niveaux-d-alerte';

/** Le libellé d'un niveau d'alerte est administré par l'établissement (critère 1.2, ADR-0108). */
describe('Badge de niveau d’alerte', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
  });

  function rendre(niveau: 'INFORMATION' | 'VIGILANCE' | 'URGENTE' | 'CRITIQUE'): HTMLElement {
    const fixture = TestBed.createComponent(BadgeNiveau);
    fixture.componentRef.setInput('niveau', niveau);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('montre le libellé livré, puis celui que l’établissement a donné au niveau', async () => {
    const badge = rendre('CRITIQUE');
    expect(badge.textContent?.trim()).toBe('Critique');
    expect(badge.querySelectorAll('i.plein').length).toBe(4);

    const lecture = TestBed.inject(LibellesDeLInterface).charger();
    TestBed.inject(HttpTestingController)
      .expectOne(urlApi('/api/interface/libelles'))
      .flush({ 'alerte.niveau.critique.libelle': 'Rouge' });
    await lecture;
    const apres = rendre('CRITIQUE');
    expect(apres.textContent?.trim()).toBe('Rouge');
  });

  it('chaque niveau a sa clé et sa graduation', () => {
    expect(cleDuNiveau('VIGILANCE')).toBe('alerte.niveau.vigilance.libelle');
    expect(rendre('INFORMATION').textContent?.trim()).toBe('Information');
    expect(rendre('VIGILANCE').querySelectorAll('i.plein').length).toBe(2);
    expect(rendre('URGENTE').textContent?.trim()).toBe('Urgente');
  });
});
