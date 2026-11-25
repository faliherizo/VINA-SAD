/**
 * Libellés de `mes-acces.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_MES_ACCES = {
  'ecran.mes-acces.les-personnes-que-j-accompagne': "Les personnes que j'accompagne",
  'ecran.mes-acces.ce-que-chaque-personne-vous-a-autorise-a-voir':
    "Ce que chaque personne vous a autorisé à voir et à faire. Elle peut le retirer à tout moment, et le changement s'applique aussitôt.",
  'ecran.mes-acces.aucun-acces-pour-l-instant': "Aucun accès pour l'instant",
  'ecran.mes-acces.personne-ne-vous-a-encore-autorise-a-consulter':
    "Personne ne vous a encore autorisé à consulter son suivi. C'est l'équipe clinique qui recueille cette autorisation, avec la personne concernée.",
  'ecran.mes-acces.autorise-depuis': '{{libelleLien}} · autorisé depuis le {{consentementDepuis}}',
  'ecran.mes-acces.suivi-en-cours': 'Suivi en cours',
  'ecran.mes-acces.suivi-termine': 'Suivi terminé',
  'ecran.mes-acces.consulter-les-mesures-et-les-taches': 'Consulter les mesures et les tâches',
  'ecran.mes-acces.transmettre-une-mesure-a-sa-place': 'Transmettre une mesure à sa place',
  'ecran.mes-acces.transmettre-une-mesure-non-autorise': 'Transmettre une mesure — non autorisé',
  'ecran.mes-acces.etre-prevenu-de-ce-qui-la-concerne': 'Être prévenu de ce qui la concerne',
  'ecran.mes-acces.etre-prevenu-non-autorise': 'Être prévenu — non autorisé',
  'ecran.mes-acces.ouvrir-son-suivi': 'Ouvrir son suivi',
  'ecran.mes-acces.le-suivi-est-termine-vous-gardez-l-acces':
    "Le suivi est terminé. Vous gardez l'accès à ce qui a été transmis, mais il n'y a plus rien à faire aujourd'hui.",
  'ecran.mes-acces.usager': 'Usager {{slice}}',
} as const;
