/**
 * Libellés de `dossier-usager.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_DOSSIER_USAGER = {
  'ecran.dossier-usager.fil-d-ariane': "Fil d'Ariane",
  'ecran.dossier-usager.tableau-de-bord': 'Tableau de bord',
  'ecran.dossier-usager.accueil': 'Accueil',
  'ecran.dossier-usager.dossier-de-l-usager': "Dossier de l'usager",
  'ecran.dossier-usager.dossier-de-telesuivi': 'Dossier de télésuivi',
  'ecran.dossier-usager.acces-refuse': 'Accès refusé',
  'ecran.dossier-usager.revenir-a-l-accueil': "Revenir à l'accueil",
  'ecran.dossier-usager.dossier-introuvable': 'Dossier introuvable',
  'ecran.dossier-usager.aucun-episode-de-suivi-ouvert-pour-cet-usager':
    'Aucun épisode de suivi ouvert pour cet usager dans votre établissement.',
  'ecran.dossier-usager.revenir-au-tableau-de-bord': 'Revenir au tableau de bord',
  'ecran.dossier-usager.protocole': 'Protocole',
  'ecran.dossier-usager.actif-depuis': '· {{etatSuivi}} · actif depuis le {{activeA}}',
  'ecran.dossier-usager.ouvrir-le-dossier-de-sante': 'Ouvrir le dossier de santé',
  'ecran.dossier-usager.ouvrir-la-fiche-de-l-usager': "Ouvrir la fiche de l'usager",
  'ecran.dossier-usager.jours-de-suivi': 'Jours de suivi',
  'ecran.dossier-usager.taux-de-transmission': 'Taux de transmission',
  'ecran.dossier-usager.des-mesures-attendues': 'des mesures attendues',
  'ecran.dossier-usager.version-des-seuils': 'Version des seuils',
  'ecran.dossier-usager.parametrage-en-vigueur': 'paramétrage en vigueur',
  'ecran.dossier-usager.alertes-recentes': 'Alertes récentes',
  'ecran.dossier-usager.adhesion-aux-mesures-attendues': 'Adhésion aux mesures attendues',
  'ecran.dossier-usager.occurrences-echues': '{{attendues}} occurrences échues',
  'ecran.dossier-usager.aucune-occurrence-echue-le-suivi-vient':
    'Aucune occurrence échue : le suivi vient de commencer.',
  'ecran.dossier-usager.transmises-a-temps': 'transmises à temps',
  'ecran.dossier-usager.prises-mais-non-transmises': 'prises mais non transmises',
  'ecran.dossier-usager.barriere-de-connectivite': '— barrière de connectivité',
  'ecran.dossier-usager.non-prises': 'non prises',
  'ecran.dossier-usager.adhesion-de-l-usager': "— adhésion de l'usager",
  'ecran.dossier-usager.tendances': 'Tendances',
  'ecran.dossier-usager.bande-verte-seuils-de-l-usager': "bande verte : seuils de l'usager",
  'ecran.dossier-usager.aucune-mesure-enregistree-pour-cet-usager': 'Aucune mesure enregistrée pour cet usager.',
  'ecran.dossier-usager.aucune-alerte-pour-cet-usager': 'Aucune alerte pour cet usager.',
  'ecran.dossier-usager.mesures-transmises-a-temps-prises-mais-non':
    '{{satisfaites}} mesures transmises à temps, {{prisesNonTransmises}} prises mais non transmises, {{nonPrises}} non prises, sur {{attendues}} attendues.',
} as const;
