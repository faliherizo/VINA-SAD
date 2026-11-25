/**
 * Libellés de `service-protocoles.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_PROTOCOLES = {
  'ecran.service-protocoles.protocole-cree': 'Protocole {{code}} créé.',
  'ecran.service-protocoles.aucun-usager-n-est-concerne-tant-qu-il':
    "Aucun usager n'est concerné tant qu'il n'est pas publié.",
  'ecran.service-protocoles.brouillon-enregistre': 'Brouillon enregistré.',
  'ecran.service-protocoles.les-usagers-suivis-ne-sont-pas-affectes-seule':
    'Les usagers suivis ne sont pas affectés : seule la publication les concerne.',
  'ecran.service-protocoles.protocole-publie': 'Protocole {{code}} publié.',
  'ecran.service-protocoles.les-suivis-ouverts-conservent-leur-version':
    'Les suivis ouverts conservent leur version : le changement ne les rattrape pas en cours de route.',
} as const;
