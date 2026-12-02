/**
 * Les onglets et les vues de la page « Horaires, charges et continuité » (US-576, maquette E10) : chaque vue est un
 * écran existant, gardé à son adresse — la garde, l'aide, le rail et les liens enregistrés décident comme avant.
 */
export type VueDeLEquipe =
  | 'disponibilites'
  | 'horaires'
  | 'mon-horaire'
  | 'charge-de-travail'
  | 'charges-de-cas'
  | 'continuite'
  | 'changements-de-situation';

export type OngletDeLEquipe = 'horaires' | 'charges' | 'continuite';

export interface VueOfferte {
  readonly vue: VueDeLEquipe;
  readonly chemin: string;
}

export interface OngletOffert {
  readonly onglet: OngletDeLEquipe;
  /** Où mène l'onglet : sa première vue offerte. */
  readonly chemin: string;
  readonly vues: readonly VueOfferte[];
}

/** Le rangement de la maquette, onglet par onglet, vues dans l'ordre où l'onglet les présente. */
export const ONGLETS_DE_L_EQUIPE: readonly { readonly onglet: OngletDeLEquipe; readonly vues: readonly VueOfferte[] }[] = [
  {
    onglet: 'horaires',
    vues: [
      { vue: 'disponibilites', chemin: '/disponibilites-de-l-equipe' },
      { vue: 'horaires', chemin: '/horaires' },
      { vue: 'mon-horaire', chemin: '/mon-horaire' },
    ],
  },
  {
    onglet: 'charges',
    vues: [
      { vue: 'charge-de-travail', chemin: '/charge-de-travail' },
      { vue: 'charges-de-cas', chemin: '/charges-de-cas' },
    ],
  },
  {
    onglet: 'continuite',
    vues: [
      { vue: 'continuite', chemin: '/continuite' },
      { vue: 'changements-de-situation', chemin: '/changements-de-situation' },
    ],
  },
];

/** Les onglets dont une vue au moins est offerte, chacun réduit à ses vues offertes. */
export function ongletsOfferts(estOffert: (chemin: string) => boolean): readonly OngletOffert[] {
  return ONGLETS_DE_L_EQUIPE.flatMap(({ onglet, vues }) => {
    const offertes = vues.filter((vue) => estOffert(vue.chemin));
    return offertes.length === 0 ? [] : [{ onglet, chemin: offertes[0].chemin, vues: offertes }];
  });
}

/** L'onglet qui contient une vue. */
export function ongletDeLaVue(vue: VueDeLEquipe): OngletDeLEquipe {
  return ONGLETS_DE_L_EQUIPE.find((onglet) => onglet.vues.some((candidate) => candidate.vue === vue))!.onglet;
}
