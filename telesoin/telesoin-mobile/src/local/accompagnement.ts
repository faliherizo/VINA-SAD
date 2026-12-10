/**
 * Le proche aidant et la personne qu'il accompagne (US-553, ADR-0149).
 *
 * <p>Sans réseau ni React : ce qui se décide ici — qui doit choisir une personne, ce que dit chaque choix, ce que le
 * lecteur d'écran annonce — s'éprouve sous Node, et l'écran ne fait qu'afficher.
 */

/**
 * Rôles qui entrent sans choisir une personne : l'usagère ouvre son propre dossier, l'intervenant sa tournée
 * (ADR-0050). Les autres accompagnent quelqu'un.
 */
export const ROLES_SANS_ACCOMPAGNEMENT: readonly string[] = ['ROLE_TS_USAGER', 'ROLE_TS_INTERVENANT'];

/** Ce que le choix lit d'une personne accessible (structure de `UsagerAccessible`, servie par `mes-acces`). */
export interface PersonneAccompagnable {
  readonly usager: string;
  readonly nomUsager?: string | null;
  readonly libelleLien: string;
  readonly peutSaisir: boolean;
  readonly suiviOuvert: boolean;
}

export const libellesDeLAccompagnement = {
  titre: 'Qui accompagnez-vous ?',
  aucune:
    "Aucune personne ne vous a donné accès à son dossier. C'est elle qui accorde cet accès, depuis son propre "
    + 'compte ; personne ne peut le faire à sa place.',
  saisie: 'vous pouvez saisir ses mesures',
  consultation: 'consultation seulement',
  suiviTermine: 'Son suivi est terminé.',
  continuer: 'Continuer',
  sansNom: 'Personne suivie (nom non communiqué)',
  courante: 'Affichée en ce moment',
  changer: 'Changer de personne accompagnée',
  revenir: 'Revenir',
  indisponible:
    "La liste des personnes que vous accompagnez vient du serveur, qui ne répond pas. Réessayez quand le réseau sera "
    + 'revenu.',
} as const;

/** Un compte qui porte l'un de ces rôles n'accompagne personne : il n'a ni choix à faire, ni personne à changer. */
export function estAccompagnant(roles: readonly string[] | undefined): boolean {
  return !(roles ?? []).some((role) => ROLES_SANS_ACCOMPAGNEMENT.includes(role));
}

/**
 * Le nom sous lequel la personne se choisit : celui de sa fiche (US-610).
 *
 * <p>L'écran affichait l'identifiant du dossier — trente-six caractères qu'un proche ne retient pas, et qui ne
 * distinguent pas son père de sa mère. La doublure de l'essai rendait un nom à cette place; le vrai serveur rendait
 * l'identifiant, comme son contrat le dit. Sans nom connu, l'écran le dit en clair plutôt que de montrer l'identifiant.
 */
export function nomDeLaPersonne(personne: PersonneAccompagnable): string {
  return personne.nomUsager?.trim() || libellesDeLAccompagnement.sansNom;
}

/** La ligne qui suit le nom : le lien, puis ce que le consentement permet. */
export function precisionDuChoix(personne: PersonneAccompagnable): string {
  const droit = personne.peutSaisir ? libellesDeLAccompagnement.saisie : libellesDeLAccompagnement.consultation;
  return `${personne.libelleLien} — ${droit}`;
}

/**
 * Le nom que le lecteur d'écran annonce pour le bouton d'une personne.
 *
 * <p>Plusieurs boutons « Continuer » à la suite ne se distinguent pas à l'oreille, qui parcourt souvent la liste des
 * boutons sans le texte qui les entoure (WCAG 2.4.6). Le nom de la personne y figure donc, et celle qu'on affiche déjà
 * est dite telle.
 */
export function nomAccessibleDuChoix(personne: PersonneAccompagnable, courante: string | null): string {
  const base = `${libellesDeLAccompagnement.continuer} avec ${nomDeLaPersonne(personne)}`;
  return personne.usager === courante ? `${base}, ${libellesDeLAccompagnement.courante.toLowerCase()}` : base;
}

/**
 * Les personnes dans l'ordre où elles se lisent : celle qu'on affiche déjà en tête, les suivis ouverts avant les
 * suivis terminés — un consentement survit à la fin du suivi, mais ce n'est pas là qu'on cherche d'abord.
 */
export function personnesAProposer<P extends PersonneAccompagnable>(
  personnes: readonly P[],
  courante: string | null,
): readonly P[] {
  const rang = (personne: P) => (personne.usager === courante ? 0 : personne.suiviOuvert ? 1 : 2);
  return [...personnes].sort((a, b) => rang(a) - rang(b));
}
