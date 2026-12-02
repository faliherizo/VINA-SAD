import { interpreterLeTerme } from './terme-de-recherche';

const vides = { nom: '', prenom: '', dateDeNaissance: '', nam: '', numeroDeDossier: '', adresse: '', identifiantSource: '' };

/** US-568 : le terme de la barre, rendu aux critères distincts du registre (critère 3.3), sans deviner. */
describe('Terme de la recherche d’usager', () => {
  it('ne cherche rien en deçà de deux caractères', () => {
    expect(interpreterLeTerme('')).toBeNull();
    expect(interpreterLeTerme('  T ')).toBeNull();
  });

  it('lit une date complète, en AAAA-MM-JJ ou en JJ/MM/AAAA, comme une date de naissance', () => {
    expect(interpreterLeTerme(' 1941-03-02 ')).toEqual({ nature: 'date-de-naissance', criteres: [{ ...vides, dateDeNaissance: '1941-03-02' }] });
    expect(interpreterLeTerme('02/03/1941')?.criteres[0].dateDeNaissance).toBe('1941-03-02');
  });

  it('lit quatre lettres et huit chiffres, espaces compris, comme un NAM', () => {
    expect(interpreterLeTerme('trel 4103 0212')).toEqual({ nature: 'nam', criteres: [{ ...vides, nam: 'TREL41030212' }] });
  });

  it('lit tout autre terme qui porte un chiffre comme un numéro de dossier', () => {
    expect(interpreterLeTerme('D-1952')).toEqual({ nature: 'numero-de-dossier', criteres: [{ ...vides, numeroDeDossier: 'D-1952' }] });
  });

  it('lit un mot comme un nom, deux mots dans les deux ordres', () => {
    expect(interpreterLeTerme('Tremblay')).toEqual({ nature: 'nom', criteres: [{ ...vides, nom: 'Tremblay' }] });
    expect(interpreterLeTerme('Louise   de Tremblay')).toEqual({
      nature: 'nom-et-prenom',
      criteres: [
        { ...vides, prenom: 'Louise', nom: 'de Tremblay' },
        { ...vides, nom: 'Louise', prenom: 'de Tremblay' },
      ],
    });
  });
});
