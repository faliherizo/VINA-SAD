/**
 * Libellés de `route-executee.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ROUTE_EXECUTEE = {
  'ecran.route-executee.route-executee': 'Route exécutée',
  'ecran.route-executee.compare-chaque-etape-du-plan-a-la-visite':
    'Compare chaque étape du plan à la visite réellement faite (début du service rendu confirmé). Un écart hors tolérance, une visite non constatée ou faite dans un autre ordre se motive.',
  'ecran.route-executee.comparer-au-realise': 'Comparer au réalisé',
  'ecran.route-executee.version-du-plan-tolerance-de-minutes-ecart':
    'Version {{version}} du plan — tolérance de {{toleranceMinutes}} minutes; {{nonJustifies}} écart(s) à motiver.',
  'ecran.route-executee.route-executee-2': 'Route exécutée de {{intervenant}}',
  'ecran.route-executee.rang-prevu': 'Rang prévu',
  'ecran.route-executee.lieu': 'Lieu',
  'ecran.route-executee.arrivee-prevue': 'Arrivée prévue',
  'ecran.route-executee.arrivee-reelle': 'Arrivée réelle',
  'ecran.route-executee.ecart': 'Écart',
  'ecran.route-executee.constat': 'Constat',
  'ecran.route-executee.motif-de-l-ecart': "Motif de l'écart",
  'ecran.route-executee.lieu-inconnu': 'Lieu inconnu',
  'ecran.route-executee.faite-au-rang-hors-sequence': '; faite au rang {{rangReel}}, hors séquence',
  'ecran.route-executee.a-motiver': 'À motiver',
  'ecran.route-executee.aucun-ecart': 'Aucun écart',
  'ecran.route-executee.visite': 'Visite',
  'ecran.route-executee.choisir-une-visite': 'Choisir une visite',
  'ecran.route-executee.rang': '{{intervenant}}, rang {{rangPrevu}} — {{lieu}}',
  'ecran.route-executee.choisir-un-motif': 'Choisir un motif',
  'ecran.route-executee.precision-sur-l-ecart-facultative': "Précision sur l'écart (facultative)",
  'ecran.route-executee.motiver-l-ecart': 'Motiver l’écart',
  'ecran.route-executee.min': '+{{minutes}} min',
  'ecran.route-executee.min-2': '{{minutes}} min',
  'ecran.route-executee.le-motif-de-l-ecart-est-consigne': 'Le motif de l’écart est consigné.',
  'ecran.route-executee.trace-non-recueillie':
    "Le tracé de la route exécutée n'est pas recueilli : l'établissement ne l'a pas activé (réglage « Recueillir le tracé de la route exécutée » du module terrain). Seules les heures et l'ordre réels se comparent au plan.",
} as const;
