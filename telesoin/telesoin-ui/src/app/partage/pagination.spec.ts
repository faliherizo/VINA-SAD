import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';

import { Pagination } from './pagination';
import { PaginationLocale } from './pagination-locale';

/** Le pied de tableau : absent sur une page; sinon l'état annoncé, la page courante dite, le focus gardé. */
describe('Pagination', () => {
  let fixture: ComponentFixture<Pagination>;
  const source = signal<number[]>([]);
  let pagination: PaginationLocale<number>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const bouton = (selecteur: string): HTMLButtonElement => racine().querySelector<HTMLButtonElement>(selecteur)!;
  const texte = (element: Element | null): string => element!.textContent!.replace(/\s+/g, ' ').trim();

  beforeEach(() => {
    source.set(Array.from({ length: 47 }, (_, i) => i));
    pagination = new PaginationLocale(source);
    fixture = TestBed.createComponent(Pagination);
    fixture.componentRef.setInput('pagination', pagination);
    fixture.componentRef.setInput('objet', 'Factures');
    fixture.detectChanges();
  });

  it('ne montre rien quand le tableau tient sur une page', () => {
    source.set(Array.from({ length: 10 }, (_, i) => i));
    fixture.detectChanges();
    expect(racine().querySelector('nav')).toBeNull();
  });

  it('nomme sa navigation d’après le tableau, et annonce les lignes montrées', () => {
    expect(racine().querySelector('nav')!.getAttribute('aria-label')).toBe('Pages : Factures');
    expect(texte(racine().querySelector('[role="status"]'))).toBe('Lignes 1 à 10 sur 47');
  });

  it('dit la page courante autrement que par la couleur', () => {
    const courante = bouton('[aria-current="page"]');
    expect(courante.getAttribute('aria-label')).toBe('Page 1');
    expect(courante.classList).toContain('courante');
    expect(racine().querySelectorAll('[aria-current]').length).toBe(1);
  });

  it('va à la page choisie, puis à la suivante et à la précédente', () => {
    bouton('[aria-label="Page 3"]').click();
    fixture.detectChanges();
    expect(pagination.page()).toBe(2);
    expect(texte(racine().querySelector('[role="status"]'))).toBe('Lignes 21 à 30 sur 47');

    bouton('[data-cible="suivante"]').click();
    fixture.detectChanges();
    expect(pagination.page()).toBe(3);

    bouton('[data-cible="precedente"]').click();
    fixture.detectChanges();
    expect(pagination.page()).toBe(2);
  });

  it('en bout de course, la commande se dit inactive sans perdre le focus, et ne fait rien', () => {
    const precedente = bouton('[data-cible="precedente"]');
    expect(precedente.getAttribute('aria-disabled')).toBe('true');
    expect(precedente.disabled).toBeFalse();
    precedente.click();
    fixture.detectChanges();
    expect(pagination.page()).toBe(0);

    pagination.allerA(4);
    fixture.detectChanges();
    const suivante = bouton('[data-cible="suivante"]');
    suivante.focus();
    suivante.click();
    fixture.detectChanges();
    expect(suivante.getAttribute('aria-disabled')).toBe('true');
    expect(pagination.page()).toBe(4);
    expect(document.activeElement).toBe(suivante);
  });

  it('remplace les pages lointaines par une ellipse que les lecteurs d’écran taisent', () => {
    source.set(Array.from({ length: 120 }, (_, i) => i));
    pagination.allerA(5);
    fixture.detectChanges();
    const ellipses = racine().querySelectorAll('.ellipse');
    expect(ellipses.length).toBe(2);
    expect(ellipses[0].getAttribute('aria-hidden')).toBe('true');
  });
});
