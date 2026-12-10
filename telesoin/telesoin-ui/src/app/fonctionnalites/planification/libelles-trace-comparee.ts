/**
 * Libellés de `trace-comparee.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_TRACE_COMPAREE = {
  'ecran.trace-comparee.trace-de-la-route': 'Tracé de la route de {{intervenant}}',
  'ecran.trace-comparee.trait-plein-route-planifiee': 'Trait plein : route planifiée',
  'ecran.trace-comparee.pointilles-route-executee': 'Pointillés : route exécutée',
  'ecran.trace-comparee.aucune-position-pendant-la-tournee':
    'Aucune position relevée pendant la tournée de {{intervenant}} : seule la route planifiée est dessinée.',
  'ecran.trace-comparee.positions-relevees-de-a':
    '{{positions}} position(s) relevée(s) pendant la tournée de {{intervenant}}, de {{premiere}} à {{derniere}}.',
} as const;
