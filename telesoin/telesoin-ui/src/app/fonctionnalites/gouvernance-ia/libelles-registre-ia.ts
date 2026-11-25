/**
 * Libellés de `registre-ia.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REGISTRE_IA = {
  'ecran.registre-ia.autorisations-ecrites': 'Autorisations écrites ({{autorisations}})',
  'ecran.registre-ia.au-inclus': 'au {{valideAu}} inclus',
  'ecran.registre-ia.sans-echeance': 'sans échéance',
  'ecran.registre-ia.ecrit-du-valide': 'écrit du {{dateDeLEcrit}} · valide du {{valideDu}} {{valideAu}}',
  'ecran.registre-ia.restreindre-ou-retirer': 'Restreindre ou retirer',
  'ecran.registre-ia.a-nature-et-finalites': 'a) Nature et finalités',
  'ecran.registre-ia.b-donnees-traitees': 'b) Données traitées',
  'ecran.registre-ia.c-securite-gouvernance-et-transparence': 'c) Sécurité, gouvernance et transparence',
  'ecran.registre-ia.d-tiers-impliques': 'd) Tiers impliqués',
  'ecran.registre-ia.e-lieu-d-hebergement-ou-de-traitement': "e) Lieu d'hébergement ou de traitement",
  'ecran.registre-ia.conditions-en-vigueur': 'Conditions en vigueur',
  'ecran.registre-ia.aucune': 'Aucune',
  'ecran.registre-ia.inscrite': 'Inscrite par {{inscritePar}} le {{inscriteA}}',
  'ecran.registre-ia.decisions-de-l-organisme': "Décisions de l'organisme sur {{reference}}",
  'ecran.registre-ia.retrait': 'Retrait',
  'ecran.registre-ia.restriction': 'Restriction',
  'ecran.registre-ia.a-partir': 'à partir du {{effectifDu}} ({{reference}}) : {{texte}}',
  'ecran.registre-ia.saisi': '— saisi par {{saisiePar}} le {{saisieA}}',
  'ecran.registre-ia.aucune-autorisation-inscrite': 'Aucune autorisation inscrite.',
  'ecran.registre-ia.registre-des-usages-et-fiches-10-26-04-c-devis':
    'Registre des usages et fiches (10.26.04 c, Devis 21.1-21.4)',
  'ecran.registre-ia.sources': 'Sources : {{sources}}',
  'ecran.registre-ia.moteur-des-donnees-sortent-du-parc':
    'Moteur : {{moteur}} · des données sortent du parc de l’établissement · module {{module}}',
  'ecran.registre-ia.moteur-aucune-donnee-ne-sort-du-parc-module':
    'Moteur : {{moteur}} · aucune donnée ne sort du parc · module {{module}}',
  'ecran.registre-ia.moteur-retenu-fournisseur-traitement':
    'Moteur retenu : {{signature}} — fournisseur : {{fournisseur}} — traitement : {{lieu}} — {{nature}}',
  'ecran.registre-ia.ne-sert-pas-aujourd-hui': "Ne sert pas aujourd'hui.",
  'ecran.registre-ia.moteur-choisi-retire': 'Moteur choisi retiré.',
  'ecran.registre-ia.la-plateforme-n-offre-plus-le-moteur':
    "La plateforme n'offre plus « {{choixNonOffert}} » : le moteur par défaut sert, sous sa propre signature.",
  'ecran.registre-ia.resultats-produits': 'Résultats produits',
  'ecran.registre-ia.limites-connues': 'Limites connues',
  'ecran.registre-ia.processus-et-decisions-influences': 'Processus et décisions influencés',
  'ecran.registre-ia.supervision-humaine': 'Supervision humaine',
  'ecran.registre-ia.evaluation': 'Évaluation',
  'ecran.registre-ia.moteurs-offerts': 'Moteurs offerts',
  'ecran.registre-ia.choix-de-moteur': 'Choix de moteur — {{usage}}',
  'ecran.registre-ia.a-partir-2': 'à partir du {{effectifDu}} : {{motif}}',
  'ecran.registre-ia.retenu': '— retenu par {{saisiPar}} le {{saisiA}}',
  'ecran.registre-ia.aucun-renseignement-personnel-de-sante-ni':
    'aucun renseignement personnel, de santé ni confidentiel',
  'ecran.registre-ia.renseignements-personnels': 'Renseignements personnels',
  'ecran.registre-ia.renseignements-de-sante': 'Renseignements de santé',
  'ecran.registre-ia.renseignements-confidentiels': 'Renseignements confidentiels',
  'ecran.registre-ia.ia-autorisee': 'IA autorisée',
  'ecran.registre-ia.une-autorisation-ecrite-de-l-organisme':
    'Une autorisation écrite de l’organisme est en vigueur.',
  'ecran.registre-ia.ia-non-autorisee': 'IA non autorisée',
  'ecran.registre-ia.aucune-autorisation-en-vigueur-et-aucun-module':
    'Aucune autorisation en vigueur, et aucun module d’IA n’est activé.',
  'ecran.registre-ia.actif-sans-autorisation-enregistree': 'Actif sans autorisation enregistrée',
  'ecran.registre-ia.l-assistance-par-ia-etait-active-avant':
    'L’assistance par IA était active avant ce registre, et aucune autorisation écrite n’y est encore inscrite. Elle reste offerte par continuité; inscrivez l’autorisation de l’organisme, ou désactivez le module.',
  'ecran.registre-ia.usage-suspendu': 'Usage suspendu',
  'ecran.registre-ia.le-module-d-ia-est-active-mais-aucune':
    'Le module d’IA est activé, mais aucune autorisation n’est plus en vigueur (expirée ou retirée) : ses fonctions sont refusées.',
  'ecran.registre-ia.modele-d-intelligence-artificielle-soumis':
    'modèle d’intelligence artificielle : soumis à l’autorisation, quel que soit son module',
  'ecran.registre-ia.regles-deterministes-pas-un-systeme-d-ia':
    'règles déterministes : pas un système d’IA au sens du contrat (10.26), non soumis à l’autorisation; décrit ici par transparence',
  'ecran.registre-ia.soumis-a-l-autorisation-par-son-module': 'soumis à l’autorisation par son module',
  'ecran.registre-ia.non-soumis-a-l-autorisation': 'non soumis à l’autorisation',
  'ecran.registre-ia.canada': 'Canada',
  'ecran.registre-ia.modele-d-intelligence-artificielle':
    'modèle d’intelligence artificielle, autorisation écrite requise',
  'ecran.registre-ia.regles-declarees-sans-modele': 'règles déclarées, sans modèle',
  'ecran.registre-ia.a-venir': 'À venir',
  'ecran.registre-ia.en-vigueur': 'En vigueur',
  'ecran.registre-ia.expiree': 'Expirée',
  'ecran.registre-ia.retiree': 'Retirée',
} as const;
