import { erreurDeSaisie, momentLocal } from './saisie-de-realisation';

/**
 * Ce que l'écran dit de la note de réalisation avant l'envoi (Devis 5.7) : chaque refus nomme ce qu'il
 * faut corriger. Le serveur refait tout ; ces règles évitent seulement un aller-retour inutile.
 */
describe('Saisie de la note de réalisation', () => {
  const MAINTENANT = '2027-11-15T07:00';

  it('écrit un instant local au format du champ « date et heure », zéros compris', () => {
    expect(momentLocal(new Date(2027, 0, 5, 7, 3))).toBe('2027-01-05T07:03');
    expect(momentLocal(new Date(2027, 10, 15, 23, 59))).toBe('2027-11-15T23:59');
  });

  it('accepte un constat, avec ou sans durée, jusqu’à l’instant même', () => {
    expect(erreurDeSaisie('Usager joint', '', '2027-11-15T06:30', MAINTENANT)).toBeNull();
    expect(erreurDeSaisie('Usager joint', '1', MAINTENANT, MAINTENANT)).toBeNull();
    expect(erreurDeSaisie('Usager joint', '1440', MAINTENANT, MAINTENANT)).toBeNull();
    expect(erreurDeSaisie('Usager joint', '  ', MAINTENANT, MAINTENANT)).toBeNull();
  });

  it('exige le constat', () => {
    expect(erreurDeSaisie('   ', '20', MAINTENANT, MAINTENANT)).toContain('constat est obligatoire');
  });

  it('borne la durée à des minutes entières, de 1 à 1440', () => {
    for (const duree of ['0', '1441', '12.5', '-3', 'douze']) {
      expect(erreurDeSaisie('Fait', duree, MAINTENANT, MAINTENANT))
        .withContext(duree)
        .toContain('de 1 à 1440');
    }
  });

  it('exige la date et l’heure, et refuse le futur', () => {
    expect(erreurDeSaisie('Fait', '', '', MAINTENANT)).toContain('date et l’heure');
    expect(erreurDeSaisie('Fait', '', '2027-11-15T07:01', MAINTENANT)).toContain('futur');
  });
});
