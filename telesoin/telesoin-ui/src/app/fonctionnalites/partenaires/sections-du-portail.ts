import { Avis, Portail } from './service-partenaires';

/**
 * Les sections du portail partenaire (US-578, maquette E13 b), dans l'ordre de la maquette : avis, demandes orientées,
 * mandats, visites, plans partagés, disponibilités, documents. Chacune n'est offerte que si les règles du type du
 * partenaire ouvrent sa fonction (critère 8.3, ADR-0141); les avis et les mandats le sont toujours.
 */
export type SectionDuPortail =
  | 'avis'
  | 'orientations'
  | 'mandats'
  | 'visites'
  | 'plans'
  | 'disponibilites'
  | 'documents';

/** La fonction du portail qui ouvre une section; `null` : toujours ouverte. */
const ORDRE_DES_SECTIONS: readonly { readonly section: SectionDuPortail; readonly fonction: string | null }[] = [
  { section: 'avis', fonction: null },
  { section: 'orientations', fonction: 'ORIENTATIONS' },
  { section: 'mandats', fonction: null },
  { section: 'visites', fonction: 'CONFIRMATION_DES_SERVICES' },
  { section: 'plans', fonction: 'PLANS_PARTAGES' },
  { section: 'disponibilites', fonction: 'DISPONIBILITES' },
  { section: 'documents', fonction: 'PIECES_PARTAGEES' },
];

/** Les fonctions que la phrase de portée nomme, dans l'ordre de `FonctionDuPortail` côté serveur. */
export type FonctionNommee =
  | 'orientations'
  | 'messages'
  | 'signalements'
  | 'confirmation-des-services'
  | 'services-declares'
  | 'disponibilites'
  | 'pieces-partagees'
  | 'depot-de-pieces'
  | 'plans-partages';

const FONCTIONS: Readonly<Record<string, FonctionNommee>> = {
  ORIENTATIONS: 'orientations',
  MESSAGES: 'messages',
  SIGNALEMENTS: 'signalements',
  CONFIRMATION_DES_SERVICES: 'confirmation-des-services',
  SERVICES_DECLARES: 'services-declares',
  DISPONIBILITES: 'disponibilites',
  PIECES_PARTAGEES: 'pieces-partagees',
  DEPOT_DE_PIECES: 'depot-de-pieces',
  PLANS_PARTAGES: 'plans-partages',
};

/** Les sections offertes au partenaire, dans l'ordre de lecture du portail. */
export function sectionsDuPortail(fonctions: readonly string[]): readonly SectionDuPortail[] {
  return ORDRE_DES_SECTIONS.filter(({ fonction }) => fonction === null || fonctions.includes(fonction)).map(
    ({ section }) => section,
  );
}

/** Les fonctions ouvertes que le portail sait nommer, dans l'ordre du serveur; une fonction inconnue est tue. */
export function fonctionsOuvertes(fonctions: readonly string[]): readonly FonctionNommee[] {
  return Object.keys(FONCTIONS)
    .filter((code) => fonctions.includes(code))
    .map((code) => FONCTIONS[code]);
}

/** Le geste qu'un avis offre : voir la demande, lire le message, voir le mandat. */
export type GesteDeLAvis = 'demande' | 'message' | 'mandat';

/** Où mène le bouton d'un avis : l'élément de la page qui le concerne, et l'usager qui le nomme. */
export interface CibleDeLAvis {
  readonly geste: GesteDeLAvis;
  /** L'identifiant de l'élément de la page (`orientation-…`, `mandat-…`). */
  readonly element: string;
  readonly usager: string;
}

/** Les natures d'avis (`NatureDAvis` côté serveur) et ce que désigne leur référence. */
const GESTES: Readonly<Record<string, GesteDeLAvis>> = {
  NOUVELLE_DEMANDE: 'demande',
  DEMANDE_RETIREE: 'demande',
  MESSAGE_RECU: 'message',
  ECHEANCE_DE_LA_DEMANDE: 'mandat',
  SIGNALEMENT_PRIS_EN_CHARGE: 'mandat',
  MANDAT_TERMINE: 'mandat',
  // US-617 (ADR-0218) : les modifications de l'établissement désignent le mandat qu'elles touchent; celle d'un plan
  // partagé désigne l'accès au plan, que la section des plans montre, et n'a donc pas de bouton ici.
  PRIORITE_DE_LA_DEMANDE_MODIFIEE: 'mandat',
  ECHEANCE_DE_LA_DEMANDE_MODIFIEE: 'mandat',
  PIECE_PARTAGEE: 'mandat',
  PIECE_RETIREE_DU_PARTAGE: 'mandat',
  DEPOT_ACCEPTE: 'mandat',
  DEPOT_REFUSE: 'mandat',
  SERVICE_DECLARE_RECONNU: 'mandat',
  SERVICE_DECLARE_CONTESTE: 'mandat',
};

/**
 * La cible d'un avis dans la page, ou `null` : l'avis d'une fin d'entente ne désigne rien que le portail montre, et
 * une demande ou un mandat absent de la page (section fermée par les règles du type) n'a pas de bouton qui mènerait
 * nulle part.
 */
export function cibleDeLAvis(avis: Avis, portail: Portail): CibleDeLAvis | null {
  const geste = GESTES[avis.nature];
  if (!geste) {
    return null;
  }
  if (geste === 'demande') {
    const orientation = portail.fonctions.includes('ORIENTATIONS')
      ? portail.orientations.find((une) => une.identifiant === avis.reference)
      : undefined;
    return orientation ? { geste, element: `orientation-${orientation.identifiant}`, usager: orientation.nomUsager } : null;
  }
  const mandat = portail.mandats.find((un) => un.identifiant === avis.reference);
  return mandat ? { geste, element: `mandat-${mandat.identifiant}`, usager: mandat.nomUsager } : null;
}
