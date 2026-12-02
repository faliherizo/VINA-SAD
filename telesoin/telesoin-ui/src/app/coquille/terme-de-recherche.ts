import { CriteresDeRecherche } from '../fonctionnalites/fiche-usager/service-fiche-usager';

/** Ce que la recherche globale a compris du terme saisi; la liste de résultats le dit en toutes lettres. */
export type NatureDuTerme = 'nom' | 'nom-et-prenom' | 'date-de-naissance' | 'nam' | 'numero-de-dossier';

export interface TermeInterprete {
  readonly nature: NatureDuTerme;
  /** Une ou deux recherches distinctes, dont les résultats se réunissent. */
  readonly criteres: readonly CriteresDeRecherche[];
}

/** En deçà, un nom cherché par son début rendrait la moitié du registre. */
export const LONGUEUR_MINIMALE = 2;

const DATE_ISO = /^\d{4}-\d{2}-\d{2}$/;
const DATE_QUEBECOISE = /^(\d{2})\/(\d{2})\/(\d{4})$/;
const NAM = /^[A-Za-z]{4}\d{8}$/;
const CHIFFRE = /\d/;

function criteres(donnes: Partial<CriteresDeRecherche>): CriteresDeRecherche {
  return { nom: '', prenom: '', dateDeNaissance: '', nam: '', numeroDeDossier: '', adresse: '', identifiantSource: '', ...donnes };
}

/**
 * Le terme de la barre, rendu aux critères distincts de la recherche du registre (critère 3.3).
 *
 * <p>Le serveur refuse qu'on devine (`CriteresDeRecherche`) : « 1952 » est une année pour l'un, un numéro
 * civique pour l'autre. La barre ne devine donc que ce qui ne se confond pas — une date complète, un NAM
 * (quatre lettres, huit chiffres), un numéro de dossier (il porte un chiffre), un nom (il n'en porte pas) — et
 * la liste de résultats annonce la lecture retenue : « 3 usagers trouvés, par date de naissance ». Deux mots
 * se lisent dans les deux ordres, « Louise Tremblay » comme « Tremblay Louise ».
 */
export function interpreterLeTerme(saisi: string): TermeInterprete | null {
  const terme = saisi.trim().replace(/\s+/g, ' ');
  if (terme.length < LONGUEUR_MINIMALE) {
    return null;
  }
  if (DATE_ISO.test(terme)) {
    return { nature: 'date-de-naissance', criteres: [criteres({ dateDeNaissance: terme })] };
  }
  const quebecoise = DATE_QUEBECOISE.exec(terme);
  if (quebecoise !== null) {
    const [, jour, mois, annee] = quebecoise;
    return { nature: 'date-de-naissance', criteres: [criteres({ dateDeNaissance: `${annee}-${mois}-${jour}` })] };
  }
  const compact = terme.replace(/[\s-]/g, '');
  if (NAM.test(compact)) {
    return { nature: 'nam', criteres: [criteres({ nam: compact.toUpperCase() })] };
  }
  if (CHIFFRE.test(terme)) {
    return { nature: 'numero-de-dossier', criteres: [criteres({ numeroDeDossier: terme })] };
  }
  const mots = terme.split(' ');
  if (mots.length === 1) {
    return { nature: 'nom', criteres: [criteres({ nom: terme })] };
  }
  const [premier, ...reste] = mots;
  return {
    nature: 'nom-et-prenom',
    criteres: [criteres({ prenom: premier, nom: reste.join(' ') }), criteres({ nom: premier, prenom: reste.join(' ') })],
  };
}
