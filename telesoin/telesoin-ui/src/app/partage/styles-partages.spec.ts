import { STYLES_DES_DEMANDES } from '../fonctionnalites/demandes/styles-demandes';
import { STYLES_DES_HORAIRES } from '../fonctionnalites/horaires/styles-horaires';

/** Feuilles de style partagées : couleurs par jetons seulement (contraste des deux thèmes), cibles de 44 px. */
describe('Styles partagés', () => {
  for (const [nom, styles] of [['demandes', STYLES_DES_DEMANDES], ['horaires', STYLES_DES_HORAIRES]]) {
    it(`${nom} : aucune couleur en dur, cibles d’au moins 44 px, aucune couche posée sur une autre`, () => {
      expect(styles).not.toMatch(/#[0-9a-f]{3,8}\b|\brgba?\(|\bhsla?\(/i);
      expect(styles).toMatch(/min-height:\s*44px/);
      expect(styles).not.toMatch(/position:\s*(absolute|fixed)/);
    });
  }
});
