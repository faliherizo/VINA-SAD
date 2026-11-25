/**
 * Libellés de `formulaire-dynamique.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_FORMULAIRE_DYNAMIQUE = {
  'ecran.formulaire-dynamique.reponse-attendue': 'Réponse attendue pour :',
  'ecran.formulaire-dynamique.ligne': '{{section}} — ligne {{rang}}',
  'ecran.formulaire-dynamique.retirer-la-ligne': 'Retirer la ligne {{rang}}',
  'ecran.formulaire-dynamique.ajouter-une-ligne': 'Ajouter une ligne — {{section}}',
  'ecran.formulaire-dynamique.enregistrer-la-fiche': 'Enregistrer la fiche',
  'ecran.formulaire-dynamique.non-calculable-pour-l-instant': 'Non calculable pour l’instant',
  'ecran.formulaire-dynamique.obligatoire': ' (obligatoire)',
  'ecran.formulaire-dynamique.prerempli-depuis-donnee':
    'Prérempli depuis : {{origine}}, donnée du {{dateDeLaDonnee}}.',
  'ecran.formulaire-dynamique.oui': 'Oui',
  'ecran.formulaire-dynamique.non': 'Non',
  'ecran.formulaire-dynamique.ligne-2': '{{libelle}} (ligne {{rang}})',
} as const;
