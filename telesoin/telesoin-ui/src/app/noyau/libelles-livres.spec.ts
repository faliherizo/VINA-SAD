import { LIBELLES_DES_DEMANDES } from '../fonctionnalites/demandes/libelles-des-demandes';
import { LIBELLES_DU_PORTAIL_PARTENAIRE } from '../fonctionnalites/partenaires/libelles-du-portail-partenaire';
import { LIBELLES_DES_SERVICES_RENDUS } from '../fonctionnalites/services-rendus/libelles-des-services-rendus';
import { interpoler } from './libelles';
import { LIBELLES_DE_LA_COQUILLE } from './libelles-de-la-coquille';

/**
 * Libellés livrés (ADR-0108), montrés tant que le serveur n'a rien rendu. Leur texte est comparé au fichier de
 * référence par un essai du serveur; ici, leur forme : un paramètre mal écrit s'afficherait tel quel à l'écran.
 */
describe('Libellés livrés', () => {
  const FAMILLES: readonly [string, string, Readonly<Record<string, string>>][] = [
    ['coquille', 'coquille.', LIBELLES_DE_LA_COQUILLE],
    ['demandes', 'ecran.demandes.', LIBELLES_DES_DEMANDES],
    ['portail partenaire', 'ecran.portail-partenaire.', LIBELLES_DU_PORTAIL_PARTENAIRE],
    ['services rendus', 'ecran.services-rendus.', LIBELLES_DES_SERVICES_RENDUS],
  ];

  for (const [nom, prefixe, libelles] of FAMILLES) {
    it(`${nom} : clés sous « ${prefixe} », textes non vides, paramètres que l'interpolation reconnaît`, () => {
      for (const [cle, texte] of Object.entries(libelles)) {
        expect(cle.startsWith(prefixe) && /^[a-z0-9.-]+$/.test(cle)).withContext(cle).toBeTrue();
        expect(texte.trim()).withContext(cle).not.toBe('');
        const valeurs = Object.fromEntries([...texte.matchAll(/\{\{\s*(\w+)/g)].map(([, parametre]) => [parametre, 'v']));
        expect(interpoler(texte, valeurs)).withContext(cle).not.toMatch(/[{}]/);
      }
    });
  }
});
