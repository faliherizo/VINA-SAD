/**
 * Libellés de `service-plan-remis.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_SERVICE_PLAN_REMIS = {
  'ecran.service-plan-remis.la-remise-a-echoue':
    "Le plan n'a pas pu être produit. Réessayez; si l'échec persiste, signalez-le au soutien.",
  'ecran.service-plan-remis.service-injoignable':
    'Le service est injoignable. Vérifiez votre connexion, puis réessayez.',
  'ecran.service-plan-remis.permission':
    "Vous n'avez pas la permission de lire ce plan, ou cet usager n'est pas suivi par vos équipes.",
  'ecran.service-plan-remis.introuvable':
    "Ce plan, ou cette version, est introuvable pour cet usager.",
} as const;
