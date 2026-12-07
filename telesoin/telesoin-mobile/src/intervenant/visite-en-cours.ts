import { DossierDeTournee } from './contrats';
import { momentDeLEtablissement } from './journee';

/**
 * La visite en cours sur le téléphone (US-593, M04, ADR-0193; Devis 7.1, 4.2, 6.8).
 *
 * <p>Deux gestes se gardent au fil de la visite, chiffrés au coffre et effacés avec le paquet : l'heure à laquelle
 * l'intervenante est sur place, qui devient le début du service confirmé (7.1); et les interventions du plan qu'elle a
 * faites, cochées une à une, qu'elle peut reprendre dans sa note. Rien de cela ne part au serveur tant qu'il n'est pas
 * dans une saisie : c'est un aide-mémoire, pas un dossier.
 */

export interface EtatDeLaVisite {
  /** Instant ISO-8601 du geste « Je suis sur place »; absent avant. */
  readonly surPlaceA: string | null;
  /** Clés des interventions cochées. */
  readonly faites: readonly string[];
}

const VIERGE: EtatDeLaVisite = { surPlaceA: null, faites: [] };

type VisitesEnCours = Readonly<Record<string, EtatDeLaVisite>>;

/** Ce que la visite en cours demande au coffre de la tournée. */
export interface RangementDesVisites {
  lire<T>(entree: 'visitesEnCours'): Promise<T | null>;
  ecrire(entree: 'visitesEnCours', donnees: unknown, expireA: string | null): Promise<void>;
}

export interface Intervention {
  readonly cle: string;
  readonly libelle: string;
}

/**
 * Les interventions prévues aux plans en vigueur de la personne : les moyens de chaque élément, à défaut son objectif.
 * Un élément sans l'un ni l'autre n'est pas une intervention à cocher.
 */
export function interventionsDe(dossier: DossierDeTournee | null): readonly Intervention[] {
  return (dossier?.plansALire ?? []).flatMap((plan) => plan.elements
    .map((element, rang) => ({ cle: `${plan.type}:${plan.version}:${rang}`, libelle: (element.moyens || element.objectif).trim() }))
    .filter((intervention) => intervention.libelle.length > 0));
}

async function toutes(coffre: RangementDesVisites): Promise<VisitesEnCours> {
  return (await coffre.lire<VisitesEnCours>('visitesEnCours')) ?? {};
}

export async function lireLaVisite(coffre: RangementDesVisites, occurrence: string): Promise<EtatDeLaVisite> {
  return (await toutes(coffre))[occurrence] ?? VIERGE;
}

async function changer(
  coffre: RangementDesVisites,
  occurrence: string,
  expireA: string,
  modifier: (etat: EtatDeLaVisite) => EtatDeLaVisite,
): Promise<EtatDeLaVisite> {
  const visites = await toutes(coffre);
  const nouvel = modifier(visites[occurrence] ?? VIERGE);
  await coffre.ecrire('visitesEnCours', { ...visites, [occurrence]: nouvel }, expireA);
  return nouvel;
}

/** Note l'heure d'arrivée; une seconde pression ne la déplace pas — elle se corrige à la confirmation. */
export function noterSurPlace(
  coffre: RangementDesVisites,
  occurrence: string,
  maintenant: Date,
  expireA: string,
): Promise<EtatDeLaVisite> {
  return changer(coffre, occurrence, expireA, (etat) =>
    (etat.surPlaceA ? etat : { ...etat, surPlaceA: maintenant.toISOString() }));
}

export function cocher(
  coffre: RangementDesVisites,
  occurrence: string,
  cle: string,
  faite: boolean,
  expireA: string,
): Promise<EtatDeLaVisite> {
  return changer(coffre, occurrence, expireA, (etat) => ({
    ...etat,
    faites: faite ? [...new Set([...etat.faites, cle])] : etat.faites.filter((existante) => existante !== cle),
  }));
}

/** « 2026-11-20T08:58 » : l'arrivée à l'heure de l'établissement, telle que la confirmation l'attend. */
export function debutDeLaConfirmation(surPlaceA: string, fuseau: string | undefined): string {
  const { jour, heure } = momentDeLEtablissement(new Date(surPlaceA), fuseau);
  return `${jour}T${heure}`;
}

/** Les interventions cochées, dans l'ordre du plan, en une phrase à reprendre dans la note; rien si aucune. */
export function phraseDesInterventions(interventions: readonly Intervention[], faites: readonly string[]): string | null {
  const libelles = interventions.filter((intervention) => faites.includes(intervention.cle)).map((i) => i.libelle);
  return libelles.length > 0 ? `Interventions faites : ${libelles.join('; ')}.` : null;
}
