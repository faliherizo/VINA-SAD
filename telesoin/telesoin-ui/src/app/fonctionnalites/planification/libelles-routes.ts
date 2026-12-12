/**
 * Libellés de `routes.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ROUTES = {
  'ecran.routes.routes-de-l-equipe': "Routes de l'équipe",
  'ecran.routes.chaque-version-du-plan-est-conservee':
    'Chaque version du plan est conservée : une optimisation, une relance après verrouillage ou une réaffectation motivée en ajoute une, sans effacer la précédente.',
  'ecran.routes.equipe-et-jour': 'Équipe et jour',
  'ecran.routes.equipe': 'Équipe',
  'ecran.routes.jour': 'Jour',
  'ecran.routes.motif-de-reaffectation-facultatif': 'Motif de réaffectation (facultatif)',
  'ecran.routes.absence-urgence-ou-imprevu-la-nouvelle-version':
    'Absence, urgence ou imprévu : la nouvelle version le dira.',
  'ecran.routes.lire-le-plan': 'Lire le plan',
  'ecran.routes.relancer-l-optimisation': 'Relancer l’optimisation',
  'ecran.routes.optimiser-les-routes': 'Optimiser les routes',
  'ecran.routes.optimisation-indisponible':
    "Le service cartographique ne répond pas : l'optimisation automatique des routes est indisponible pour le moment. Le plan affiché reste valable; planifiez et assignez les visites à la main dans l'agenda, ou relancez l'optimisation plus tard.",
  'ecran.routes.optimisation-refusee': "L'optimisation n'a pas pu être faite. Vérifiez l'équipe et le jour, puis relancez-la.",
  'ecran.routes.planifier-a-la-main-dans-l-agenda': "Planifier à la main dans l'agenda",
  'ecran.routes.version-par-le-route-s-intervention-s-non':
    'Version {{version}} — {{origine}}, par {{par}} le {{le}}. {{routes}} route(s), {{nonAffectees}} intervention(s) non affectée(s).',
  'ecran.routes.appliquer-le-plan-aux-assignations': 'Appliquer le plan aux assignations',
  'ecran.routes.chaque-intervention-revient-a-l-intervenant':
    "Chaque intervention revient à l'intervenant de sa route; celui qui la tenait en est retiré, et chacun reçoit un avis. Une intervention conjointe, déjà commencée ou annulée reste telle quelle.",
  'ecran.routes.motif-de-la-reaffectation': 'Motif de la réaffectation',
  'ecran.routes.choisir-un-motif': 'Choisir un motif',
  'ecran.routes.precision-facultative': 'Précision (facultative)',
  'ecran.routes.motif-d-acceptation-des-avertissements': "Motif d'acceptation des avertissements",
  'ecran.routes.requis-seulement-si-les-controles':
    "Requis seulement si les contrôles d'assignation lèvent des avertissements.",
  'ecran.routes.appliquer-aux-assignations': 'Appliquer aux assignations',
  'ecran.routes.derogation-possible': 'Un conflit bloque l’application. Vous pouvez y déroger : le motif d’acceptation devient le motif de la dérogation, consignée sur chaque assignation et au journal, à votre nom.',
  'ecran.routes.deroger-et-appliquer': 'Déroger et appliquer',
  'ecran.routes.motif-de-derogation-obligatoire': 'Donnez le motif de la dérogation avant de déroger.',
  'ecran.routes.version-appliquee-intervention-s-reaffectee':
    'Version {{version}} appliquée : {{changements}} intervention(s) réaffectée(s), {{avisEmis}} avis envoyé(s).',
  'ecran.routes.interventions-laissees-telles-quelles': 'Interventions laissées telles quelles',
  'ecran.routes.schema-sans-fond-de-carte-bac-a-sable-carre':
    'Schéma sans fond de carte (bac à sable) : carré, point de départ; cercles numérotés, séquence des visites.',
  'ecran.routes.sequence-de-la-route': 'Séquence de la route de {{intervenant}}',
  'ecran.routes.rang': 'Rang',
  'ecran.routes.lieu': 'Lieu',
  'ecran.routes.arrivee': 'Arrivée',
  'ecran.routes.depart': 'Départ',
  'ecran.routes.trajet': 'Trajet',
  'ecran.routes.distance': 'Distance',
  'ecran.routes.verrou': 'Verrou',
  'ecran.routes.modifier': 'Modifier',
  'ecran.routes.min': '{{trajetMinutes}} min',
  'ecran.routes.km': '{{distanceKm}} km',
  'ecran.routes.verrouiller-la-visite-chez': 'Verrouiller la visite {{rang}} chez',
  'ecran.routes.aucun-verrou': 'Aucun verrou',
  'ecran.routes.monter-la-visite': 'Monter la visite {{rang}} de {{intervenant}}',
  'ecran.routes.monter': 'Monter',
  'ecran.routes.descendre-la-visite': 'Descendre la visite {{rang}} de {{intervenant}}',
  'ecran.routes.descendre': 'Descendre',
  'ecran.routes.deplacer-la-visite-vers': 'Déplacer la visite {{rang}} vers',
  'ecran.routes.deplacer-vers': 'Déplacer vers…',
  'ecran.routes.interventions-non-affectees': 'Interventions non affectées',
  'ecran.routes.toutes-les-interventions-du-jour-ont-une-route':
    'Toutes les interventions du jour ont une route.',
  'ecran.routes.lieu-inconnu': 'Lieu inconnu',
  'ecran.routes.aucun-plan-pour-cette-equipe-ce-jour-la-lancez':
    "Aucun plan pour cette équipe ce jour-là : lancez l'optimisation.",
  'ecran.routes.routes': 'Routes',
  'ecran.routes.version-du-plan': 'Version {{version}} du plan : {{origine}}.',
  'ecran.routes.verrouillee-chez-relancez-l-optimisation':
    "Verrouillée chez {{intervenant}} : relancez l'optimisation.",
  'ecran.routes.verrou-retire-relancez-l-optimisation': "Verrou retiré : relancez l'optimisation.",
  'ecran.routes.plan-applique': 'Plan appliqué',
  'ecran.routes.intervention-s-reaffectee-s-avis-envoye':
    '{{changements}} intervention(s) réaffectée(s), {{avisEmis}} avis envoyé(s).',
  'ecran.routes.trace-reconstitue-le': 'Tracé reconstitué le {{le}}',
  'ecran.routes.reprise-des-traces': 'Reprise des tracés manquants',
  'ecran.routes.reprise-des-traces-explication':
    'Les routes planifiées avant le tracé sont reliées en segments droits. La reprise calcule, par lots, le chemin qu’elles suivent sur le réseau routier, sans rien changer à ce qui a été planifié.',
  'ecran.routes.reprendre-les-traces': 'Reprendre les tracés manquants',
  'ecran.routes.reprise-terminee':
    'Reprise terminée : {{reconstituees}} tracé(s) reconstitué(s), {{sansChemin}} route(s) sans chemin sur le réseau, {{lieuxInconnus}} route(s) dont un lieu n’est pas localisé.',
  'ecran.routes.reprise-a-poursuivre':
    'Lot traité : {{reconstituees}} tracé(s) reconstitué(s), {{sansChemin}} route(s) sans chemin, {{lieuxInconnus}} route(s) dont un lieu n’est pas localisé. D’autres routes attendent : relancez la reprise.',
  'ecran.routes.reprise-moteur-absent':
    'Aucun service d’itinéraires n’est configuré : la reprise n’a rien fait.',
  'ecran.routes.reprise-moteur-en-defaut':
    'Le service d’itinéraires ne répond pas : la reprise s’est arrêtée après {{reconstituees}} tracé(s); elle reprendra où elle s’est arrêtée.',
  'ecran.routes.affichage': 'Afficher le plan ou la route exécutée',
  'ecran.routes.plan': 'Plan',
  'ecran.routes.route-executee': 'Route exécutée',
  'ecran.routes.resume-de-la-route':
    'Route de {{intervenant}} — {{visites}} visite(s), {{distanceKm}} km, trajet {{trajetMinutes}} min',
  'ecran.routes.verrouillee-chez': 'Verrouillée chez {{intervenant}}',
  'ecran.routes.retour': 'Retour',
  'ecran.routes.retour-au-point-de-depart': 'Retour au point de départ',
  'ecran.routes.afficher-la-carte': 'Afficher la carte',
  'ecran.routes.masquer-la-carte': 'Masquer la carte',
  'ecran.routes.nom-de-la-carte':
    "Carte de {{routes}} route(s) de l'équipe {{equipe}}, le {{jour}}; la liste qui précède en donne le détail.",
  'ecran.routes.legende-du-schema': 'Légende de la carte des routes',
  'ecran.routes.legende-de-la-route': 'Route de {{intervenant}} — {{trait}}, {{visites}} visite(s)',
  'ecran.routes.trait.plein': 'trait plein',
  'ecran.routes.trait.tirete': 'trait tireté',
  'ecran.routes.trait.pointille': 'trait pointillé',
  'ecran.routes.trait.tiret-point': 'trait tiret-point',
  'ecran.routes.trait.tirets-courts': 'trait à tirets courts',
} as const;
