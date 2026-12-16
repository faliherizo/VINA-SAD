import OVH from '../../../ovh/donnees/comptes-ovh.json' with { type: 'json' };
import TOURNAGE from '../../donnees/comptes-du-tournage.json' with { type: 'json' };

/** Les comptes que le film emploie : ceux de la démonstration, et ceux que le tournage ouvre lui-même. */
const COMPTES = { ...OVH.comptes, ...TOURNAGE.comptes };

export type RoleDuFilm = keyof typeof COMPTES;

export const MOT_DE_PASSE = OVH.motDePasse;

export const identifiantDe = (role: RoleDuFilm): string => COMPTES[role].identifiant;
export const nomDe = (role: RoleDuFilm): string => COMPTES[role].nom;
