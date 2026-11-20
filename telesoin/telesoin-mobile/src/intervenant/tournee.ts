import { CoffreDeTournee } from './coffre';
import { DossierDeTournee, PaquetDeTournee, VisiteDeTournee } from './contrats';

/**
 * Obtention du paquet de tournée (critères 6.4 et 6.8 du Devis, ADR-0050) : du serveur quand le réseau
 * répond — le paquet est alors rangé au coffre, avec son échéance —, sinon du coffre, tant qu'il n'a pas
 * expiré.
 */

export type ProvenanceDuPaquet = 'serveur' | 'appareil' | 'aucune';

export interface TourneeObtenue {
  readonly paquet: PaquetDeTournee | null;
  readonly provenance: ProvenanceDuPaquet;
}

export async function obtenirLaTournee(
  coffre: CoffreDeTournee,
  charger: () => Promise<PaquetDeTournee>,
): Promise<TourneeObtenue> {
  try {
    const paquet = await charger();
    await coffre.ecrire('paquet', paquet, paquet.expireA);
    return { paquet, provenance: 'serveur' };
  } catch {
    const garde = await coffre.lire<PaquetDeTournee>('paquet');
    return garde ? { paquet: garde, provenance: 'appareil' } : { paquet: null, provenance: 'aucune' };
  }
}

/** Le dossier de l'usager visité, s'il est au paquet (une visite annulée n'en emporte pas). */
export function dossierDe(paquet: PaquetDeTournee, visite: VisiteDeTournee): DossierDeTournee | null {
  return paquet.dossiers.find((dossier) => dossier.usager === visite.usager) ?? null;
}

/** Les visites groupées par jour, dans l'ordre de l'horaire. */
export function parJour(paquet: PaquetDeTournee): readonly [string, readonly VisiteDeTournee[]][] {
  const jours = new Map<string, VisiteDeTournee[]>();
  for (const visite of [...paquet.visites].sort((a, b) => (a.jour + a.debut).localeCompare(b.jour + b.debut))) {
    jours.set(visite.jour, [...(jours.get(visite.jour) ?? []), visite]);
  }
  return [...jours.entries()];
}

/** « 2026-11-20T09:00 » : début de la visite en heure locale, pour préremplir la confirmation. */
export function heureLocale(jour: string, heure: string): string {
  return `${jour}T${heure}`;
}

/** Minutes entre deux heures « HH:mm » d'un même jour; 0 si la fin ne suit pas le début. */
export function dureeEnMinutes(debut: string, fin: string): number {
  const minutes = (heure: string) => {
    const [h, m] = heure.split(':').map(Number);
    return (h ?? 0) * 60 + (m ?? 0);
  };
  return Math.max(0, minutes(fin) - minutes(debut));
}
