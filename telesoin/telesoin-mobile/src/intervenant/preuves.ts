import { Choix, ContenuDeConfirmation, ListesDeSaisie } from './contrats';
import { statutDe } from './synchroniseur';
import type { OffreDeSignatureSurPlace } from './signature-sur-place';

/**
 * Confirmation en ligne avec preuve (critère 7.6 du Devis, ADR-0103) : l'usager signe sur l'appareil de
 * l'intervenant — tracé, ou nom tapé pour qui ne peut tracer —, ou l'intervenant confirme sur place, sa position
 * relevée une seule fois. Sans React Native ni Expo : la position et le serveur sont des ports, ce qui rend ces
 * règles vérifiables par les essais Node.
 *
 * <p>Sans réseau, la confirmation entre avec sa preuve dans la file chiffrée (ADR-0118), sur le geste explicite de la
 * personne : le serveur scelle la signature et compare la position au lieu au retour du réseau. Un refus du serveur,
 * lui, ne se met jamais en file.
 */

/** Les mécanismes offerts sur l'appareil de l'intervenant; l'appel de confirmation relève de l'équipe (web). */
export type MecanismeMobile = 'PAR_L_INTERVENANT' | 'SIGNATURE_DE_L_USAGER' | 'GEOLOCALISATION';

const MECANISMES_MOBILES: readonly MecanismeMobile[] = ['PAR_L_INTERVENANT', 'SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION'];

export type QualiteDuSignataire = 'USAGER' | 'REPRESENTANT';
export type RaisonSansPosition = 'PERMISSION_REFUSEE' | 'POSITION_INDISPONIBLE';

/** Le cadre du tracé conservé, le même que l'écran web et le serveur. */
export const LARGEUR_DU_TRACE = 300;
export const HAUTEUR_DU_TRACE = 150;
/** En deçà, le serveur refuse le tracé. */
export const SEGMENTS_MINIMAUX = 5;
const ERREUR_DU_SERVEUR = 500;
const LONGUEUR_MAXIMALE_DU_TRACE = 20_000;

export interface Point {
  readonly x: number;
  readonly y: number;
}

/** Une position relevée, ou pourquoi il n'y en a pas. */
export type Releve =
  | { readonly latitude: number; readonly longitude: number; readonly precisionMetres: number }
  | { readonly indisponible: RaisonSansPosition };

/** Port de la position de l'appareil : relevée une fois, à la demande. */
export interface Localisateur {
  relever(): Promise<Releve>;
}

/** Ce que l'adaptateur de l'appareil (expo-location) sait faire, réduit au nécessaire. */
export interface ServiceDeLocalisation {
  /** Vrai si la personne accorde la permission de position « pendant l'utilisation ». */
  demanderLaPermission(): Promise<boolean>;
  position(): Promise<{ readonly latitude: number; readonly longitude: number; readonly precision: number | null }>;
}

/** L'occurrence telle que le serveur la décrit, réduite à ce que l'écran mobile lit. */
export interface OccurrenceEnLigne {
  readonly occurrence: string;
  readonly usager: string | null;
  readonly lieu: string;
  readonly mecanismes: readonly string[];
  /** Absent tant que rien n'est confirmé : le serveur omet les champs vides. */
  readonly serviceRendu?: object | null;
  /** La signature sur place qu'offre l'établissement (ADR-0209), si la personne peut faire signer l'usager. */
  readonly signatureSurPlace?: OffreDeSignatureSurPlace | null;
}

export interface PreuveEnvoyee {
  readonly signature?: { readonly signataire: string; readonly qualite: QualiteDuSignataire; readonly trace: string | null;
    /** L'enveloppe du fournisseur, signée sur place dans sa session (ADR-0209); absente pour le tracé ou le nom. */
    readonly enveloppe?: string | null };
  readonly position?: {
    readonly latitude: number | null;
    readonly longitude: number | null;
    readonly precisionMetres: number | null;
    readonly indisponible: RaisonSansPosition | null;
  };
}

/** La commande du serveur (`POST /api/services-rendus/occurrences/{occurrence}`). */
export interface CommandeConstatEnLigne {
  readonly mode: MecanismeMobile;
  readonly provenance: null;
  readonly statut: string;
  readonly service: string | null;
  readonly debut: string | null;
  readonly fin: string | null;
  readonly dureeMinutes: number | null;
  readonly lieu: string | null;
  readonly taches: readonly string[];
  readonly motif: string | null;
  readonly precision: string | null;
  /** Addenda 3, Q19 (US-623) : le mode de réalisation; `null`, non précisé. */
  readonly modeDeRealisation: string | null;
  readonly preuve: PreuveEnvoyee | null;
}

