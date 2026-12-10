import { DestinationOfferte } from '../../noyau/rubriques';

/** Les familles de l'espace « Administration » (US-579, maquette E15 ③), dans l'ordre où la page les présente. */
export type FamilleDeLAdministration =
  | 'etablissement'
  | 'listes-et-libelles'
  | 'outils-cliniques'
  | 'acces-et-partenaires'
  | 'donnees-et-conformite'
  | 'exploitation';

/** Chemin de la configuration des types et des gabarits de plan, hors plan de navigation (rattachée aux plans). */
export const CHEMIN_DES_TYPES_DE_PLAN = '/parametrage/types-de-plan';

/**
 * Le rangement de la maquette, famille par famille. Chaque chemin de la rubrique « Administration » y figure une fois
 * (essai Karma); les écrans d'une famille gardent leur adresse, leur titre et leurs droits. La configuration des types
 * de plan, qui n'est pas au plan de navigation, s'ajoute aux outils cliniques quand elle est permise.
 */
export const FAMILLES_DE_L_ADMINISTRATION: readonly { readonly famille: FamilleDeLAdministration; readonly chemins: readonly string[] }[] = [
  {
    famille: 'etablissement',
    chemins: ['/organisation', '/parametres-locaux', '/parametres', '/rattachements', '/horaire-des-rappels'],
  },
  {
    famille: 'listes-et-libelles',
    chemins: ['/referentiels', '/libelles-de-l-interface', '/dictionnaire-des-interventions'],
  },
  {
    famille: 'outils-cliniques',
    chemins: ['/questionnaires', '/protocoles', CHEMIN_DES_TYPES_DE_PLAN, '/signatures/regles', '/cycles-de-vie'],
  },
  {
    famille: 'acces-et-partenaires',
    chemins: ['/super-administration', '/administration', '/roles', '/soutien', '/regles-des-types-de-partenaires', '/clients-externes'],
  },
  {
    famille: 'donnees-et-conformite',
    chemins: [
      '/journal',
      '/regles-de-consignation',
      '/conservation',
      '/destructions',
      '/donnees',
      '/import-de-demarrage',
      '/gouvernance-ia',
      '/evenements-de-securite',
    ],
  },
  {
    famille: 'exploitation',
    chemins: [
      '/exploitation',
      '/exploitation/modules',
      '/exploitation/modeles-de-parametrage',
      '/interfaces',
      '/parc',
      '/console-objets',
      '/exploitation/incidents',
      '/exploitation/evenements-de-securite',
      '/exploitation/tentatives-sur-compte-inconnu',
      '/exploitation/journal',
      '/exploitation/vue-d-ensemble',
      '/exploitation/destructions',
      '/exploitation/soutien',
      '/exploitation/billetterie',
      '/exploitation/lecture-analytique',
      '/exploitation/notes-de-version',
      '/exploitation/travaux-planifies',
      '/exploitation/jours-feries',
    ],
  },
];

/** Une famille telle que la page la montre : ses réglages offerts, et ceux qui répondent à la recherche. */
export interface FamilleOfferte {
  readonly famille: FamilleDeLAdministration;
  readonly reglages: readonly DestinationOfferte[];
}

/** Un texte sans casse ni accents : « Rôles » se trouve en tapant « role ». */
export function sansAccents(texte: string): string {
  return texte.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

/**
 * Les familles qui ont au moins un réglage offert répondant au terme (nom ou phrase de l'écran), chacune réduite à ces
 * réglages, dans l'ordre du rangement; un terme vide garde tout ce qui est offert.
 */
export function famillesOffertes(offerts: readonly DestinationOfferte[], terme: string): readonly FamilleOfferte[] {
  const parChemin = new Map(offerts.map((reglage) => [reglage.chemin, reglage]));
  const cherche = sansAccents(terme);
  const repond = (reglage: DestinationOfferte) =>
    cherche === '' || sansAccents(`${reglage.libelle} ${reglage.precision}`).includes(cherche);
  return FAMILLES_DE_L_ADMINISTRATION.flatMap(({ famille, chemins }) => {
    const reglages = chemins.flatMap((chemin) => parChemin.get(chemin) ?? []).filter(repond);
    return reglages.length === 0 ? [] : [{ famille, reglages }];
  });
}
