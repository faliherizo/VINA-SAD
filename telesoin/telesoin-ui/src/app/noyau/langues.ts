/**
 * Langues de l'interface (critère 1.2, ADR-0108).
 *
 * <p>Le français est la langue de la plateforme (Charte de la langue française, Contrat 10.03);
 * l'anglais est offert à qui le choisit. Les libellés de chaque langue viennent du serveur
 * (`i18n/interface_<langue>.properties`, surchargés par l'établissement), avec repli sur le français.
 */

export type CodeDeLangue = 'fr' | 'en';

export const FRANCAIS: CodeDeLangue = 'fr';

/** Une langue offerte, nommée dans sa propre langue : c'est ainsi qu'on la reconnaît (WCAG 3.1.2). */
export interface LangueOfferte {
  readonly code: CodeDeLangue;
  readonly nom: string;
}

export const LANGUES_OFFERTES: readonly LangueOfferte[] = [
  { code: 'fr', nom: 'Français' },
  { code: 'en', nom: 'English' },
];

/** Où le choix est retenu, d'une connexion à l'autre, dans ce navigateur. */
const PREFERENCE = 'telesoin.langue';

/** La langue retenue dans ce navigateur, le français à défaut — ou si le stockage est refusé. */
export function languePreferee(): CodeDeLangue {
  try {
    const retenue = localStorage.getItem(PREFERENCE);
    return LANGUES_OFFERTES.find((langue) => langue.code === retenue)?.code ?? FRANCAIS;
  } catch {
    return FRANCAIS;
  }
}

export function memoriserLaLangue(langue: CodeDeLangue): void {
  try {
    localStorage.setItem(PREFERENCE, langue);
  } catch {
    // Navigation privée ou stockage refusé : le choix vaut pour cette session seulement.
  }
}

/** L'autre langue offerte : celle que propose le sélecteur. */
export function autreLangue(langue: CodeDeLangue): LangueOfferte {
  return LANGUES_OFFERTES.find((offerte) => offerte.code !== langue) ?? LANGUES_OFFERTES[0];
}

/**
 * Écrans dont chaque texte visible passe par une clé, par adresse, avec le fichier de leur gabarit
 * (relatif à `src/app`).
 *
 * <p>Sur ces écrans, le contenu principal annonce la langue servie; sur les autres, il annonce le
 * français, qu'il affiche encore (WCAG 3.1.1 et 3.1.2) : la coquille traduite n'y fait pas mentir le
 * contenu. `outils/verifier-libelles.mjs` refuse qu'un fichier listé ici garde un texte en dur.
 */
export const ECRANS_TRADUITS: ReadonlyMap<string, string> = new Map([
  ['/accueil', 'fonctionnalites/accueil/accueil.ts'],
  ['/demandes', 'fonctionnalites/demandes/demandes.ts'],
  ['/formats-de-factures', 'fonctionnalites/facturation/formats-de-factures.ts'],
  ['/portail-partenaire', 'fonctionnalites/partenaires/portail-partenaire.ts'],
  ['/services-rendus', 'fonctionnalites/services-rendus/services-rendus.ts'],
]);

/** La langue du contenu principal à cette adresse, la langue servie étant celle-ci. */
export function langueDuContenu(chemin: string, servie: CodeDeLangue): CodeDeLangue {
  const adresse = chemin.split(/[?#]/)[0] ?? '';
  return ECRANS_TRADUITS.has(adresse) ? servie : FRANCAIS;
}
