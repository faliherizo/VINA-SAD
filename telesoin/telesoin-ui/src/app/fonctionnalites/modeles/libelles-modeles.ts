/**
 * Libellés de `modeles.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_MODELES = {
  'ecran.modeles.modeles-de-parametrage': 'Modèles de paramétrage',
  'ecran.modeles.capturez-le-parametrage-d-un-etablissement':
    "Capturez le paramétrage d'un établissement pilote — listes de valeurs, rôles, paramètres, formulaires publiés, cycles de vie configurés — puis appliquez-le aux suivants. Une application ajoute ce qui manque et ne défait rien, sauf alignement.",
  'ecran.modeles.les-formulaires-arrivent': 'Les formulaires arrivent en',
  'ecran.modeles.brouillon': 'brouillon',
  'ecran.modeles.leur-publication-reste-au-pilotage-clinique':
    ": leur publication reste au pilotage clinique de l'établissement, qui confirme aussi son propre droit d'usage d'un instrument sous licence. Les cycles de vie sont publiés, après validation, si l'établissement n'a pas déjà configuré le sien.",
  'ecran.modeles.capturer-un-modele': 'Capturer un modèle',
  'ecran.modeles.code': 'Code',
  'ecran.modeles.minuscules-chiffres-et-tirets-par-exemple':
    'Minuscules, chiffres et tirets, par exemple « est-du-quebec ».',
  'ecran.modeles.libelle': 'Libellé',
  'ecran.modeles.depuis-l-etablissement': "Depuis l'établissement",
  'ecran.modeles.capturer': 'Capturer',
  'ecran.modeles.modeles': 'Modèles',
  'ecran.modeles.valeur-s-role-s-parametre-s-formulaire-s-cycle':
    '{{valeurs}} valeur(s), {{roles}} rôle(s), {{parametres}} paramètre(s), {{formulaires}} formulaire(s), {{cycles}} cycle(s) de vie — capturé par {{capturePar}} le {{captureA}}.',
  'ecran.modeles.appliquer': 'Appliquer à',
  'ecran.modeles.aligner-ce-qui-existe-deja-sur-le-modele': 'Aligner ce qui existe déjà sur le modèle',
  'ecran.modeles.appliquer-2': 'Appliquer',
  'ecran.modeles.aucun-modele-capturez-le-parametrage':
    "Aucun modèle. Capturez le paramétrage d'un établissement pilote.",
  'ecran.modeles.rapports-precedents': 'Rapports précédents',
  'ecran.modeles.afficher-ceux': 'Afficher ceux de {{cible}}',
  'ecran.modeles.aligne': ' (aligné)',
  'ecran.modeles.aucun-modele-applique': 'Aucun modèle appliqué à {{cible}}.',
  'ecran.modeles.rapport-d-application': "Rapport d'application — {{modele}}",
  'ecran.modeles.elements-du-modele-et-ce-qu-il-en-est-advenu': "Éléments du modèle et ce qu'il en est advenu",
  'ecran.modeles.element': 'Élément',
  'ecran.modeles.nature': 'Nature',
  'ecran.modeles.issue': 'Issue',
  'ecran.modeles.motif': 'Motif',
  'ecran.modeles.ajoute-s-aligne-s-deja-present-s-refuse':
    '{{compte}} ajouté(s), {{compte2}} aligné(s), {{compte3}} déjà présent(s), {{compte4}} refusé(s).',
  'ecran.modeles.modele-capture': 'Modèle capturé',
  'ecran.modeles.reprend-le-parametrage': '« {{libelle}} » reprend le paramétrage de {{source}}.',
  'ecran.modeles.modele-applique': 'Modèle appliqué',
  'ecran.modeles.ajoute': 'Ajouté',
  'ecran.modeles.deja-present': 'Déjà présent',
  'ecran.modeles.aligne-2': 'Aligné',
  'ecran.modeles.refuse': 'Refusé',
} as const;