/** Port du serveur pour la confirmation en ligne. */
export interface ConfirmationsEnLigne {
  occurrence(occurrence: string): Promise<OccurrenceEnLigne>;
  confirmer(occurrence: string, commande: CommandeConstatEnLigne): Promise<OccurrenceEnLigne>;
}

/** Ce que la personne a saisi de la preuve. */
export interface SaisieDeLaPreuve {
  readonly signataire: string;
  readonly qualite: QualiteDuSignataire;
  /** `SUR_PLACE` : dans une session intégrée de VinaSign (ADR-0209, ADR-0262), en ligne seulement. */
  readonly moyen: 'TRACE' | 'NOM_TAPE' | 'SUR_PLACE';
  readonly trace: string;
  readonly releve: Releve | null;
}

export const SAISIE_VIDE: SaisieDeLaPreuve = { signataire: '', qualite: 'USAGER', moyen: 'TRACE', trace: '', releve: null };

export const libellesDesPreuves = {
  titre: 'Confirmer en ligne, avec preuve',
  ouvrir: 'Confirmer en ligne avec une preuve',
  reseauExige:
    'La signature est scellée et la position comparée au lieu par le serveur. Sans réseau, la confirmation et sa '
    + 'preuve se gardent en file et partent à son retour.',
  chargement: 'Lecture des mécanismes offerts…',
  indisponible: 'Le serveur ne répond pas : confirmez hors ligne, la confirmation partira avec la file.',
  reessayer: 'Réessayer',
  mettreEnFile: 'Mettre en file avec sa preuve',
  enFile: 'Confirmation gardée avec sa preuve; elle partira au retour du réseau.',
  dejaConfirme: 'Ce service est déjà confirmé.',
  aucunMecanisme: 'Aucun mécanisme de confirmation en ligne ne vous est offert pour cette visite.',
  mecanisme: 'Mécanisme de confirmation',
  recapitulatif: "Récapitulatif que l'usager confirme",
  qualite: 'Qui signe',
  signataire: 'Nom de qui signe',
  moyen: 'Façon de signer',
  zone: "Zone de signature : tracez avec le doigt. Sans pouvoir tracer, choisissez « Taper son nom ».",
  effacer: 'Effacer le tracé',
  traceFait: 'Signature tracée.',
  traceVide: 'Zone de signature vide ou tracé trop court.',
  nomTape: 'En confirmant, la personne atteste par son nom tapé, faute de pouvoir tracer.',
  avisPosition:
    "Avis : votre position sera relevée une seule fois, maintenant, et comparée au lieu de la prestation. Seuls le "
    + 'constat (dans la zone, hors zone ou indisponible) et la distance arrondie à 50 m ou plus sont conservés; vos '
    + 'coordonnées ne le sont jamais. Vous pouvez refuser : le refus est consigné tel quel.',
  relever: 'Relever ma position',
  refuser: 'Confirmer sans partager ma position',
  positionNonRelevee: 'Position non relevée.',
  surPlaceHorsLigne: 'La signature sur place exige le réseau : faites tracer la signature, ou taper le nom.',
  paysage: 'Pour signer plus à l’aise, tournez l’appareil à l’horizontale : la zone s’élargit.',
  confirmer: 'Confirmer maintenant',
  confirme: 'Service confirmé, avec sa preuve.',
  refuse: 'Le serveur a refusé la confirmation.',
} as const;

export const LIBELLES_DES_MECANISMES: Readonly<Record<MecanismeMobile, string>> = {
  PAR_L_INTERVENANT: 'Confirmation par l’intervenant',
  SIGNATURE_DE_L_USAGER: 'Signature de l’usager',
  GEOLOCALISATION: 'Confirmation géolocalisée sur place',
};

export const LIBELLES_DES_QUALITES: Readonly<Record<QualiteDuSignataire, string>> = {
  USAGER: 'L’usager',
  REPRESENTANT: 'Son représentant',
};

export const LIBELLES_DES_RAISONS: Readonly<Record<RaisonSansPosition, string>> = {
  PERMISSION_REFUSEE: 'Position non partagée : permission refusée.',
  POSITION_INDISPONIBLE: "Position indisponible : l'appareil n'a pas pu la relever.",
};

/** Vrai dès que le serveur rend un constat; un champ absent ou vide dit que le service reste à confirmer. */
export function estDejaConfirme({ serviceRendu }: OccurrenceEnLigne): boolean {
  return Boolean(serviceRendu);
}

