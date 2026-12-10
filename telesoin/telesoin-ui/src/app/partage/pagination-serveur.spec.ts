import { signal } from '@angular/core';

import { Page } from './modeles-pagination';
import { PaginationServeur } from './pagination-serveur';

const page = (numeroPage: number, total: number, nombre = 10): Page<number> => ({
  elements: Array.from({ length: nombre }, (_, i) => numeroPage * 10 + i + 1),
  numeroPage,
  taillePage: 10,
  total,
});

/** Chaque page est demandée au serveur; le pied ne montre que la page qu'il a rendue (ADR-0205). */
describe('PaginationServeur', () => {
  let derniere: ReturnType<typeof signal<Page<number>>>;
  let demandes: number[];
  let reponses: Map<number, Page<number>>;
  let pagination: PaginationServeur<number>;

  beforeEach(() => {
    derniere = signal(page(0, 23));
    demandes = [];
    reponses = new Map();
    pagination = new PaginationServeur(derniere.asReadonly(), (rang) => {
      demandes.push(rang);
      const reponse = reponses.get(rang);
      if (reponse) {
        derniere.set(reponse);
      }
      return Promise.resolve();
    });
  });

  it('situe la page rendue par le serveur', () => {
    expect(pagination.taille).toBe(10);
    expect(pagination.total()).toBe(23);
    expect(pagination.nombreDePages()).toBe(3);
    expect(pagination.page()).toBe(0);
    expect([pagination.premiere(), pagination.derniere()]).toEqual([1, 10]);
    expect(pagination.rangs().map((affiche) => affiche.rang)).toEqual([0, 1, 2]);

    derniere.set(page(2, 23, 3));
    expect(pagination.elements()).toEqual([21, 22, 23]);
    expect([pagination.premiere(), pagination.derniere()]).toEqual([21, 23]);
  });

  it('une liste vide compte une page et ne situe aucune ligne', () => {
    derniere.set({ elements: [], numeroPage: 0, taillePage: 10, total: 0 });
    expect(pagination.nombreDePages()).toBe(1);
    expect([pagination.premiere(), pagination.derniere()]).toEqual([0, 0]);
  });

  it('demande la page voulue, bornée, et ne redemande pas la page montrée', () => {
    pagination.allerA(1);
    pagination.allerA(9);
    pagination.allerA(-3);
    expect(demandes).toEqual([1, 2]);
  });

  it('relit la page montrée après un geste, sans revenir à la première', async () => {
    derniere.set(page(1, 23));
    reponses.set(1, page(1, 22));
    await pagination.relire();
    expect(demandes).toEqual([1]);
    expect(pagination.page()).toBe(1);
  });

  it('montre la dernière page qui reste quand le geste a vidé celle qu’on regardait', async () => {
    derniere.set(page(2, 21, 1));
    reponses.set(2, { elements: [], numeroPage: 2, taillePage: 10, total: 20 });
    reponses.set(1, page(1, 20));
    await pagination.relire();
    expect(demandes).toEqual([2, 1]);
    expect(pagination.page()).toBe(1);
  });

  it('une première page vidée reste la première', async () => {
    reponses.set(0, { elements: [], numeroPage: 0, taillePage: 10, total: 0 });
    await pagination.relire();
    expect(demandes).toEqual([0]);
  });
});
