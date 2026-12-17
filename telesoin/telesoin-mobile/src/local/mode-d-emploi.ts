import { SectionDAide } from '../services/contrats';

/** Métiers que cette application sert : les parcours des autres métiers concernent le web. */
const METIERS_DU_DOMICILE = new Set(['ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE']);

/**
 * Ce qui, du mode d'emploi, concerne l'application mobile : ses onglets, les parcours du domicile
 * et les questions courantes. Les écrans web n'y ont pas leur place — les décrire ici ferait
 * chercher dans le téléphone un écran qui n'y est pas.
 *
 * Un parcours ou une question courante n'a pas d'écran : le serveur omet alors le champ, il n'envoie pas `null`.
 */
export function sectionsDuMobile(sections: readonly SectionDAide[]): SectionDAide[] {
  return sections.filter((section) => {
    if (section.ecran) {
      return section.surface === 'MOBILE';
    }
    return section.roles.length === 0 || section.roles.some((role) => METIERS_DU_DOMICILE.has(role));
  });
}
