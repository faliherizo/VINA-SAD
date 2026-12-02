import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { CarteDeLAccueil } from './carte-de-l-accueil';
import { Lecture, remplir, Carte } from './lecture-d-une-carte';
import { HttpErrorResponse } from '@angular/common/http';

@Component({
  imports: [CarteDeLAccueil],
  template: `
    <ts-carte-de-l-accueil cle="essai" titre="Mes tâches" [etat]="etat()" illisible="Vos tâches ne peuvent pas être lues."
                           [lien]="lien()" libelleDuLien="Toutes mes tâches" (reessayer)="relances = relances + 1">
      <p class="contenu">Contenu lu</p>
    </ts-carte-de-l-accueil>
  `,
})
class Hote {
  readonly etat = signal<Lecture<unknown>>({ etat: 'chargement' });
  readonly lien = signal<string | null>('/taches');
  relances = 0;
}

/** US-573 (maquette E01, « États ») : chargement, contenu, échec seul avec son motif et « Réessayer ». */
describe('Carte de l’accueil', () => {
  let fixture: ComponentFixture<Hote>;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
  });

  function page(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  it('pendant la lecture : titre rendu, squelette et aria-busy', () => {
    expect(page().querySelector('h2')?.textContent).toContain('Mes tâches');
    expect(page().querySelector('[aria-busy="true"] .ts-squelette')).not.toBeNull();
    expect(page().querySelector('section')?.getAttribute('aria-labelledby')).toBe('essai');
    expect(page().querySelector('section')?.id).toBe('essai-carte');
  });

  it('lue : le contenu projeté et le lien vers le détail', () => {
    fixture.componentInstance.etat.set({ etat: 'lue', valeur: [] });
    fixture.detectChanges();
    expect(page().querySelector('.contenu')?.textContent).toBe('Contenu lu');
    expect(page().querySelector('a')?.getAttribute('href')).toBe('/taches');
    expect(page().querySelector('[aria-busy="true"]')).toBeNull();
  });

  it('en échec : la phrase de la carte, le motif du serveur et « Réessayer »', () => {
    fixture.componentInstance.etat.set({ etat: 'illisible', motif: 'Permission requise absente.' });
    fixture.componentInstance.lien.set(null);
    fixture.detectChanges();
    expect(page().querySelector('[role="status"]')?.textContent).toContain('Vos tâches ne peuvent pas être lues.');
    expect(page().querySelector('.motif')?.textContent).toContain('Permission requise absente.');
    expect(page().querySelector('a')).toBeNull();
    page().querySelector<HTMLButtonElement>('button')!.click();
    expect(fixture.componentInstance.relances).toBe(1);
  });
});

describe('Remplir une carte', () => {
  it('une lecture non permise ne part pas : la carte n’est pas rendue', async () => {
    const carte = signal<Carte<number>>({ etat: 'chargement' });
    const lire = jasmine.createSpy('lire').and.resolveTo(1);
    await remplir(carte, false, lire);
    expect(carte()).toBeNull();
    expect(lire).not.toHaveBeenCalled();
  });

  it('une lecture refusée garde le motif du serveur', async () => {
    const carte = signal<Carte<number>>(null);
    await remplir(carte, true, () => Promise.reject(new HttpErrorResponse({ status: 403, error: { detail: 'Refusé.' } })));
    expect(carte()).toEqual({ etat: 'illisible', motif: 'Refusé.' });
  });
});
