/**
 * Libellés de `suivi-des-interfaces.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SUIVI_DES_INTERFACES = {
  'ecran.suivi-des-interfaces.suivi-des-interfaces': 'Suivi des interfaces',
  'ecran.suivi-des-interfaces.messages-hl7-v2-recus-des-systemes-du-reseau':
    "Messages HL7 v2 reçus des systèmes du réseau. Rien n'est perdu sans trace : un message en erreur ou rejeté reste au journal avec sa cause, et se reprend une fois la cause levée.",
  'ecran.suivi-des-interfaces.periode': 'Période',
  'ecran.suivi-des-interfaces.derniers-jours': 'Derniers jours',
  'ecran.suivi-des-interfaces.jour': '{{choix}} jour(s)',
  'ecran.suivi-des-interfaces.actualiser': 'Actualiser',
  'ecran.suivi-des-interfaces.alertes': 'Alertes',
  'ecran.suivi-des-interfaces.aucune-alerte-chaque-flux-recoit-et-traite-ses':
    'Aucune alerte : chaque flux reçoit et traite ses messages.',
  'ecran.suivi-des-interfaces.flux': '{{nature}} — flux {{flux}}',
  'ecran.suivi-des-interfaces.flux-2': 'Flux',
  'ecran.suivi-des-interfaces.du': 'Du {{du}} au {{au}}',
  'ecran.suivi-des-interfaces.sens': 'Sens',
  'ecran.suivi-des-interfaces.sources-ou-emetteur': 'Sources ou émetteur',
  'ecran.suivi-des-interfaces.recus-ou-emis': 'Reçus ou émis',
  'ecran.suivi-des-interfaces.traites': 'Traités',
  'ecran.suivi-des-interfaces.en-erreur': 'En erreur',
  'ecran.suivi-des-interfaces.rejetes': 'Rejetés',
  'ecran.suivi-des-interfaces.doublons': 'Doublons',
  'ecran.suivi-des-interfaces.reprises': 'Reprises',
  'ecran.suivi-des-interfaces.delai-moyen': 'Délai moyen',
  'ecran.suivi-des-interfaces.delai-maximal': 'Délai maximal',
  'ecran.suivi-des-interfaces.dernier-recu': 'Dernier reçu',
  'ecran.suivi-des-interfaces.sortant': 'Sortant',
  'ecran.suivi-des-interfaces.entrant': 'Entrant',
  'ecran.suivi-des-interfaces.aucun': 'Aucun',
  'ecran.suivi-des-interfaces.aucun-flux-n-est-declare-pour-l-etablissement':
    "Aucun flux n'est déclaré pour l'établissement.",
  'ecran.suivi-des-interfaces.messages': 'Messages',
  'ecran.suivi-des-interfaces.tous-les-flux': 'Tous les flux',
  'ecran.suivi-des-interfaces.statut': 'Statut',
  'ecran.suivi-des-interfaces.tous-les-statuts': 'Tous les statuts',
  'ecran.suivi-des-interfaces.afficher-les-messages': 'Afficher les messages',
  'ecran.suivi-des-interfaces.aucun-message-pour-ces-criteres': 'Aucun message pour ces critères.',
  'ecran.suivi-des-interfaces.illisible': 'Illisible',
  'ecran.suivi-des-interfaces.erreur': ', erreur {{codeDErreur}}',
  'ecran.suivi-des-interfaces.n-de-accuse':
    'n° {{identifiantDeMessage}} de {{source}} — {{libelleStatut}} (accusé {{accuse}}{{codeDErreur}})',
  'ecran.suivi-des-interfaces.flux-recu-le-delai-doublon-s-reprise':
    'Flux {{flux}}, reçu le {{recuLe}}, délai {{delai}}; {{doublons}} doublon(s), {{reprises}} reprise(s).',
  'ecran.suivi-des-interfaces.diagnostic': 'Diagnostic',
  'ecran.suivi-des-interfaces.lire-le-contenu': 'Lire le contenu',
  'ecran.suivi-des-interfaces.reprendre': 'Reprendre',
  'ecran.suivi-des-interfaces.traitements-du-message': 'Traitements du message {{identifiantDeMessage}}',
  'ecran.suivi-des-interfaces.accuse': '(accusé {{accuse}}) le {{le}} par {{par}}',
  'ecran.suivi-des-interfaces.segment': ', segment {{segment}}',
  'ecran.suivi-des-interfaces.erreur-2': '— erreur {{codeDErreur}} ({{libelleDErreur}}){{segment}}',
  'ecran.suivi-des-interfaces.chargement-du-suivi-des-interfaces': 'Chargement du suivi des interfaces…',
  'ecran.suivi-des-interfaces.erreurs': 'Erreurs',
  'ecran.suivi-des-interfaces.rejets': 'Rejets',
  'ecran.suivi-des-interfaces.silence': 'Silence',
  'ecran.suivi-des-interfaces.message-repris': 'Message repris',
  'ecran.suivi-des-interfaces.contenu-du-message': 'Contenu du message {{identifiantDeMessage}}',
} as const;
