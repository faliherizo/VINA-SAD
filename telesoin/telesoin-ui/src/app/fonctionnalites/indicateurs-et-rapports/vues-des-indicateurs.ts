/**
 * Les vues de la page « Indicateurs et rapports » (US-579, maquette E14) : chaque vue est un écran existant, gardé à
 * son adresse — la garde, l'aide, le rail et les liens enregistrés décident comme avant.
 */
export type VueDesIndicateurs =
  | 'cibles'
  | 'rapports'
  | 'constructeur'
  | 'tableaux-de-bord'
  | 'dictionnaire'
  | 'extraction'
  | 'utilisation';

export interface VueDesIndicateursOfferte {
  readonly vue: VueDesIndicateurs;
  /** L'adresse de la vue. */
  readonly chemin: string;
  /** L'entrée du plan qui décide de l'offre : les cibles se lisent sous la permission des rapports. */
  readonly offertePar: string;
}

/** Les cibles en tête (Q33), puis l'ordre de la maquette; « Utilisation » ferme la barre, hors maquette. */
export const VUES_DES_INDICATEURS: readonly VueDesIndicateursOfferte[] = [
  { vue: 'cibles', chemin: '/rapports/cibles', offertePar: '/rapports' },
  { vue: 'rapports', chemin: '/rapports', offertePar: '/rapports' },
  { vue: 'constructeur', chemin: '/constructeur-de-rapports', offertePar: '/constructeur-de-rapports' },
  { vue: 'tableaux-de-bord', chemin: '/tableaux-de-bord', offertePar: '/tableaux-de-bord' },
  { vue: 'dictionnaire', chemin: '/dictionnaire-de-donnees', offertePar: '/dictionnaire-de-donnees' },
  { vue: 'extraction', chemin: '/extraction', offertePar: '/extraction' },
  { vue: 'utilisation', chemin: '/utilisation', offertePar: '/utilisation' },
];

/** Les vues offertes, dans l'ordre de la barre. */
export function vuesDesIndicateursOffertes(estOffert: (chemin: string) => boolean): readonly VueDesIndicateursOfferte[] {
  return VUES_DES_INDICATEURS.filter((vue) => estOffert(vue.offertePar));
}
