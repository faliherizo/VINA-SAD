/**
 * Libellés de la vue « Avis » de la page Messages (`avis-reunis.ts`; US-580, maquette E16 ⑤), par clé du fichier de
 * référence `i18n/interface_fr.properties` (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant
 * que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_AVIS_REUNIS = {
  'ecran.avis-reunis.titre': 'Avis à traiter',
  'ecran.avis-reunis.rappel':
    'Courriel et texto n’envoient qu’une invitation neutre, sans renseignement clinique : les messages et les avis se lisent ici.',
  'ecran.avis-reunis.lecture': 'Lecture des avis…',
  'ecran.avis-reunis.aucun': 'Rien à traiter.',
  'ecran.avis-reunis.resume': '{{nombre}} avis, dont {{actions}} demandant un geste.',
  'ecran.avis-reunis.liste': 'Avis',
  'ecran.avis-reunis.en-panne': 'Certains avis n’ont pu être lus : {{sources}}. Les autres sont affichés.',
  'ecran.avis-reunis.reessayer': 'Relire les avis',
  'ecran.avis-reunis.action-requise': 'Action requise',
  'ecran.avis-reunis.information': 'Information',
  'ecran.avis-reunis.etat-et-date': '{{etat}} · {{quand}}',
  'ecran.avis-reunis.jour-et-heure': '{{jour}} à {{heures}} h {{minutes}}',
  'ecran.avis-reunis.nature.changement': 'Changement de situation à trancher',
  'ecran.avis-reunis.nature.correction': 'Correction de service rendu à approuver',
  'ecran.avis-reunis.nature.affectation': 'Affectation changée',
  'ecran.avis-reunis.nature.taches': 'Tâches en retard',
  'ecran.avis-reunis.nature.portail': 'Avis du portail partenaire',
  'ecran.avis-reunis.nature.notification': 'Notification',
  'ecran.avis-reunis.objet-et-debut': '{{objet}}, le {{quand}}',
  'ecran.avis-reunis.objet-taches': '{{nombre}} tâche(s) en retard dans votre file.',
  'ecran.avis-reunis.geste.changement': 'Trancher',
  'ecran.avis-reunis.geste.correction': 'Décider',
  'ecran.avis-reunis.geste.affectation': 'J’en prends connaissance',
  'ecran.avis-reunis.geste.taches': 'Ouvrir les tâches',
  'ecran.avis-reunis.geste.portail': 'Ouvrir dans le portail',
  'ecran.avis-reunis.geste.notification': 'Ouvrir',
  'ecran.avis-reunis.nom-du-geste': '{{geste}} : {{nature}}, {{objet}}',
  'ecran.avis-reunis.source.affectations': 'avis d’affectation',
  'ecran.avis-reunis.source.changements': 'changements de situation',
  'ecran.avis-reunis.source.corrections': 'corrections à approuver',
  'ecran.avis-reunis.source.taches': 'tâches',
  'ecran.avis-reunis.source.portail': 'avis du portail',
  'ecran.avis-reunis.pris-en-connaissance': 'Avis pris en connaissance : {{objet}}.',
} as const;
