import { aUnePageSuivante, pageVide, TAILLE_PAGE_PAR_DEFAUT } from './modeles-pagination';

/**
 * Le contrat de pagination, en miroir de celui du domaine.
 *
 * Une erreur y serait invisible à l'écran et grave à l'usage : une page suivante annoncée à
 * tort fait tourner un chargement qui ne rend rien.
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
});
