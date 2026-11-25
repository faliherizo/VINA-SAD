/**
 * Libellés de `signatures.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SIGNATURES = {
  'ecran.signatures.documents-a-cosigner-ou-a-approuver': 'Documents à cosigner ou à approuver',
  'ecran.signatures.les-plans-et-les-fiches-signes-par-leur-auteur':
    'Les plans et les fiches signés par leur auteur dont la cosignature ou l’approbation revient à un rôle que vous tenez. Chaque décision demande de confirmer votre identité.',
  'ecran.signatures.a-decider': 'À décider',
  'ecran.signatures.actualiser': 'Actualiser',
  'ecran.signatures.usager': '{{libelleDuType}} · usager : {{nomDeLUsager}}',
  'ecran.signatures.signe-par-le-role-exige': 'Signé par {{auteur}} le {{signeLeLocal}} · rôle exigé : {{role}}',
  'ecran.signatures.ouvrir': 'Ouvrir {{item}} ({{nomDeLUsager}})',
  'ecran.signatures.fermer': 'Fermer',
  'ecran.signatures.ouvrir-2': 'Ouvrir',
  'ecran.signatures.rien-a-cosigner-ni-a-approuver': 'Rien à cosigner ni à approuver.',
  'ecran.signatures.attendue': '{{etape}} attendue',
} as const;
