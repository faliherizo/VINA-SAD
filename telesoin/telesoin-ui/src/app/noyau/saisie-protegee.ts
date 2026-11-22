/**
 * Une saisie que l'écran ne veut pas perdre (critère 4.5 du Devis, ADR-0057) : elle sait si quelque chose
 * n'est pas encore enregistré, et demande à la personne ce qu'elle veut faire avant de quitter.
 */
export interface SaisieProtegee {
  aDesModificationsNonEnregistrees(): boolean;
  /** Vrai si l'on peut quitter : enregistré, ou abandon voulu. Faux si la personne reste. */
  confirmerLaSortie(): Promise<boolean>;
}
