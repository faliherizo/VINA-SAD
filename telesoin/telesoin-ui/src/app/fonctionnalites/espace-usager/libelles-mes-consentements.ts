/**
 * Libellés de `mes-consentements.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_MES_CONSENTEMENTS = {
  'ecran.mes-consentements.titre': 'Mes consentements',
  'ecran.mes-consentements.explication':
    "Pour chaque usage de vos renseignements, vous pouvez accepter, refuser, ou retirer un accord déjà donné. Votre choix prend effet tout de suite et reste inscrit à votre dossier, avec sa date. Vous pouvez en parler d'abord avec votre équipe de soins.",
  'ecran.mes-consentements.etat-accorde': 'Vous avez accepté',
  'ecran.mes-consentements.etat-refuse': 'Vous avez refusé',
  'ecran.mes-consentements.etat-revoque': 'Vous avez retiré votre accord',
  'ecran.mes-consentements.etat-non-declare': 'Vous ne vous êtes pas prononcé',
  'ecran.mes-consentements.depuis': 'depuis le {{date}}',
  'ecran.mes-consentements.j-accepte': "J'accepte",
  'ecran.mes-consentements.je-refuse': 'Je refuse',
  'ecran.mes-consentements.je-retire-mon-accord': 'Je retire mon accord',
  'ecran.mes-consentements.choix-pour': '{{action}} : {{finalite}}',
  'ecran.mes-consentements.choix-inscrit': 'Votre choix est inscrit à votre dossier.',
  'ecran.mes-consentements.indisponible': "Vos consentements ne peuvent pas être affichés pour le moment.",
  'ecran.mes-consentements.aucune-finalite': "Votre établissement ne vous demande aucun consentement pour l'instant.",
} as const;
