import { DestinationOfferte, RUBRIQUES } from '../../noyau/rubriques';
import {
  CHEMIN_DES_TYPES_DE_PLAN,
  FAMILLES_DE_L_ADMINISTRATION,
  famillesOffertes,
  sansAccents,
} from './familles-de-l-administration';

function reglage(chemin: string, libelle = `Écran ${chemin}`, precision = `À quoi sert ${chemin}`): DestinationOfferte {
  return { chemin, libelle, precision, groupe: 'Administration' };
}

/** US-579 (maquette E15) : le rangement de l'administration par familles, et la recherche d'un réglage. */
describe('Familles de l’administration', () => {
  it('range chaque écran de la rubrique Administration dans une famille, une fois, plus les types de plan', () => {
    const ranges = FAMILLES_DE_L_ADMINISTRATION.flatMap((famille) => famille.chemins);
    const rubrique = RUBRIQUES.find((candidate) => candidate.cle === 'administration')!.chemins;
    expect(ranges.filter((chemin, rang) => ranges.indexOf(chemin) !== rang)).toEqual([]);
    expect([...ranges].sort()).toEqual([...rubrique, CHEMIN_DES_TYPES_DE_PLAN].sort());
  });

  it('garde les familles qui ont un réglage offert, dans l’ordre du rangement', () => {
    const familles = famillesOffertes([reglage('/roles'), reglage('/organisation'), reglage('/referentiels')], '');
    expect(familles.map((famille) => famille.famille)).toEqual(['etablissement', 'listes-et-libelles', 'acces-et-partenaires']);
    expect(familles[2].reglages.map((offert) => offert.chemin)).toEqual(['/roles']);
  });

  it('cherche dans le nom et la phrase, sans casse ni accents', () => {
    const offerts = [reglage('/roles', 'Rôles et permissions'), reglage('/conservation', 'Conservation', 'Durées de rétention')];
    expect(famillesOffertes(offerts, 'ROLE').flatMap((famille) => famille.reglages.map((offert) => offert.chemin))).toEqual(['/roles']);
    expect(famillesOffertes(offerts, ' retention ').map((famille) => famille.famille)).toEqual(['donnees-et-conformite']);
    expect(famillesOffertes(offerts, 'introuvable')).toEqual([]);
    expect(sansAccents(' Évènement ')).toBe('evenement');
  });
});
