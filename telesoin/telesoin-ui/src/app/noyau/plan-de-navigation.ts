import type { Role } from './contexte-utilisateur';

/** Une destination de la navigation professionnelle. */
export interface EntreeDeNavigation {
  readonly libelle: string;
  readonly chemin: string;
  /** Rôles qui l'ouvrent ; la liste reproduit celle qu'applique le serveur. */
  readonly roles: readonly Role[];
  /** Ce que l'écran sert à faire, montré sous son nom dans le menu. */
  readonly precision: string;
}

/** Un regroupement d'écrans, présenté comme un menu. */
export interface GroupeDeNavigation {
  /**
   * Nom stable du groupe, qui ne change pas quand l'établissement renomme son libellé (critère 1.2,
   * ADR-0087) : il forme la clé de traduction du groupe et de ses entrées.
   */
  readonly cle: string;
  readonly libelle: string;
  readonly entrees: readonly EntreeDeNavigation[];
}

/**
 * Plan de la navigation professionnelle.
 *
 * <p>Onze entrées se disputaient une seule barre : au septième écran elle débordait déjà sur
 * téléphone, et le remède — la faire défiler latéralement — rendait les dernières entrées
 * invisibles jusqu'à ce qu'on pense à faire glisser. Une barre qu'il faut explorer pour savoir ce
 * qu'elle contient ne remplit plus son office.
 *
 * <p>Les écrans sont donc regroupés par <strong>ce qu'on vient y faire</strong>, non par le module
 * qui les produit : « Suivi » réunit ce qu'une intervenante ouvre dans sa journée, « Configuration »
 * ce qu'un pilote règle une fois par trimestre. Un découpage par module aurait séparé la cohorte du
 * tableau de bord, qu'on ouvre pourtant l'un après l'autre.
 *
 * <p>Déclaré ici plutôt que dans le gabarit : la visibilité d'un groupe se déduit alors de celle de
 * ses entrées, et un groupe dont tout est refusé ne s'affiche pas. Écrit à la main, l'oubli était
 * garanti — un menu qui s'ouvre sur rien.
 */
