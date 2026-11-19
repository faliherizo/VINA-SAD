/** Les quatre rubriques d'une note de version (Devis 15.3, ADR-0038). */
export type RubriqueDeNote = 'NOUVEAUTE' | 'MODIFICATION' | 'IMPACT_CONNU' | 'ACTION_ATTENDUE';

/** Les deux publics que nomme le critère 15.3. */
export type PublicDeLaNote = 'UTILISATEURS' | 'ADMINISTRATEURS';

export interface ElementDeNote {
  readonly rubrique: RubriqueDeNote;
  readonly publicVise: PublicDeLaNote;
  readonly texte: string;
}

/** Dans l'ordre où la note se lit : ce qui arrive, ce qui change, ce qui en découle, ce qu'il faut faire. */
export const RUBRIQUES: readonly { readonly cle: RubriqueDeNote; readonly libelle: string }[] = [
  { cle: 'NOUVEAUTE', libelle: 'Nouveautés' },
  { cle: 'MODIFICATION', libelle: 'Modifications' },
  { cle: 'IMPACT_CONNU', libelle: 'Impacts connus' },
  { cle: 'ACTION_ATTENDUE', libelle: 'Actions attendues' },
];

export const PUBLICS: readonly { readonly cle: PublicDeLaNote; readonly libelle: string }[] = [
  { cle: 'UTILISATEURS', libelle: 'Pour les utilisateurs' },
  { cle: 'ADMINISTRATEURS', libelle: 'Pour les administrateurs' },
];

/** Les éléments d'une rubrique, regroupés par public, en ne gardant que les publics visés. */
export function parPublic(
  elements: readonly ElementDeNote[],
  rubrique: RubriqueDeNote,
): readonly { readonly libelle: string; readonly textes: readonly string[] }[] {
  return PUBLICS.map((public_) => ({
    libelle: public_.libelle,
    textes: elements
      .filter((element) => element.rubrique === rubrique && element.publicVise === public_.cle)
      .map((element) => element.texte),
  })).filter((groupe) => groupe.textes.length > 0);
}
