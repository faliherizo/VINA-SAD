import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_RUBRIQUES_DE_NOTE } from './libelles-rubriques-de-note';

/** Les quatre rubriques d'une note de version (Devis 15.3, ADR-0038). */
export type RubriqueDeNote = 'NOUVEAUTE' | 'MODIFICATION' | 'IMPACT_CONNU' | 'ACTION_ATTENDUE';

/** Les deux publics que nomme le critère 15.3. */
export type PublicDeLaNote = 'UTILISATEURS' | 'ADMINISTRATEURS';

export interface ElementDeNote {
  readonly rubrique: RubriqueDeNote;
  readonly publicVise: PublicDeLaNote;
  readonly texte: string;
  /** Version anglaise facultative, rédigée par l'exploitation (ADR-0122); absente ou nulle sinon. */
  readonly texteAnglais?: string | null;
}

/** Dans l'ordre où la note se lit : ce qui arrive, ce qui change, ce qui en découle, ce qu'il faut faire. */
export const RUBRIQUES = (traduire: Traduction<keyof typeof LIBELLES_RUBRIQUES_DE_NOTE> = livre(LIBELLES_RUBRIQUES_DE_NOTE)): readonly { readonly cle: RubriqueDeNote; readonly libelle: string }[] => ([
  { cle: 'NOUVEAUTE', get libelle() { return traduire('ecran.rubriques-de-note.nouveautes'); } },
  { cle: 'MODIFICATION', get libelle() { return traduire('ecran.rubriques-de-note.modifications'); } },
  { cle: 'IMPACT_CONNU', get libelle() { return traduire('ecran.rubriques-de-note.impacts-connus'); } },
  { cle: 'ACTION_ATTENDUE', get libelle() { return traduire('ecran.rubriques-de-note.actions-attendues'); } },
]);

export const PUBLICS = (traduire: Traduction<keyof typeof LIBELLES_RUBRIQUES_DE_NOTE> = livre(LIBELLES_RUBRIQUES_DE_NOTE)): readonly { readonly cle: PublicDeLaNote; readonly libelle: string }[] => ([
  { cle: 'UTILISATEURS', get libelle() { return traduire('ecran.rubriques-de-note.pour-les-utilisateurs'); } },
  { cle: 'ADMINISTRATEURS', get libelle() { return traduire('ecran.rubriques-de-note.pour-les-administrateurs'); } },
]);

/** Les éléments d'une rubrique, regroupés par public, en ne gardant que les publics visés. */
export function parPublic(
  elements: readonly ElementDeNote[],
  rubrique: RubriqueDeNote, traduire: Traduction<keyof typeof LIBELLES_RUBRIQUES_DE_NOTE> = livre(LIBELLES_RUBRIQUES_DE_NOTE),
): readonly { readonly libelle: string; readonly textes: readonly string[] }[] {
  return PUBLICS(traduire).map((public_) => ({
    libelle: public_.libelle,
    textes: elements
      .filter((element) => element.rubrique === rubrique && element.publicVise === public_.cle)
      .map((element) => element.texte),
  })).filter((groupe) => groupe.textes.length > 0);
}