/** Les mécanismes que le serveur offre et que l'appareil sait employer, dans l'ordre du serveur. */
export function mecanismesMobiles(offerts: readonly string[]): MecanismeMobile[] {
  return offerts.filter((mode): mode is MecanismeMobile => (MECANISMES_MOBILES as readonly string[]).includes(mode));
}

/**
 * Les traits en chemin vectoriel « M x y L x y … », ramenés au cadre de 300 × 150 en entiers bornés — la forme que
 * le serveur accepte, identique à celle de l'écran web.
 */
export function cheminDuTrace(traits: readonly (readonly Point[])[], largeur: number, hauteur: number): string {
  const echelleX = LARGEUR_DU_TRACE / Math.max(largeur, 1);
  const echelleY = HAUTEUR_DU_TRACE / Math.max(hauteur, 1);
  const borne = (valeur: number, maximum: number) => Math.min(maximum, Math.max(0, Math.round(valeur)));
  return traits.filter((trait) => trait.length > 0).map((trait) => trait.map((point, rang) =>
    `${rang === 0 ? 'M' : 'L'} ${borne(point.x * echelleX, LARGEUR_DU_TRACE)} ${borne(point.y * echelleY, HAUTEUR_DU_TRACE)}`)
    .join(' ')).join(' ');
}

export function segmentsDuChemin(chemin: string): number {
  return chemin ? chemin.split(' L ').length - 1 : 0;
}

/** Relève la position par le service de l'appareil; un refus ou une panne devient une raison consignée. */
export async function releverLaPosition(service: ServiceDeLocalisation): Promise<Releve> {
  try {
    if (!(await service.demanderLaPermission())) {
      return { indisponible: 'PERMISSION_REFUSEE' };
    }
    const position = await service.position();
    return { latitude: position.latitude, longitude: position.longitude,
      precisionMetres: Math.round(position.precision ?? 0) };
  } catch {
    return { indisponible: 'POSITION_INDISPONIBLE' };
  }
}

/** Le localisateur de l'appareil, bâti sur son service de position. */
export function localisateurSur(service: ServiceDeLocalisation): Localisateur {
  return { relever: () => releverLaPosition(service) };
}

/** L'état de la position en clair. */
export function etatDeLaPosition(releve: Releve | null): string {
  if (!releve) {
    return libellesDesPreuves.positionNonRelevee;
  }
  return 'indisponible' in releve ? LIBELLES_DES_RAISONS[releve.indisponible]
    : `Position relevée (incertitude ${releve.precisionMetres} m); elle sera comparée au lieu à la confirmation.`;
}

/** La preuve à envoyer pour ce mécanisme, ou ce qu'il manque pour la composer. */
export function preuveDepuis(mode: MecanismeMobile, saisie: SaisieDeLaPreuve): { preuve: PreuveEnvoyee | null }
  | { erreur: string } {
  if (mode === 'SIGNATURE_DE_L_USAGER') {
    if (!saisie.signataire.trim()) {
      return { erreur: 'Écrivez le nom de qui signe.' };
    }
    if (saisie.moyen === 'SUR_PLACE') {
      // La session de VinaSign se mène à part (signature-sur-place.ts) : seule la file arrive ici, sans réseau.
      return { erreur: libellesDesPreuves.surPlaceHorsLigne };
    }
    if (saisie.moyen === 'TRACE' && (segmentsDuChemin(saisie.trace) < SEGMENTS_MINIMAUX
      || saisie.trace.length > LONGUEUR_MAXIMALE_DU_TRACE)) {
      return { erreur: 'Faites tracer la signature dans la zone, ou choisissez « Taper son nom ».' };
    }
    return { preuve: { signature: { signataire: saisie.signataire.trim(), qualite: saisie.qualite,
      trace: saisie.moyen === 'TRACE' ? saisie.trace : null } } };
  }
  if (mode === 'GEOLOCALISATION') {
    const releve = saisie.releve;
    if (!releve) {
      return { erreur: 'Relevez votre position, ou confirmez sans la partager.' };
    }
    return { preuve: { position: 'indisponible' in releve
      ? { latitude: null, longitude: null, precisionMetres: null, indisponible: releve.indisponible }
      : { ...releve, indisponible: null } } };
  }
  return { preuve: null };
}

/**
 * Le récapitulatif lu par l'usager avant de signer. Critère 7.1 (US-620) : le service, le lieu et les tâches saisis y
 * figurent en clair, d'après les listes emportées; un service ou un lieu non saisi est celui du planifié. Addenda 3,
 * Q19 (US-623) : le mode de réalisation aussi, s'il est dit.
 */
