/**
 * Libellés de la vérification d'une signature (critère 4.8, ADR-0093), par clé du fichier de référence
 * `i18n/interface_fr.properties` : chacun peut être renommé par l'établissement (ADR-0087). La valeur ici est la
 * valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_DE_LA_VERIFICATION = {
  'signature.verification.bouton': 'Vérifier la signature',
  'signature.verification.titre': 'Vérification de la signature',
  'signature.verification.en-cours': 'Vérification de la signature en cours…',
  'signature.verification.integre': 'Contenu intact : l’empreinte recalculée est celle qui a été signée.',
  'signature.verification.modifie':
    'Contenu modifié : l’empreinte recalculée diffère de celle qui a été signée; la signature ne le couvre plus.',
  'signature.verification.empreinte': 'Empreinte recalculée : {{empreinte}}',
  'signature.verification.sceau-valide': '{{etape}} par {{nom}} — sceau valide ({{fournisseur}}), apposé le {{le}}',
  'signature.verification.sceau-invalide':
    '{{etape}} par {{nom}} — sceau invalide ({{fournisseur}}) : il ne couvre pas ce contenu',
  'signature.verification.sans-sceau':
    '{{etape}} par {{nom}} — aucun sceau électronique : acte consigné avant leur mise en place',
  'signature.verification.horodatage': 'horodaté par une autorité tierce le {{horodatage}}',
  'signature.verification.certificat': 'certificat : {{signataire}}',
  'signature.verification.niveau': 'niveau {{niveau}}',
  'signature.verification.fournisseur.interne': 'signature authentifiée de Télésoin',
  'signature.verification.fournisseur.vinasign': 'VinaSign',
  'signature.verification.fournisseur.vinasign-time': 'signature de Télésoin, horodatée par VinaSign Time',
  'signature.verification.indisponible':
    'La vérification n’a pas abouti : le service de signature ne répond pas. Réessayez dans un moment.',
  'signature.verification.annonce-valide': 'Signature vérifiée : contenu intact.',
  'signature.verification.annonce-invalide': 'Signature vérifiée : le contenu a changé depuis la signature.',
} as const;

export type CleDeLaVerification = keyof typeof LIBELLES_DE_LA_VERIFICATION;

/** Le fournisseur d'un sceau en clair; un code inconnu reste tel quel, plutôt que de taire qui a scellé. */
export function fournisseurEnClair(code: string, traduire: (cle: CleDeLaVerification) => string): string {
  const cle = `signature.verification.fournisseur.${code}`;
  return cle in LIBELLES_DE_LA_VERIFICATION ? traduire(cle as CleDeLaVerification) : code;
}
