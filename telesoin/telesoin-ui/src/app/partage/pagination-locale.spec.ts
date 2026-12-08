import { signal } from '@angular/core';

import { LIGNES_PAR_PAGE, PaginationLocale, rangsAffiches } from './pagination-locale';

const lignes = (nombre: number): number[] => Array.from({ length: nombre }, (_, i) => i + 1);

/** Dix lignes par page; la page demandée tient quand la source change, ramenée dans ses bornes. */
describe('PaginationLocale', () => {
  it('découpe par dix et situe la page montrée', () => {
    const pagination = new PaginationLocale(() => lignes(23));

    expect(LIGNES_PAR_PAGE).toBe(10);
    expect(pagination.total()).toBe(23);
    expect(pagination.nombreDePages()).toBe(3);
    expect(pagination.elements()).toEqual(lignes(10));
    expect([pagination.premiere(), pagination.derniere()]).toEqual([1, 10]);

    pagination.allerA(2);
    expect(pagination.page()).toBe(2);
    expect(pagination.elements()).toEqual([21, 22, 23]);
    expect([pagination.premiere(), pagination.derniere()]).toEqual([21, 23]);
  });

  it('borne la page demandée, dans un sens comme dans l’autre', () => {
    const pagination = new PaginationLocale(() => lignes(23));

    pagination.allerA(-1);
    expect(pagination.page()).toBe(0);
    pagination.allerA(9);
    expect(pagination.page()).toBe(2);
  });

  it('garde la page quand une ligne change, et la ramène si la source a raccourci', () => {
    const source = signal(lignes(30));
    const pagination = new PaginationLocale(source);
    pagination.allerA(2);

    source.set(lignes(29));
    expect(pagination.page()).withContext('une ligne retirée : on reste où l’on travaillait').toBe(2);

    source.set(lignes(12));
    expect(pagination.page()).toBe(1);
    expect(pagination.elements()).toEqual([11, 12]);
  });

  it('une source vide, absente ou nulle tient sur une seule page, sans ligne', () => {
    for (const vide of [[], null, undefined]) {
      const pagination = new PaginationLocale<number>(() => vide);
      expect(pagination.nombreDePages()).toBe(1);
      expect(pagination.elements()).toEqual([]);
      expect([pagination.premiere(), pagination.derniere()]).toEqual([0, 0]);
    }
  });

  it('accepte une autre taille de page', () => {
    const pagination = new PaginationLocale(() => lignes(9), 4);
    expect(pagination.taille).toBe(4);
    expect(pagination.nombreDePages()).toBe(3);
  });
});

describe('rangsAffiches', () => {
  const rangs = (courante: number, nombre: number): (number | null)[] =>
    rangsAffiches(courante, nombre).map((affiche) => affiche.rang);

  it('montre toutes les pages jusqu’à sept', () => {
    expect(rangs(0, 1)).toEqual([0]);
    expect(rangs(3, 7)).toEqual([0, 1, 2, 3, 4, 5, 6]);
  });

  it('au-delà, la première, la dernière, la courante et ses voisines, une ellipse dans chaque trou', () => {
    expect(rangs(0, 12)).toEqual([0, 1, null, 11]);
    expect(rangs(5, 12)).toEqual([0, null, 4, 5, 6, null, 11]);
    expect(rangs(2, 12)).withContext('pas d’ellipse entre deux pages contiguës').toEqual([0, 1, 2, 3, null, 11]);
    expect(rangs(11, 12)).toEqual([0, null, 10, 11]);
  });

  it('chaque bouton et chaque ellipse a sa clé, unique', () => {
    const cles = rangsAffiches(5, 12).map((affiche) => affiche.cle);
    expect(new Set(cles).size).toBe(cles.length);
  });
});
