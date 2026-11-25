/**
 * Libellés de `suivi-clinique.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SUIVI_CLINIQUE = {
  'ecran.suivi-clinique.interventions-realisees': 'Interventions réalisées',
  'ecran.suivi-clinique.interventions': 'Interventions',
  'ecran.suivi-clinique.note-s-min-consignees': '{{total}} note(s) · {{minutesCumulees}} min consignées',
  'ecran.suivi-clinique.ce-qui-se-passe-entre-les-alertes-appels':
    "Ce qui se passe entre les alertes — appels, enseignement, dépannage — est invisible s'il n'est pas consigné, et un pilote qui ne mesure pas sa charge conclura qu'elle est nulle.",
  'ecran.suivi-clinique.votre-habilitation-vous-permet-de-lire-ces':
    "Votre habilitation vous permet de lire ces interventions, non d'en consigner. La documentation des actes cliniques revient à l'équipe intervenante.",
  'ecran.suivi-clinique.aucune-intervention-consignee-pour-cet-usager':
    'Aucune intervention consignée pour cet usager.',
  'ecran.suivi-clinique.min': '{{realiseeA}} · {{dureeMinutes}} min · {{auteur}}',
  'ecran.suivi-clinique.note-tardive': 'Note tardive',
  'ecran.suivi-clinique.consignee-le-soit-apres-l-intervention':
    'Consignée le {{consigneeA}}, soit {{delai}} après l’intervention.',
  'ecran.suivi-clinique.rectifie-une-note-anterieure-qui-demeure':
    'Rectifie une note antérieure, qui demeure lisible.',
  'ecran.suivi-clinique.motif': 'Motif : {{motifRectification}}',
  'ecran.suivi-clinique.motif-non-consigne-anterieur': 'Motif : non consigné (antérieur)',
  'ecran.suivi-clinique.addenda-de-la-note': 'Addenda de la note',
  'ecran.suivi-clinique.addenda': 'Addenda du {{consigneA}} · {{auteur}}',
  'ecran.suivi-clinique.signature-de-l-addenda': 'Signature de l’addenda du {{consigneA}}',
  'ecran.suivi-clinique.signature': 'Signature',
  'ecran.suivi-clinique.signature-de-la-note': 'Signature de la note du {{consigneeA}}',
  'ecran.suivi-clinique.rectifier': 'Rectifier',
  'ecran.suivi-clinique.cette-note': 'cette note',
  'ecran.suivi-clinique.ajouter-un-addenda': 'Ajouter un addenda',
  'ecran.suivi-clinique.a-cette-note': 'à cette note',
  'ecran.suivi-clinique.rectifier-la-note': 'Rectifier la note',
  'ecran.suivi-clinique.note-d-origine-qui-demeure-lisible':
    'Note d’origine, qui demeure lisible et inchangée : « {{resume}} »',
  'ecran.suivi-clinique.texte-rectifie': 'Texte rectifié',
  'ecran.suivi-clinique.motif-de-la-rectification-obligatoire': 'Motif de la rectification (obligatoire)',
  'ecran.suivi-clinique.motif-de-la-rectification-facultatif': 'Motif de la rectification (facultatif)',
  'ecran.suivi-clinique.le-motif-est-consigne-avec-la-note':
    'Le motif est consigné avec la note rectificative, son auteur, sa date et son heure; l’établissement décide, type par type, s’il est exigé. Le texte doit différer de celui de la note d’origine.',
  'ecran.suivi-clinique.note-completee-qui-reste-inchangee':
    'Note complétée, qui reste inchangée : « {{resume}} »',
  'ecran.suivi-clinique.texte-de-l-addenda': 'Texte de l’addenda',
  'ecran.suivi-clinique.l-addenda-s-affiche-sous-la-note':
    'L’addenda s’affiche sous la note, avec son auteur, sa date et son heure. Pour corriger une erreur, rectifiez plutôt la note.',
  'ecran.suivi-clinique.ajouter-l-addenda': 'Ajouter l’addenda',
  'ecran.suivi-clinique.contenu-educatif': 'Contenu éducatif',
  'ecran.suivi-clinique.contenu-educatif-remis': 'Contenu éducatif remis',
  'ecran.suivi-clinique.vos-fiches': 'Vos fiches',
  'ecran.suivi-clinique.non-lue': '{{fichesNonLues}} non lue(s)',
  'ecran.suivi-clinique.fiche-a-remettre': 'Fiche à remettre',
  'ecran.suivi-clinique.remettre': 'Remettre',
  'ecran.suivi-clinique.aucune-fiche-remise-a-cet-usager': 'Aucune fiche remise à cet usager.',
  'ecran.suivi-clinique.aucune-fiche-ne-vous-a-ete-remise': 'Aucune fiche ne vous a été remise pour l’instant.',
  'ecran.suivi-clinique.version-remise': 'Version {{numeroVersion}} · remise le {{remiseA}}',
  'ecran.suivi-clinique.lue': '· lue le {{lueA}}',
  'ecran.suivi-clinique.replier': 'Replier',
  'ecran.suivi-clinique.lire-la-fiche': 'Lire la fiche',
  'ecran.suivi-clinique.j-ai-lu': "J'ai lu",
  'ecran.suivi-clinique.la-fiche': 'la fiche {{remise}}',
  'ecran.suivi-clinique.jours': '{{floor}} jours',
  'ecran.suivi-clinique.min-2': '{{minutes}} min',
} as const;
