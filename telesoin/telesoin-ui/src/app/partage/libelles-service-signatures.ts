/**
 * Libellés de `service-signatures.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_SIGNATURES = {
  'ecran.service-signatures.non-signe': 'Non signé',
  'ecran.service-signatures.a-signer': 'À signer',
  'ecran.service-signatures.signe-cosignature-attendue': 'Signé — cosignature attendue',
  'ecran.service-signatures.signe-approbation-attendue': 'Signé — approbation attendue',
  'ecran.service-signatures.signe': 'Signé',
  'ecran.service-signatures.refuse-a-corriger-par-ajout': 'Refusé — à corriger par ajout',
  'ecran.service-signatures.signature': 'Signature',
  'ecran.service-signatures.cosignature': 'Cosignature',
  'ecran.service-signatures.approbation': 'Approbation',
  'ecran.service-signatures.aucune-regle-la-signature-est-possible-rien':
    'Aucune règle : la signature est possible, rien d’autre n’est attendu.',
  'ecran.service-signatures.signature-de-l-auteur-requise': 'Signature de l’auteur requise',
  'ecran.service-signatures.signature-facultative': 'Signature facultative',
  'ecran.service-signatures.cosignature-par-le-role': 'cosignature par le rôle « {{cosignataire}} »',
  'ecran.service-signatures.approbation-par-le-role': 'approbation par le rôle « {{approbateur}} »',
  'ecran.service-signatures.regle-version': '{{parties}} (règle version {{version}}).',
  'ecran.service-signatures.etape-du-circuit': '{{rang}}. {{nature}} — {{groupe}} ×{{nombre}}',
  'ecran.service-signatures.circuit': 'circuit : {{etapes}}',
} as const;
