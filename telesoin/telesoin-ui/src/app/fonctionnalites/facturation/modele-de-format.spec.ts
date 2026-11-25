import { ecrireLaColonne, ecrireLaCorrespondance, fichierEnBase64, lireLaColonne, lireLaCorrespondance } from './modele-de-format';

/** Conversions de la saisie d'un format d'import (critère 9.1, ADR-0110). */
describe('Saisie d’un format de facture', () => {
  it('lit une colonne par son nom ou sa position, et rien si le champ est vide', () => {
    expect(lireLaColonne('NAM', ' NAM usager ')).toEqual({ champ: 'NAM', nom: 'NAM usager', position: null });
    expect(lireLaColonne('NAM', ' 12 ')).toEqual({ champ: 'NAM', nom: null, position: 12 });
    expect(lireLaColonne('NAM', '  ')).toBeNull();
    const colonnes = [{ champ: 'NAM' as const, nom: 'nam', position: null }, { champ: 'DATE' as const, nom: null, position: 3 }];
    expect(ecrireLaColonne(colonnes, 'NAM')).toBe('nam');
    expect(ecrireLaColonne(colonnes, 'DATE')).toBe('3');
    expect(ecrireLaColonne(colonnes, 'UNITE')).toBe('');
  });

  it('lit les correspondances et rend les lignes fautives plutôt que de les deviner', () => {
    const lue = lireLaCorrespondance('A1 = AIDE\n\nA2=REPAS\nsans egal\n=X\nA1 = AUTRE\nA3 = ?', (valeur) => valeur === '?' ? null : valeur);
    expect(lue.codes).toEqual({ A1: 'AIDE', A2: 'REPAS' });
    expect(lue.fautives).toEqual(['sans egal', '=X', 'A1 = AUTRE', 'A3 = ?']);
    expect(ecrireLaCorrespondance({ A1: 'AIDE' }, (code) => code.toLowerCase())).toBe('A1 = aide');
  });

  it('transmet les octets du fichier tels quels, sans les décoder', async () => {
    const octets = new Uint8Array(0x8000 + 2).fill(0xe9);
    const recu = atob(await fichierEnBase64(new File([octets], 'f.csv')));
    expect(recu.length).toBe(octets.length);
    expect(recu.charCodeAt(0x8001)).toBe(0xe9);
  });
});
