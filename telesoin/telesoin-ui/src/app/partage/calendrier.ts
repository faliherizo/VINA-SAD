/**
 * Placement des plages d'un calendrier à la semaine (ADR-0199) : Mon agenda, Mon horaire et la semaine d'un
 * intervenant partagent la même grille horaire.
 *
 * <p>Tout est en minutes depuis minuit, dans les heures de l'établissement que le serveur rend déjà (« 08:30 »). Une
 * plage qui couvre toute la journée (« 00:00 » à « 24:00 ») ne se place pas sur la grille : elle va dans la rangée
 * « Toute la journée », sinon elle étirerait la grille sur vingt-quatre heures pour un seul bandeau.
 *
 * <p>Les plages qui se chevauchent se rangent côte à côte, en voies. Une plage brève est montrée plus haute que sa
 * durée — une cible de 44 px au moins —, et c'est cette hauteur montrée, non la durée, qui décide des voies : deux
 * plages de quinze minutes consécutives ne doivent pas se recouvrir à l'écran.
 */

/** Hauteur d'une heure sur la grille : un bloc de trois quarts d'heure y tient trois lignes (heure, nom sur deux). */
export const PIXELS_PAR_HEURE = 72;

/** Hauteur minimale d'une plage montrée : la cible tactile de 44 px (WCAG 2.5.8, porté à 44 px pour le public). */
export const HAUTEUR_MINIMALE = 44;

/** Hauteur minimale d'une plage qui ne se choisit pas : deux lignes de petit texte, soit une demi-heure. */
export const HAUTEUR_MINIMALE_DE_LECTURE = 36;

/** Bornes par défaut d'une semaine sans plage : une journée de travail ordinaire. */
export const BORNES_PAR_DEFAUT: Bornes = { debut: 8 * 60, fin: 18 * 60 };

const MINUTES_PAR_JOUR = 24 * 60;

export interface PlageAPlacer {
  readonly cle: string;
  /** « HH:mm », heures de l'établissement. */
  readonly debut: string;
  readonly fin: string;
}

export interface Bornes {
  readonly debut: number;
  readonly fin: number;
}

export interface Placement {
  /** Distance au haut de la grille et hauteur montrée, en pixels. */
  readonly haut: number;
  readonly hauteur: number;
  /** Voie de la plage et nombre de voies de son groupe de plages qui se chevauchent. */
  readonly voie: number;
  readonly voies: number;
}

/** « 08:30 » → 510; « 24:00 » → 1440. Une heure illisible vaut minuit, plutôt qu'une grille cassée. */
export function enMinutes(heure: string): number {
  const correspondance = /^(\d{1,2}):(\d{2})/.exec(heure);
  if (!correspondance) return 0;
  return Math.min(MINUTES_PAR_JOUR, Number(correspondance[1]) * 60 + Number(correspondance[2]));
}

/** La fin, ramenée au même jour : une plage qui passe minuit s'arrête, sur cette journée, à minuit. */
function finDe(plage: PlageAPlacer): number {
  const debut = enMinutes(plage.debut);
  const fin = enMinutes(plage.fin);
  return fin <= debut ? MINUTES_PAR_JOUR : fin;
}

export function couvreLaJournee(plage: PlageAPlacer): boolean {
  return enMinutes(plage.debut) === 0 && finDe(plage) >= MINUTES_PAR_JOUR - 1;
}

/** Les heures entières que la grille doit montrer : de la plus tôt à la plus tardive, jamais moins que la journée par défaut. */
export function bornesDe(plages: readonly PlageAPlacer[], defaut: Bornes = BORNES_PAR_DEFAUT): Bornes {
  const placees = plages.filter((plage) => !couvreLaJournee(plage));
  const debut = Math.min(defaut.debut, ...placees.map((plage) => enMinutes(plage.debut)));
  const fin = Math.max(defaut.fin, ...placees.map(finDe));
  return { debut: Math.floor(debut / 60) * 60, fin: Math.min(MINUTES_PAR_JOUR, Math.ceil(fin / 60) * 60) };
}

export function hauteurDe(bornes: Bornes): number {
  return ((bornes.fin - bornes.debut) / 60) * PIXELS_PAR_HEURE;
}

/** Les repères d'heure de la gouttière : « 08:00 », « 09:00 »…, chacun avec sa distance au haut de la grille. */
export function reperesDHeure(bornes: Bornes): readonly { readonly libelle: string; readonly haut: number }[] {
  const reperes = [];
  for (let minute = bornes.debut; minute < bornes.fin; minute += 60) {
    reperes.push({
      libelle: `${String(minute / 60).padStart(2, '0')}:00`,
      haut: ((minute - bornes.debut) / 60) * PIXELS_PAR_HEURE,
    });
  }
  return reperes;
}

/**
 * Place les plages d'une colonne : position, hauteur montrée et voie. Les plages de toute la journée sont écartées.
 *
 * <p>La hauteur minimale est celle d'une cible tactile pour une plage qu'on choisit (l'agenda); une plage qui ne se
 * choisit pas (l'horaire) peut descendre jusqu'à deux lignes de texte, et ne pousse pas sa voisine dans une autre voie.
 */
export function placer(
  plages: readonly PlageAPlacer[], bornes: Bornes, hauteurMinimale = HAUTEUR_MINIMALE,
): ReadonlyMap<string, Placement> {
  const minutesMinimales = Math.ceil((hauteurMinimale / PIXELS_PAR_HEURE) * 60);
  const montrees = plages
    .filter((plage) => !couvreLaJournee(plage))
    .map((plage) => {
      const debut = Math.max(bornes.debut, enMinutes(plage.debut));
      const fin = Math.max(Math.min(bornes.fin, finDe(plage)), debut + minutesMinimales);
      return { cle: plage.cle, debut, fin };
    })
    .sort((a, b) => a.debut - b.debut || b.fin - a.fin);

  const placements = new Map<string, Placement>();
  let groupe: { cle: string; debut: number; fin: number; voie: number }[] = [];
  let finDuGroupe = -1;
  const clore = () => {
    const voies = Math.max(1, ...groupe.map((plage) => plage.voie + 1));
    for (const plage of groupe) {
      placements.set(plage.cle, {
        haut: ((plage.debut - bornes.debut) / 60) * PIXELS_PAR_HEURE,
        hauteur: ((plage.fin - plage.debut) / 60) * PIXELS_PAR_HEURE,
        voie: plage.voie,
        voies,
      });
    }
    groupe = [];
  };

  for (const plage of montrees) {
    if (plage.debut >= finDuGroupe) clore();
    const finsDesVoies: number[] = [];
    for (const placee of groupe) {
      finsDesVoies[placee.voie] = Math.max(finsDesVoies[placee.voie] ?? -1, placee.fin);
    }
    let voie = finsDesVoies.findIndex((fin) => fin <= plage.debut);
    if (voie < 0) voie = finsDesVoies.length;
    groupe.push({ ...plage, voie });
    finDuGroupe = Math.max(finDuGroupe, plage.fin);
  }
  clore();
  return placements;
}
