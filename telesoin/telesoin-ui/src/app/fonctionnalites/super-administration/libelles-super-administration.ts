/**
 * Libellés de `super-administration.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SUPER_ADMINISTRATION = {
  'ecran.super-administration.titre': 'Super-administration de l’établissement',
  'ecran.super-administration.precision':
    'Les modules offerts à votre établissement, ses demandes de soutien par priorité et ses comptes.',
  'ecran.super-administration.soutien': 'Demandes de soutien en cours',
  'ecran.super-administration.soutien-precision':
    'Priorité attribuée par le soutien de la plateforme, qui fait foi; une demande fermée n’est plus comptée.',
  'ecran.super-administration.priorite': 'Priorité {{priorite}}',
  'ecran.super-administration.a-qualifier': 'À qualifier',
  'ecran.super-administration.nombre': '{{nombre}} en cours',
  'ecran.super-administration.ouvrir-les-demandes': 'Ouvrir ou suivre une demande de soutien',
  'ecran.super-administration.modules': 'Modules de l’établissement',
  'ecran.super-administration.modules-precision':
    'Un module désactivé disparaît pour tout le personnel; ses données sont conservées et reviennent à sa réactivation.',
  'ecran.super-administration.liste-des-modules': 'Modules et leur état',
  'ecran.super-administration.socle': 'Socle, toujours actif',
  'ecran.super-administration.actif': 'Actif',
  'ecran.super-administration.inactif': 'Inactif',
  'ecran.super-administration.requiert': 'Requiert : {{libelles}}',
  'ecran.super-administration.activer': 'Activer',
  'ecran.super-administration.desactiver': 'Désactiver',
  'ecran.super-administration.desactiver-un-module': 'Désactiver un module',
  'ecran.super-administration.confirmer-la-desactivation':
    '« {{libelle}} » ne sera plus offert à votre établissement dès aujourd’hui. Aucune donnée n’est supprimée.',
  'ecran.super-administration.annuler': 'Annuler',
  'ecran.super-administration.module-active': '« {{libelle}} » est activé.',
  'ecran.super-administration.module-desactive': '« {{libelle}} » est désactivé.',
  'ecran.super-administration.modules-mis-a-jour': 'Modules mis à jour',
  'ecran.super-administration.comptes': 'Comptes de l’établissement',
  'ecran.super-administration.comptes-actifs': '{{actifs}} comptes actifs sur {{total}}',
  'ecran.super-administration.comptes-verrouilles': '{{nombre}} verrouillés',
  'ecran.super-administration.gerer-les-comptes': 'Gérer les comptes',
  'ecran.super-administration.indisponible': 'Indisponible pour le moment.',
} as const;
