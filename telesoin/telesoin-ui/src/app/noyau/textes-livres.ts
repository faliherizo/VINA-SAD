/**
 * Libellés livrés et interpolation, sans dépendance à Angular (critère 1.2, ADR-0122) : ce que lisent aussi les modules
 * de calcul partagés avec les doublures de bout en bout (langage d'expressions, évaluation d'une fiche), chargés hors
 * de l'application.
 */

/** Paramètre d'interpolation d'un libellé : {@code {{nom}}}, espaces tolérés. */
const PARAMETRE = /\{\{\s*([A-Za-z]\w*)\s*\}\}/g;

/** Les valeurs d'un libellé, par paramètre; une valeur absente (nulle) s'affiche vide, comme dans un gabarit. */
export type Parametres = Readonly<Record<string, unknown>>;

/** Substitue à chaque {@code {{nom}}} sa valeur; un paramètre qui n'est pas fourni reste tel quel. */
export function interpoler(texte: string, parametres: Parametres): string {
  return texte.replace(PARAMETRE, (trouve, nom: string) =>
    nom in parametres ? String(parametres[nom] ?? '') : trouve,
  );
}

/** Ce qu'un écran affiche pour une de ses clés, paramètres interpolés. */
export type Traduction<C extends string> = (cle: C, parametres?: Parametres) => string;

/**
 * La traduction qui ne connaît que les valeurs livrées : ce que rend une fonction de présentation appelée sans
 * la langue de l'écran (essai, message composé hors d'un composant).
 */
export function livre<T extends Readonly<Record<string, string>>>(livres: T): Traduction<Extract<keyof T, string>> {
  return (cle, parametres = {}) => interpoler(livres[cle], parametres);
}
