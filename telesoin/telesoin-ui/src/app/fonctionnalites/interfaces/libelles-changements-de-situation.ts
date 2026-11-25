/**
 * Libellés de `changements-de-situation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CHANGEMENTS_DE_SITUATION = {
  'ecran.changements-de-situation.changements-de-situation': 'Changements de situation',
  'ecran.changements-de-situation.signales-par-les-systemes-sources-autorises':
    "Signalés par les systèmes sources autorisés et rapprochés de l'usager par son identifiant. Une proposition, non une décision : suspendez les services ou écartez l'alerte en disant pourquoi.",
  'ecran.changements-de-situation.afficher-aussi-les-changements-deja-decides':
    'Afficher aussi les changements déjà décidés',
  'ecran.changements-de-situation.aucun-changement-de-situation-a-decider':
    'Aucun changement de situation à décider.',
  'ecran.changements-de-situation.survenu-le-signale':
    'Survenu le {{survenue}}; signalé par {{source}} le {{signaleLe}}.',
  'ecran.changements-de-situation.services-suspendus':
    'Services suspendus par {{decidePar}} le {{decideLe}}{{motif}}.',
  'ecran.changements-de-situation.ecarte': 'Écarté par {{decidePar}} le {{decideLe}}{{motif}}.',
  'ecran.changements-de-situation.motif-de-suspension': 'Motif de suspension',
  'ecran.changements-de-situation.choisir': 'Choisir…',
  'ecran.changements-de-situation.a-compter': 'À compter du',
  'ecran.changements-de-situation.jusqu-au-facultatif': "Jusqu'au (facultatif)",
  'ecran.changements-de-situation.precision': 'Précision',
  'ecran.changements-de-situation.suspendre-les-services': 'Suspendre les services',
  'ecran.changements-de-situation.motif-pour-ecarter': 'Motif pour écarter',
  'ecran.changements-de-situation.ecarter-l-alerte': "Écarter l'alerte",
  'ecran.changements-de-situation.chargement-des-changements-de-situation':
    'Chargement des changements de situation…',
  'ecran.changements-de-situation.services-suspendus-2': 'Services suspendus',
  'ecran.changements-de-situation.annule-par-la-source':
    'Annulé par {{source}} le {{le}}. Aucun service n’est suspendu, levé ni repris d’office : vérifiez la situation, puis prenez acte.',
  'ecran.changements-de-situation.annulation-prise-en-acte':
    'Annulation prise en acte par {{par}} le {{le}} — {{motif}}',
  'ecran.changements-de-situation.motif-de-la-prise-en-acte':
    'Ce que vous concluez de l’annulation',
  'ecran.changements-de-situation.prendre-acte':
    'Prendre acte de l’annulation',
  'ecran.changements-de-situation.annulation-prise-en-acte-titre':
    'Annulation prise en acte',
  'ecran.changements-de-situation.alerte-ecartee': 'Alerte écartée',
} as const;