export const PLAN_DE_NAVIGATION: readonly GroupeDeNavigation[] = [
  {
    /*
     * Le domicile, en tête.
     *
     * Ce plan n'avait aucune entrée pour l'usagère, son proche ni son milieu de vie : leurs écrans
     * existaient, mais uniquement au bout d'un lien depuis l'accueil. Refermer l'accueil, ou
     * arriver par un signet, les laissait devant une barre vide — la plateforme paraissait ne rien
     * leur offrir. C'est la population la moins outillée pour deviner qu'il faut revenir en
     * arrière ; c'est donc celle pour qui l'entrée manquait le plus.
     *
     * En tête et non en fin de liste : ces personnes n'ont que ce groupe, et une barre qui
     * commence par le seul menu qu'on peut ouvrir se lit sans apprentissage.
     */
    cle: 'domicile',
    libelle: 'Mon suivi',
    entrees: [
      {
        libelle: 'Mon suivi',
        chemin: '/mon-suivi',
        roles: ['ROLE_TS_USAGER'],
        precision: 'Vos mesures, vos fiches, vos messages et l’assistant',
      },
      {
        libelle: 'Les personnes que j’accompagne',
        chemin: '/mes-acces',
        roles: ['ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'],
        precision: 'Ce que vous pouvez consulter, et pour qui transmettre',
      },
      {
        libelle: 'Messagerie',
        chemin: '/messagerie',
        roles: ['ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'],
        precision: 'Vos échanges avec l’équipe de soins',
      },
      {
        libelle: 'Portail partenaire',
        chemin: '/portail-partenaire',
        roles: ['ROLE_TS_PARTENAIRE'],
        precision: 'Demandes orientées, mandats, échanges et avis',
      },
    ],
  },
  {
    cle: 'suivi',
    libelle: 'Suivi',
    entrees: [
      {
        libelle: 'Tableau de bord',
        chemin: '/tableau-bord',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Alertes à traiter, la plus prioritaire d’abord',
      },
      {
        libelle: 'Cohorte',
        chemin: '/cohorte',
        roles: ['ROLE_TS_INSCRIPTION', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Personnes suivies, quel que soit l’état de leur suivi',
      },
      {
        libelle: 'Usagers',
        chemin: '/registre-usagers',
        roles: ['ROLE_TS_INSCRIPTION', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Registre, rapatriement du dossier clinique, import de fichier',
      },
      {
        libelle: 'Doublons d’usagers',
        chemin: '/doublons-d-usagers',
        roles: ['ROLE_TS_INSCRIPTION', 'ROLE_TS_PILOTAGE'],
        precision: 'Fusionner, écarter ou annuler une fusion de deux dossiers',
      },
      {
        libelle: 'Demandes d’accès au portail',
        chemin: '/demandes-d-acces-au-portail',
        roles: ['ROLE_TS_INSCRIPTION', 'ROLE_TS_INTERVENANT'],
        precision: 'Rapprocher d’une fiche, accepter ou rejeter les demandes faites par les usagers',
      },
      {
        libelle: 'Évaluations du RSIPA',
        chemin: '/imports-rsipa',
        roles: ['ROLE_TS_INSCRIPTION'],
        precision: 'Importer les profils ISO-SMAF et les évaluations OEMC d’un fichier CSV',
      },
      {
        libelle: 'Messagerie',
        chemin: '/messagerie',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Écrire aux personnes suivies, et les appeler',
      },
      {
        libelle: 'Échanges entre intervenants',
        chemin: '/echanges',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'],
        precision: 'Groupes d’équipe et transverses, échanges à deux, pièces et appels',
      },
      {
        libelle: 'Lectures à relire',
        chemin: '/interpretations',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Aide à l’interprétation en attente de revue',
      },
      {
        libelle: 'Plans d’intervention',
        chemin: '/plans-d-intervention',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'PTI, plans de soins, PI, PII, PSI : versions et comparaison',
      },
      {
        libelle: 'À cosigner ou approuver',
        chemin: '/signatures',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Plans et fiches signés dont la décision vous revient',
      },
      {
        libelle: 'Tâches',
        chemin: '/taches',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_PARC'],
        precision: 'File de travail de l’équipe',
      },
      {
        libelle: 'Demandes',
        chemin: '/demandes',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'],
        precision: 'Demandes de services : réception, file, orientation',
      },
      {
        libelle: 'Listes d’attente',
        chemin: '/listes-d-attente',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'],
        precision: 'Attente par service, par priorité puis par ancienneté',
      },
      {
        libelle: 'Mon horaire',
        chemin: '/mon-horaire',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'],
        precision: 'Ma semaine, mes absences, mon horaire type',
      },
      {
        libelle: 'Disponibilités de l’équipe',
        chemin: '/disponibilites-de-l-equipe',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Qui est disponible chaque jour de la semaine',
      },
      {
        libelle: 'Agenda',
        chemin: '/agenda',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Visites, appels, rencontres : planifier et assigner',
      },
      {
        libelle: 'Mandats des partenaires',
        chemin: '/mandats-partenaires',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Demandes confiées : échanges, signalements, fin',
      },
      {
        libelle: 'Répertoire des partenaires',
        chemin: '/partenaires',
        roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'EÉSAD, RPA, RI, RTF : desserte, ententes, comptes',
      },
      {
        libelle: 'Services rendus',
        chemin: '/services-rendus',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Écarts autorisé, planifié, rendu; corrections à approuver',
      },
      {
        libelle: 'Suivi des interventions',
        chemin: '/suivi-des-interventions',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Planifiées, réalisées, refusées, reportées, annulées, non assignées',
      },
      {
        libelle: 'Continuité des suivis',
        chemin: '/continuite',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Remplacer un intervenant, suspendre des services, transférer une charge',
      },
      {
        libelle: 'Routes de l’équipe',
        chemin: '/routes',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Optimiser, verrouiller, réaffecter; lire les routes et les interventions non affectées',
      },
      {
        libelle: 'Factures des prestataires',
        chemin: '/factures-des-prestataires',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Tarifs des ententes, import et rapprochement des factures, décision',
      },
      {
        libelle: 'Formats des factures',
        chemin: '/formats-de-factures',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Décrire, essayer et mettre en vigueur le format d’import d’un prestataire',
      },
      {
        libelle: 'Changements de situation',
        chemin: '/changements-de-situation',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Hospitalisations, hébergements, décès et retours signalés par les systèmes sources',
      },
      {
        libelle: 'Reçus d’I-CLSC',
        chemin: '/faits-iclsc',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Demandes, épisodes, assignations, statuts et identifiants reçus d’I-CLSC, à accepter ou écarter',
      },
      {
        libelle: 'Suivi des interfaces',
        chemin: '/interfaces',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Messages HL7 reçus, erreurs, rejets, doublons, reprises et délais par flux',
      },
      {
        libelle: 'Charge de travail',
        chemin: '/charge-de-travail',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Heures planifiées et réalisées par équipe et par intervenant',
      },
      {
        libelle: 'Charges de cas',
        chemin: '/charges-de-cas',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Usagers attribués à chaque intervenant, comparés à la cible',
      },
    ],
  },
  {
    cle: 'configuration',
    libelle: 'Configuration',
    entrees: [
      {
        libelle: 'Protocoles',
        chemin: '/protocoles',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Paramètres suivis, fréquences et seuils',
      },
      {
        libelle: 'Horaire des rappels',
        chemin: '/horaire-des-rappels',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Heures de silence, avance et délai de grâce',
      },
      {
        libelle: 'Organisation',
        chemin: '/organisation',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Territoires, unités administratives et équipes',
      },
      {
        libelle: 'Rattachements',
        chemin: '/rattachements',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Territoire et programmes des usagers, port d’attache, charge',
      },
      {
        libelle: 'Horaires',
        chemin: '/horaires',
        roles: ['ROLE_TS_PILOTAGE'],
        precision: 'Horaire type, exceptions et absences des intervenants',
      },
      {
        libelle: 'Consentements',
        chemin: '/consentements',
        roles: ['ROLE_TS_INSCRIPTION', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Finalités consenties par l’usager, preuve et révocation',
      },
      {
        libelle: 'Questionnaires',
        chemin: '/questionnaires',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Questions posées à l’usager et parcours adaptatif',
      },
    ],
  },
  {
    cle: 'equipement',
    libelle: 'Équipement',
    entrees: [
      {
        libelle: 'Parc',
        chemin: '/parc',
        roles: ['ROLE_TS_PARC', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
        precision: 'Appareils, attributions et cycle de désinfection',
      },
      {
        libelle: 'Objets connectés',
        chemin: '/objets-connectes',
        roles: ['ROLE_TS_PARC', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'],
        precision: 'Catalogue, appairages et trames reçues',
      },
      {
        libelle: 'Connecter un appareil',
        chemin: '/integration',
        roles: ['ROLE_TS_PARC', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'],
        precision: 'Protocoles, formats, adresses et charges utiles',
      },
      {
        libelle: "Console d'essai",
        chemin: '/console-objets',
        roles: [
          'ROLE_TS_PARC',
          'ROLE_TS_INTERVENANT',
          'ROLE_TS_PILOTAGE',
          'ROLE_TS_ADMINISTRATION',
        ],
        precision: 'Éprouver un appareil avant de le confier à quelqu’un',
      },
    ],
  },
  {
    cle: 'analyse',
    libelle: 'Analyse',
    entrees: [
      {
        libelle: 'Utilisation',
        chemin: '/utilisation',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION'],
        precision: 'Ce que la plateforme sert réellement à faire',
      },
      {
        libelle: 'Rapports',
        chemin: '/rapports',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION'],
        precision: 'Indicateurs d’activité et de charge',
      },
      {
        libelle: 'Extraction',
        chemin: '/extraction',
        roles: ['ROLE_TS_EXTRACTION', 'ROLE_TS_PILOTAGE'],
        precision: 'Jeu de données d’évaluation, pseudonymisé',
      },
      {
        libelle: 'Dictionnaire de données',
        chemin: '/dictionnaire-de-donnees',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Tables, colonnes et ce qu’elles signifient',
      },
      {
        libelle: 'Dictionnaire des interventions',
        chemin: '/dictionnaire-des-interventions',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION', 'ROLE_TS_ADMINISTRATION'],
        precision: 'Définitions, unités et codes des interventions et des services',
      },
      {
        libelle: 'Constructeur de rapports',
        chemin: '/constructeur-de-rapports',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION'],
        precision: 'Composer, enregistrer et exporter des rapports sur les vues analytiques',
      },
      {
        // Critère 11.3 (ADR-0139) : composer, partager et rafraîchir des tableaux de bord graphiques.
        libelle: 'Tableaux de bord analytiques',
        chemin: '/tableaux-de-bord',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION'],
        precision: 'Composer, partager et rafraîchir des graphiques sur les vues analytiques',
      },
    ],
  },
  {
    cle: 'administration',
    libelle: 'Administration',
    entrees: [
      {
        // ADR-0204 — l'espace de super-administration de l'établissement.
        libelle: 'Super-administration de l’établissement',
        chemin: '/super-administration',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Modules offerts, demandes de soutien P1 à P4 et comptes',
      },
      {
        // US-630 (ADR-0250).
        libelle: 'Facturation des usagers',
        chemin: '/facturation-des-usagers',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Relevés mensuels court et long terme, détail sous pseudonyme',
      },
      {
        libelle: "Comptes de l'établissement",
        chemin: '/administration',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Ouvrir et fermer les accès de son établissement',
      },
      {
        libelle: 'Journal des accès',
        chemin: '/journal',
        roles: ['ROLE_TS_ADMINISTRATION', 'ROLE_TS_PILOTAGE'],
        precision: 'Qui a fait quoi, quand, sur quel dossier',
      },
      {
        libelle: 'Paramètres',
        chemin: '/parametres',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Délais, seuils et politiques de l’établissement',
      },
      {
        libelle: 'Paramètres par territoire',
        chemin: '/parametres-locaux',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Valeurs distinctes par territoire ou unité administrative',
      },
      {
        libelle: 'Cycles de vie',
        chemin: '/cycles-de-vie',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'États et transitions des tâches, versionnés',
      },
      {
        libelle: 'Données de l’établissement',
        chemin: '/donnees',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Export complet, manifeste et demandes de transmission',
      },
      {
        libelle: 'Accès de soutien',
        chemin: '/soutien',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Approuver, refuser ou révoquer l’accès du soutien de la plateforme',
      },
      {
        libelle: 'Règles de signature',
        chemin: '/signatures/regles',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Signature, cosignature et approbation par type de document',
      },
      {
        // US-579, US-635 (ADR-0240) : ouvert par la configuration des plans, non par leur consultation.
        libelle: 'Types et gabarits de plan',
        chemin: '/parametrage/types-de-plan',
        roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'],
        precision: 'À qui chaque type de plan est proposé, et les gabarits qui le structurent',
      },
      {
        libelle: 'Destruction des renseignements',
        chemin: '/destructions',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Instructions de l’organisme, journal d’effacement et attestation',
      },
      {
        libelle: 'Conservation et épuration',
        chemin: '/conservation',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Calendrier de conservation, gels et épurations approuvées',
      },
      {
        libelle: 'Gouvernance de l’IA',
        chemin: '/gouvernance-ia',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Autorisations de l’organisme et systèmes d’IA en service',
      },
      {
        libelle: 'Événements de sécurité',
        chemin: '/evenements-de-securite',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Signalements du fournisseur, mesures et rapports',
      },
      {
        libelle: 'Rôles',
        chemin: '/roles',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Composer des rôles de permissions et les attribuer',
      },
      {
        libelle: 'Règles de consignation',
        chemin: '/regles-de-consignation',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Champs d’exercice par type de note et formulaire, motif de correction',
      },
      {
        libelle: 'Référentiels',
        chemin: '/referentiels',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Listes de valeurs proposées dans les écrans',
      },
      {
        // Critère 19.13 (ADR-0128) : l'importation initiale des dossiers de démarrage.
        libelle: 'Import de démarrage',
        chemin: '/import-de-demarrage',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Reprendre les usagers et leur suivi de départ d’un fichier',
      },
      {
        // Critère 1.2 (ADR-0087) : les libellés des écrans et des menus, surchargés par l'établissement.
        libelle: 'Libellés de l’interface',
        chemin: '/libelles-de-l-interface',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Renommer les écrans et les menus, par langue',
      },
      {
        // Critères 8.4 et 19.2 (ADR-0096) : les systèmes partenaires admis à l'API d'échange externe.
        libelle: 'Clients de l’API externe',
        chemin: '/clients-externes',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Systèmes partenaires, scopes et révocation',
      },
      {
        // Critère 8.3 (ADR-0141) : les règles et accès propres à chaque type de prestataire.
        libelle: 'Règles par type de prestataire',
        chemin: '/regles-des-types-de-partenaires',
        roles: ['ROLE_TS_ADMINISTRATION'],
        precision: 'Portail, renseignements, accès et comptes de chaque type',
      },
      {
        libelle: 'Registre des établissements',
        chemin: '/exploitation',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Inscrire, suspendre et réactiver les locataires',
      },
      {
        // Devis 13.8, 13.2 (US-587, ADR-0190).
        libelle: 'Vue d’ensemble des établissements',
        chemin: '/exploitation/vue-d-ensemble',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'État, licences, modules, administrateurs et dernier incident de chacun',
      },
      {
        // US-630 (ADR-0250).
        libelle: 'Facturation des usagers (exploitation)',
        chemin: '/exploitation/facturation-des-usagers',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Totaux du mois, grille de prix, clôture, avoirs et exports',
      },
      {
        libelle: 'Modèles de paramétrage',
        chemin: '/exploitation/modeles-de-parametrage',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Propager le paramétrage d’un établissement pilote',
      },
      {
        libelle: 'Catalogue des modules',
        chemin: '/exploitation/modules',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Ce que la version déployée sait offrir',
      },
      {
        libelle: 'Notes de version',
        chemin: '/exploitation/notes-de-version',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Annoncer chaque mise à jour avant son déploiement',
      },
      {
        libelle: 'Travaux planifiés',
        chemin: '/exploitation/travaux-planifies',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Annoncer les fenêtres de maintenance aux établissements touchés',
      },
      {
        libelle: 'Jours fériés du contrat',
        chemin: '/exploitation/jours-feries',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Les jours que le soutien et le préavis des travaux sautent',
      },
      {
        libelle: 'Incidents d’exploitation',
        chemin: '/exploitation/incidents',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Incidents signalés par la supervision, mois par mois',
      },
      {
        libelle: 'Tentatives sur compte inconnu',
        chemin: '/exploitation/tentatives-sur-compte-inconnu',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Connexions sur un identifiant que personne ne porte, par période',
      },
      {
        libelle: 'Journal de l’exploitation',
        chemin: '/exploitation/journal',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Ce que l’exploitation a fait sur chaque établissement, par période',
      },
      {
        libelle: 'Billetterie du soutien',
        chemin: '/exploitation/billetterie',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Qualifier, prendre en charge et résoudre les demandes de soutien',
      },
      {
        libelle: 'Événements de sécurité',
        chemin: '/exploitation/evenements-de-securite',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Détections à qualifier, signalements et rapports',
      },
      {
        libelle: 'Destruction des renseignements',
        chemin: '/exploitation/destructions',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Consigner, exécuter et attester (Contrat 10.23.06)',
      },
      {
        libelle: 'Accès de soutien',
        chemin: '/exploitation/soutien',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Demander un accès borné à un établissement, puis lire sous lui',
      },
      {
        libelle: 'Lecture analytique',
        chemin: '/exploitation/lecture-analytique',
        roles: ['ROLE_TS_SUPER_ADMIN'],
        precision: 'Comptes PostgreSQL de lecture des vues analytiques, par établissement',
      },
    ],
  },
  {
    /*
     * FONC-S12 — ce qui a changé dans l'outil, pour tout compte; et, pour le personnel, les demandes de
     * soutien (Devis 14.1, ADR-0105) — on vient y chercher de l'aide, non y travailler.
     *
     * En dernier : on vient y lire, non y travailler. Tous les rôles y figurent, comme côté serveur
     * (ConfigurationNavigation) : un écran que seuls certains verraient ferait croire aux autres
     * que rien n'a changé.
     */
    cle: 'a-propos',
    libelle: 'À propos',
    entrees: [
      {
        libelle: 'Nouveautés',
        chemin: '/nouveautes',
        roles: [
          'ROLE_TS_INTERVENANT',
          'ROLE_TS_INSCRIPTION',
          'ROLE_TS_PILOTAGE',
          'ROLE_TS_PARC',
          'ROLE_TS_EXTRACTION',
          'ROLE_TS_MILIEU_VIE',
          'ROLE_TS_PROCHE',
          'ROLE_TS_USAGER',
          'ROLE_TS_ADMINISTRATION',
          'ROLE_TS_SUPER_ADMIN',
        ],
        precision: 'Version en service et notes de livraison',
      },
      {
        libelle: 'Demandes de soutien',
        chemin: '/demandes-de-soutien',
        roles: ['ROLE_TS_ADMINISTRATION', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INTERVENANT'],
        precision: 'Demander de l’aide, obtenir un numéro de référence et suivre la demande',
      },
    ],
  },
];

/**
 * Clés de traduction du plan (critère 1.2, ADR-0087), celles du fichier de référence
 * {@code i18n/interface_fr.properties} du serveur : le groupe, puis chaque entrée par son chemin.
 * Le libellé écrit dans ce plan est la valeur livrée en français, montrée tant qu'aucune surcharge
 * n'est connue — un test du serveur vérifie qu'elle est la même des deux côtés.
 */
export function cleDuGroupe(groupe: GroupeDeNavigation): string {
  return `navigation.${groupe.cle}.libelle`;
}

export function cleDeLEntree(groupe: GroupeDeNavigation, entree: EntreeDeNavigation, partie: 'libelle' | 'precision'): string {
  return `navigation.${groupe.cle}.${entree.chemin.slice(1).replaceAll('/', '.')}.${partie}`;
}
