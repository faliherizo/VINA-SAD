import { accumuler, aUnePageSuivante, pageVide, TAILLE_PAGE_PAR_DEFAUT } from './modeles-pagination';

/**
 * Le contrat de pagination, en miroir de celui du domaine.
 *
 * Deux erreurs y seraient invisibles à l'écran et graves à l'usage : une page suivante annoncée à
 * tort fait tourner un chargement qui ne rend rien, et une accumulation qui empile au lieu de
 * remplacer laisse les résultats du filtre précédent sous les nouveaux — l'intervenante croit
 * alors voir le résultat de son filtre.
 */
describe('Modèles de pagination', () => {
  it('part sur une page vide, à la taille par défaut', () => {
    expect(pageVide()).toEqual({
      elements: [],
      numeroPage: 0,
      taillePage: TAILLE_PAGE_PAR_DEFAUT,
      total: 0,
    });
  });

  it("n'annonce une page suivante que si le total dépasse ce qui a été servi", () => {
    expect(aUnePageSuivante({ elements: [], numeroPage: 0, taillePage: 25, total: 25 })).toBeFalse();
    expect(aUnePageSuivante({ elements: [], numeroPage: 0, taillePage: 25, total: 26 })).toBeTrue();
    expect(aUnePageSuivante({ elements: [], numeroPage: 1, taillePage: 25, total: 50 })).toBeFalse();
    expect(aUnePageSuivante({ elements: [], numeroPage: 1, taillePage: 25, total: 51 })).toBeTrue();
    expect(aUnePageSuivante(pageVide())).toBeFalse();
  });

  it('la page zéro remplace ce qui est chargé, les suivantes s’y ajoutent', () => {
    // C'est ce qui se produit quand on change un filtre : les résultats précédents ne doivent pas
    // subsister sous les nouveaux.
    const dejaCharges = ['a', 'b'];

    expect(
      accumuler(dejaCharges, { elements: ['x'], numeroPage: 0, taillePage: 25, total: 1 }),
    ).toEqual(['x']);
    expect(
      accumuler(dejaCharges, { elements: ['c'], numeroPage: 1, taillePage: 25, total: 3 }),
    ).toEqual(['a', 'b', 'c']);
  });
});
