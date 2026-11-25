import { PLAN_DE_NAVIGATION, cleDeLEntree, cleDuGroupe } from './plan-de-navigation';

/** Clés de traduction du plan (ADR-0087) : dérivées du groupe et du chemin, uniques pour chaque libellé. */
describe('Clés de traduction du plan de navigation', () => {
  it('se dérivent du groupe et du chemin, les barres devenant des points', () => {
    const groupe = { ...PLAN_DE_NAVIGATION[0], cle: 'essai' };
    expect(cleDuGroupe(groupe)).toBe('navigation.essai.libelle');
    const entree = { ...groupe.entrees[0], chemin: '/exploitation/securite/suivi' };
    expect(cleDeLEntree(groupe, entree, 'precision')).toBe('navigation.essai.exploitation.securite.suivi.precision');
  });

  it('ne se répètent pas : deux écrans ne partagent jamais un libellé', () => {
    const cles = PLAN_DE_NAVIGATION.flatMap((groupe) => [cleDuGroupe(groupe),
      ...groupe.entrees.map((entree) => cleDeLEntree(groupe, entree, 'libelle'))]);
    expect(new Set(cles).size).toBe(cles.length);
  });
});
