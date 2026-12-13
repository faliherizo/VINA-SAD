/**
 * Libellés de `doublons-d-usagers.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_DOUBLONS_D_USAGERS = {
  'ecran.doublons-d-usagers.doublons-d-usagers': "Doublons d'usagers",
  'ecran.doublons-d-usagers.une-fusion-designe-le-dossier-conserve':
    "Une fusion désigne le dossier conservé et celui qui y est versé; elle n'efface ni ne déplace rien, et s'annule.",
  'ecran.doublons-d-usagers.afficher-aussi-les-doublons-deja-decides': 'Afficher aussi les doublons déjà décidés',
  'ecran.doublons-d-usagers.aucun-doublon-a-decider': 'Aucun doublon à décider.',
  'ecran.doublons-d-usagers.et': '{{conserve}} et {{verse}}',
  'ecran.doublons-d-usagers.le': '{{libelleOrigine}}, le {{signaleLe}} — {{libelleEtat}}.',
  'ecran.doublons-d-usagers.dossier-conserve': 'Dossier conservé',
  'ecran.doublons-d-usagers.nam-ne-e': '{{conserve}}, NAM {{nam}}, né(e) le {{dateDeNaissance}}',
  'ecran.doublons-d-usagers.dossier-verse': 'Dossier versé',
  'ecran.doublons-d-usagers.nam-ne-e-2': '{{verse}}, NAM {{nam}}, né(e) le {{dateDeNaissance}}',
  'ecran.doublons-d-usagers.decisions-sur-ce-doublon': 'Décisions sur ce doublon',
  'ecran.doublons-d-usagers.par': '{{decision}} par {{par}} le {{le}} — {{motif}}',
  'ecran.doublons-d-usagers.motif-de-la-decision': 'Motif de la décision',
  'ecran.doublons-d-usagers.fusionner': 'Fusionner',
  'ecran.doublons-d-usagers.ecarter-deux-personnes': 'Écarter : deux personnes',
  'ecran.doublons-d-usagers.annuler-la-fusion': 'Annuler la fusion',
  'ecran.doublons-d-usagers.chargement-des-doublons': 'Chargement des doublons…',
  'ecran.doublons-d-usagers.doublon-decide': 'Doublon décidé',
  'ecran.doublons-d-usagers.acces-de-la-personne': 'Accès de la personne',
  'ecran.doublons-d-usagers.effet-aucun': 'Aucun compte du portail touché.',
  'ecran.doublons-d-usagers.effet-redirige': 'Le compte du dossier versé ouvre désormais le dossier conservé.',
  'ecran.doublons-d-usagers.effet-suspendu':
    'Le compte du dossier versé est suspendu; celui du dossier conservé demeure, et son titulaire en est avisé.',
  'ecran.doublons-d-usagers.effet-retabli': "Comptes rétablis tels qu'avant la fusion.",
  'ecran.doublons-d-usagers.consentements-reportes':
    'Consentements aux proches reportés au dossier conservé : {{nombre}}.',
} as const;
