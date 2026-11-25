import { attributVrai, delaiLisible, tonDeGravite, tonDePreoccupation } from './modeles-sante';

describe('Modèles du dossier de santé', () => {
  it('donne à chaque degré de préoccupation son ton', () => {
    expect(['A_EVALUER_SANS_DELAI', 'A_EVALUER', 'A_SURVEILLER', 'AUTRE'].map(tonDePreoccupation))
      .toEqual(['critique', 'grave', 'attention', 'neutre']);
  });

  it('donne à chaque rang de gravité son ton', () => {
    expect([0, 1, 2, 3, 4, 5].map(tonDeGravite))
      .toEqual(['neutre', 'neutre', 'attention', 'grave', 'critique', 'critique']);
  });

  it('dit un délai en langage courant', () => {
    expect([6, 24, 72].map((heures) => delaiLisible(heures))).toEqual(['dans les 6 heures', 'dans la journée', 'dans les 3 jours']);
  });

  it('ne tient pour vrai que « true »', () => {
    const avec = (exige: string) => ({ id: 'a', code: 'a', libelle: 'a', attributs: { exige } });
    expect([avec('true'), avec('TRUE'), avec('1'), undefined].map((v) => attributVrai(v, 'exige')))
      .toEqual([true, false, false, false]);
  });
});