export function recapitulatif(usager: string | null, statut: string, constat: ContenuDeConfirmation,
  listes?: Pick<ListesDeSaisie, 'services' | 'taches' | 'modes'> | null): string {
  const lignes = [`Usager : ${usager ?? '—'}`, `Statut : ${statut}`];
  if (constat.service) {
    lignes.push(`Service : ${libelleDe(listes?.services, constat.service)}`);
  }
  if (constat.debut && constat.fin) {
    lignes.push(`Période : de ${constat.debut.replace('T', ' ')} à ${constat.fin.replace('T', ' ')}`
      + ` (${constat.dureeMinutes} min)`);
  }
  if (constat.lieu) {
    lignes.push(`Lieu : ${constat.lieu}`);
  }
  if (constat.taches && constat.taches.length > 0) {
    lignes.push(`Tâches réalisées : ${constat.taches.map((tache) => libelleDe(listes?.taches, tache)).join(', ')}`);
  }
  if (constat.modeDeRealisation) {
    lignes.push(`Mode de réalisation : ${libelleDe(listes?.modes, constat.modeDeRealisation)}`);
  }
  return lignes.join('\n');
}

function libelleDe(choix: readonly Choix[] | undefined, id: string): string {
  return choix?.find((option) => option.id === id)?.libelle ?? id;
}

/** La commande du serveur : le constat construit par les règles de la saisie, le mécanisme et sa preuve. */
export function commandeEnLigne(mode: MecanismeMobile, constat: ContenuDeConfirmation, preuve: PreuveEnvoyee | null)
  : CommandeConstatEnLigne {
  return { mode, provenance: null, statut: constat.statut, service: constat.service ?? null, debut: constat.debut,
    fin: constat.fin, dureeMinutes: constat.dureeMinutes, lieu: constat.lieu ?? null, taches: [...(constat.taches ?? [])],
    motif: constat.motif, precision: constat.precision, modeDeRealisation: constat.modeDeRealisation ?? null, preuve };
}

/**
 * Confirme en ligne : compose la preuve, envoie, et dit en clair le résultat; un refus du serveur est rendu tel
 * quel, jamais mis en file — la preuve ne vaut qu'au moment où elle est donnée.
 */
export async function confirmerEnLigne(
  serveur: ConfirmationsEnLigne,
  occurrence: string,
  mode: MecanismeMobile,
  entree: { readonly constat: ContenuDeConfirmation; readonly saisie: SaisieDeLaPreuve },
): Promise<{ readonly confirme: boolean; readonly message: string; readonly horsLigne?: true }> {
  const composee = preuveDepuis(mode, entree.saisie);
  if ('erreur' in composee) {
    return { confirme: false, message: composee.erreur };
  }
  try {
    await serveur.confirmer(occurrence, commandeEnLigne(mode, entree.constat, composee.preuve));
    return { confirme: true, message: libellesDesPreuves.confirme };
  } catch (echec) {
    // `fetch` signale l'absence de réseau par un TypeError, dont le message est en anglais.
    if (echec instanceof TypeError) {
      return { confirme: false, message: libellesDesPreuves.indisponible, horsLigne: true };
    }
    const message = echec instanceof Error && echec.message ? echec.message : libellesDesPreuves.refuse;
    // Une panne du serveur n'est pas un refus : la confirmation peut être gardée pour plus tard.
    return (statutDe(echec) ?? 0) >= ERREUR_DU_SERVEUR ? { confirme: false, message, horsLigne: true }
      : { confirme: false, message };
  }
}

/** Port de la file chiffrée : met en file une confirmation avec sa preuve. */
export type MiseEnFile = (constat: ContenuDeConfirmation) => Promise<unknown>;

/**
 * Garde la confirmation et sa preuve pour le retour du réseau. Une confirmation par l'intervenant seul n'a pas de
 * preuve : elle part comme la saisie ordinaire de la tournée.
 */
export async function confirmerHorsLigne(
  mettreEnFile: MiseEnFile,
  mode: MecanismeMobile,
  entree: { readonly constat: ContenuDeConfirmation; readonly saisie: SaisieDeLaPreuve },
): Promise<{ readonly confirme: boolean; readonly message: string }> {
  const composee = preuveDepuis(mode, entree.saisie);
  if ('erreur' in composee) {
    return { confirme: false, message: composee.erreur };
  }
  try {
    await mettreEnFile(composee.preuve ? { ...entree.constat, preuve: composee.preuve } : entree.constat);
    return { confirme: true, message: libellesDesPreuves.enFile };
  } catch (echec) {
    return { confirme: false, message: echec instanceof Error ? echec.message : String(echec) };
  }
}
