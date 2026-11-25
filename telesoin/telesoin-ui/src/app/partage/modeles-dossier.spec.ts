import { bornesDe } from './modeles-dossier';

/** Bornes lues d'un seuil décrit en clair : une description illisible ne trace aucune borne. */
describe('Bornes d’un seuil', () => {
  const CAS: readonly [string | null, number | null, number | null][] = [
    [null, null, null],
    ['aucun seuil', null, null],
    ['≥ 92', 92, null],
    ['≤ 37,8', null, 37.8],
    ['60 – 82', 60, 82],
    ['-1.5 – 2', -1.5, 2],
    ['92', 92, null],
  ];
  for (const [description, inferieure, superieure] of CAS) {
    it(`« ${description} » donne ${inferieure} et ${superieure}`, () => {
      expect(bornesDe(description)).toEqual({ inferieure, superieure });
    });
  }
});
