/**
 * Lecture de la valeur qu'un usager inscrit dans « Mes mesures » (US-552).
 *
 * <p>Une valeur illisible était ignorée en silence : la personne touchait « Envoyer » et rien ne se passait. Pour une
 * personne âgée, un bouton qui ne répond pas se lit comme une panne, et la mesure n'est jamais reprise. Chaque refus
 * dit donc quoi corriger (WCAG 3.3.1 et 3.3.3), et la saisie reste dans le champ.
 */

export const libellesDeLaMesure = {
  vide: 'Inscrivez une valeur avant d’envoyer.',
  pasUnNombre: 'Inscrivez seulement des chiffres, avec une virgule s’il le faut : par exemple 72 ou 36,8.',
  negative: 'La valeur doit être plus grande que zéro.',
} as const;

export type LectureDeLaMesure =
  | { readonly valeur: number }
  | { readonly erreur: string };

/** Les chiffres, une virgule ou un point décimal, rien d'autre : « 1e3 » ou « 0x10 » ne sont pas des mesures. */
const NOMBRE = /^\d+(?:[.,]\d+)?$/;

export function lireLaMesure(saisie: string): LectureDeLaMesure {
  const texte = saisie.trim();
  if (texte === '') {
    return { erreur: libellesDeLaMesure.vide };
  }
  if (!NOMBRE.test(texte)) {
    return { erreur: libellesDeLaMesure.pasUnNombre };
  }
  const valeur = Number(texte.replace(',', '.'));
  return valeur > 0 ? { valeur } : { erreur: libellesDeLaMesure.negative };
}
