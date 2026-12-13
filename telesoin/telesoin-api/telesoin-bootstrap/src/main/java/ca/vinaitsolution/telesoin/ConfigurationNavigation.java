package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.suivi.PriseEnCharge;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_ADMINISTRATION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_EXTRACTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INSCRIPTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_MILIEU_VIE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PARTENAIRE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PARC;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PROCHE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_SUPER_ADMIN;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER;
import static ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation.mobile;

import static ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation.web;

import ca.vinaitsolution.telesoin.application.plateforme.CalculerLaNavigation;
import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLesModulesOfferts;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesFonctionnalites;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Écrans de la version déployée, rattachés à leur module (US-105, DYN-09, FONC-T06).
 *
 * <p>Les rôles déclarés ici sont ceux qu'applique la sécurité des adresses que chaque écran appelle.
 * Un écran dont <em>toutes</em> les adresses décident par permission déclare en plus les permissions
 * qui l'ouvrent (DYN-09, incrément 2) : un rôle personnalisé les voit alors dans son menu. Les
 * autres gardent leurs rôles tant qu'une de leurs adresses filtre par rôle codé — un écran offert
 * dont la première requête serait refusée ferait croire à une panne.
 * {@code NavigationParPermissionTest} vérifie que les modèles de ces permissions sont exactement
 * les rôles de l'écran. Le libellé, le regroupement et l'ordre restent à l'interface : ce sont des choix de présentation.
 */
@Configuration
public class ConfigurationNavigation {

    private static final String TELESURVEILLANCE = "telesurveillance";
    private static final String PRISE_EN_CHARGE = PriseEnCharge.MODULE;
    private static final String OBJETS_CONNECTES = "objets-connectes";
    private static final String RAPPORTS = "rapports";
    private static final String PLATEFORME = "plateforme";

    @Bean
    public PlanDeNavigation planDeNavigation(CatalogueDesModules catalogue) {
        return PlanDeNavigation.constituer(catalogue, List.of(
                web("/mon-suivi", "espace-usager", ROLE_TS_USAGER),
                web("/mes-acces", "espace-usager", ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE),
                web("/messagerie", "communication", ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE,
                        ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE).ouvertPar("communication.messages.echanger"),
                // Addenda 1, Q35 (ADR-0182) : échanges entre intervenants — groupes d'équipe, transverses, à deux, appels.
                web("/echanges", "communication", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION)
                        .ouvertPar("communication.echanges.participer"),
                web("/tableau-bord", TELESURVEILLANCE, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("telesurveillance.alertes.consulter"),
                web("/cohorte", TELESURVEILLANCE, ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE).ouvertPar("telesurveillance.cohorte.consulter"),
                web("/registre-usagers", "usager", ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE).ouvertPar("usager.usagers.consulter"),
                // Lot J4 (critère 19.10, ADR-0066) : appel contextuel depuis le DCI, l'usager désigné par son NAM.
                web("/lancement-contextuel", "usager", ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("usager.usagers.consulter"),
                // Lot J3 (critère 19.7, ADR-0065) : doublons d'usagers à fusionner, écarter ou défusionner.
                web("/doublons-d-usagers", "usager", ROLE_TS_INSCRIPTION, ROLE_TS_PILOTAGE)
                        .ouvertPar("usager.doublons.gerer"),
                // US-650 (ADR-0244) : file des demandes d'accès au portail faites par les usagers — rapprocher, accepter, rejeter.
                web("/demandes-d-acces-au-portail", "usager", ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT)
                        .ouvertPar("usager.comptes.inviter"),
                // Addenda 1, Q13 (ADR-0177) : évaluations du RSIPA lues d'un fichier CSV, essayées puis versées.
                web("/imports-rsipa", "usager", ROLE_TS_INSCRIPTION).ouvertPar("usager.rsipa.importer"),
                web("/interpretations", TELESURVEILLANCE, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("telesurveillance.interpretations.consulter"),
                // Critères 4.2 et 4.11 (ADR-0030) : plans d'intervention, versions et comparaison.
                web("/plans-d-intervention", "dossier-sante", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("dossier-sante.plans.consulter"),
                /*
                 * US-579, US-635 (ADR-0240) : la configuration des types et des gabarits de plan, écran
                 * d'administration ouvert par sa propre permission — non plus par la consultation des plans, qui
                 * ouvre le dossier des usagers.
                 */
                web("/parametrage/types-de-plan", "dossier-sante", ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("dossier-sante.plans.configurer"),
                // Critère 4.8 (ADR-0041) : documents à cosigner ou à approuver; règles de signature.
                web("/signatures", "dossier-sante", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("dossier-sante.signatures.consulter"),
                web("/signatures/regles", "dossier-sante", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("dossier-sante.signatures.configurer"),
                web("/taches", PRISE_EN_CHARGE, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE,
                        ROLE_TS_INSCRIPTION, ROLE_TS_PARC).ouvertPar("prise-en-charge.taches.consulter"),
                web("/protocoles", TELESURVEILLANCE, ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION).ouvertPar("telesurveillance.protocoles.configurer"),
                // Lot C1 (critères 2.1 à 2.5, ADR-0029) : file des demandes et listes d'attente par service.
                web("/demandes", "demandes", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION)
                        .ouvertPar("demandes.demandes.consulter"),
                web("/listes-d-attente", "demandes", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION)
                        .ouvertPar("demandes.listes-d-attente.consulter"),
                // Lot E1 (critère 5.1, ADR-0033) : son horaire et ses absences; la semaine de l'équipe et la
                // gestion des horaires, réservées au pilotage.
                web("/mon-horaire", "horaires", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION)
                        .ouvertPar("horaires.mon-horaire.consulter"),
                web("/disponibilites-de-l-equipe", "horaires", ROLE_TS_PILOTAGE)
                        .ouvertPar("horaires.equipe.consulter"),
                web("/horaires", "horaires", ROLE_TS_PILOTAGE).ouvertPar("horaires.horaires.gerer"),
                // Lot E2 (critères 5.2, 5.3 et 5.8, ADR-0040) : l'agenda unifié — le sien, ou celui de ses
                // équipes — d'où l'on planifie et assigne.
                web("/agenda", "planification", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("planification.agenda.consulter"),
                // Lot G (critères 7.4, 7.5 et 9.1, ADR-0043) : la file des écarts et les corrections à approuver.
                // Lot I (critères 8.1 à 8.6, ADR-0047) : le répertoire, le suivi des mandats et le portail partenaire.
                web("/partenaires", "partenaires", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("partenaires.repertoire.consulter"),
                web("/mandats-partenaires", "partenaires", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("partenaires.mandats.consulter"),
                web("/portail-partenaire", "partenaires", ROLE_TS_PARTENAIRE).ouvertPar("partenaires.portail.utiliser"),
                web("/services-rendus", "services-rendus", ROLE_TS_PILOTAGE)
                        .ouvertPar("services-rendus.ecarts.consulter"),
                // Lot E5 (critères 5.6 et 3.5, ADR-0051) : l'état de chaque intervention, et les consignes.
                web("/suivi-des-interventions", "services-rendus", ROLE_TS_PILOTAGE)
                        .ouvertPar("services-rendus.interventions.suivre"),
                // Lot E3 (critères 2.7, 5.5, 5.11 et 5.12, ADR-0044) : remplacer, suspendre et reprendre, transférer.
                web("/continuite", "planification", ROLE_TS_PILOTAGE).ouvertPar("planification.continuite.gerer"),
                // Lot H (critères 6.1 à 6.7, ADR-0062) : routes d'une équipe pour un jour.
                web("/routes", "planification", ROLE_TS_PILOTAGE).ouvertPar("planification.interventions.planifier"),
                // Lot G2 (critère 9.1, ADR-0067) : factures des prestataires, rapprochées.
                web("/factures-des-prestataires", "facturation", ROLE_TS_PILOTAGE)
                        .ouvertPar("facturation.factures.rapprocher"),
                // Critère 9.1 (ADR-0110) : formats d'import de ces factures.
                web("/formats-de-factures", "facturation", ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("facturation.formats.administrer"),
                // Lot J1 (critères 19.12 et 5.4, ADR-0063) : suivi des interfaces, changements de situation reçus.
                web("/interfaces", "interfaces", ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION).ouvertPar("interfaces.suivi.consulter"),
                web("/changements-de-situation", "interfaces", ROLE_TS_PILOTAGE)
                        .ouvertPar("interfaces.situations.traiter"),
                // Critère 19.8 (ADR-0112) : faits reçus d'I-CLSC, à décider par l'équipe.
                web("/faits-iclsc", "interfaces", ROLE_TS_PILOTAGE).ouvertPar("interfaces.situations.traiter"),
                // Lot E4 (critères 5.9 et 5.10, ADR-0045) : charge de travail des équipes, charge de cas.
                web("/charge-de-travail", "charges", ROLE_TS_PILOTAGE).ouvertPar("charges.travail.consulter"),
                web("/charges-de-cas", "charges", ROLE_TS_PILOTAGE).ouvertPar("charges.cas.consulter"),
                web("/horaire-des-rappels", TELESURVEILLANCE, ROLE_TS_PILOTAGE, ROLE_TS_INTERVENANT,
                        ROLE_TS_INSCRIPTION, ROLE_TS_ADMINISTRATION).ouvertPar("telesurveillance.rappels.consulter"),
                web("/organisation", "organisation", ROLE_TS_PILOTAGE, ROLE_TS_INTERVENANT,
                        ROLE_TS_INSCRIPTION, ROLE_TS_ADMINISTRATION).ouvertPar("organisation.organisation.consulter"),
                // Critère 1.3 : territoire et programmes des usagers, port d'attache des intervenants,
                // et la charge des territoires qui en découle — toutes ses adresses décident par permission.
                web("/rattachements", "usager", ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("usager.rattachements.gerer"),
                web("/parametres-locaux", "organisation", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("organisation.parametres-locaux.administrer"),
                // Critère 16.18 (ADR-0028) : consentements de l'usager par finalité, preuve et historique.
                web("/consentements", "usager", ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("usager.consentements.consulter"),
                web("/questionnaires", "questionnaires", ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("questionnaires.questionnaires.configurer"),
                web("/parc", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE)
                        .ouvertPar("objets-connectes.parc.consulter"),
                web("/objets-connectes", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION).ouvertPar("objets-connectes.appareils.consulter"),
                web("/integration", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_PILOTAGE,
                        ROLE_TS_INTERVENANT, ROLE_TS_INSCRIPTION).ouvertPar("objets-connectes.appareils.consulter"),
                // La console a sa propre permission : le catalogue s'ouvre aussi à l'inscription, qui
                // n'a pas la console; la console s'ouvre à l'administration, qui n'a pas le parc.
                web("/console-objets", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION).ouvertPar("objets-connectes.console.utiliser"),
                // L'écran appartient à la plateforme, non aux rapports : il se lit dans le journal,
                // socle de toute offre, et la section 17.3 l'exige même sans module de rapports. Les
                // compteurs d'appels, d'interventions et de licences qu'il ajoute viennent d'autres
                // modules; l'écran s'en passe quand ils lui sont refusés.
                web("/utilisation", PLATEFORME, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION)
                        .ouvertPar("plateforme.utilisation.consulter"),
                web("/rapports", RAPPORTS, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION)
                        .ouvertPar("rapports.rapports.consulter"),
                web("/extraction", RAPPORTS, ROLE_TS_EXTRACTION, ROLE_TS_PILOTAGE)
                        .ouvertPar("rapports.donnees.extraire"),
                // Lot K1 (critères 11.3 et 11.4, ADR-0034) : les deux dictionnaires, consultables à l'écran.
                web("/dictionnaire-de-donnees", RAPPORTS, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("rapports.dictionnaire.consulter"),
                web("/dictionnaire-des-interventions", "referentiel", ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION,
                        ROLE_TS_ADMINISTRATION).ouvertPar("referentiel.dictionnaire.consulter"),
                // Critère 11.3 (ADR-0098) : composer, enregistrer et exporter des rapports sur les vues analytiques.
                web("/constructeur-de-rapports", RAPPORTS, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION)
                        .ouvertPar("rapports.analytique.construire"),
                // Critère 11.3 (ADR-0139) : composer, partager et rafraîchir des tableaux de bord graphiques.
                web("/tableaux-de-bord", RAPPORTS, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION)
                        .ouvertPar("rapports.analytique.construire"),
                // ADR-0204 : l'espace de super-administration de l'établissement (modules, soutien, comptes).
                web("/super-administration", PLATEFORME, ROLE_TS_ADMINISTRATION).ouvertPar("plateforme.modules.activer"),
                // US-630 (ADR-0250) : les relevés de facturation des usagers de l'établissement, sous pseudonyme.
                web("/facturation-des-usagers", PLATEFORME, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("plateforme.facturation-des-usagers.consulter"),
                web("/administration", "identite", ROLE_TS_ADMINISTRATION).ouvertPar("identite.comptes.gerer"),
                web("/journal", PLATEFORME, ROLE_TS_ADMINISTRATION, ROLE_TS_PILOTAGE)
                        .ouvertPar("plateforme.journal.consulter"),
                web("/referentiels", "referentiel", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("referentiel.referentiels.administrer"),
                // Critère 19.13 (ADR-0128) : l'importation initiale des dossiers de démarrage.
                web("/import-de-demarrage", PRISE_EN_CHARGE, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("prise-en-charge.demarrage.importer"),
                web("/roles", "identite", ROLE_TS_ADMINISTRATION).ouvertPar("identite.roles.administrer"),
                // Lot D2 (critères 4.1 et 4.7, ADR-0039) : règles de consignation et champs d'exercice.
                web("/regles-de-consignation", "identite", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("identite.exercice.administrer"),
                web("/parametres", PLATEFORME, ROLE_TS_ADMINISTRATION).ouvertPar("plateforme.parametres.administrer"),
                // Critère 1.2 (ADR-0087) : les libellés des écrans et des menus, surchargés par l'établissement.
                web("/libelles-de-l-interface", PLATEFORME, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("plateforme.libelles.administrer"),
                // Critères 8.4 et 19.2 (ADR-0096) : les systèmes partenaires admis à l'API d'échange externe.
                web("/clients-externes", "partenaires", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("partenaires.clients-externes.gerer"),
                // Critère 8.3 (ADR-0141) : les règles et accès propres à chaque type de prestataire.
                web("/regles-des-types-de-partenaires", "partenaires", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("partenaires.regles.administrer"),
                web("/cycles-de-vie", PLATEFORME, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("plateforme.cycles-de-vie.administrer"),
                web("/gouvernance-ia", PLATEFORME, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("plateforme.gouvernance-ia.consulter"),
                web("/evenements-de-securite", PLATEFORME, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("plateforme.evenements-securite.consulter"),
                web("/donnees", PLATEFORME, ROLE_TS_ADMINISTRATION).ouvertPar("plateforme.donnees.exporter"),
                web("/destructions", PLATEFORME, ROLE_TS_ADMINISTRATION)
                        .ouvertPar("plateforme.destructions.consulter"),
                // Devis 16.7 (ADR-0037) : accès de soutien demandés par la plateforme, décidés par l'établissement.
                web("/soutien", PLATEFORME, ROLE_TS_ADMINISTRATION).ouvertPar("plateforme.soutien.consulter"),
                // Devis 14.1, 14.2 (ADR-0105) : demandes de soutien numérotées, suivies jusqu'à leur fermeture.
                web("/demandes-de-soutien", PLATEFORME, ROLE_TS_ADMINISTRATION, ROLE_TS_PILOTAGE, ROLE_TS_INTERVENANT)
                        .ouvertPar("plateforme.billetterie.demander"),
                // Devis 16.19 (ADR-0036) : calendrier de conservation, gels et épurations.
                web("/conservation", "conservation", ROLE_TS_ADMINISTRATION)
                        .ouvertPar("conservation.calendrier.consulter"),
                // FONC-S12 : la version servie et les notes de livraison, pour tout compte.
                web("/nouveautes", PLATEFORME, Role.values()),
                web("/exploitation", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/modules", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 15.3 (ADR-0038) : notes de version publiées avant la mise à jour.
                web("/exploitation/notes-de-version", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 14.8, 17.1 (ADR-0187) : fenêtres de travaux planifiés et avis aux établissements.
                web("/exploitation/travaux-planifies", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 14.1, 14.8 (US-588, ADR-0192) : jours fériés du contrat, tenus par l'exploitation.
                web("/exploitation/jours-feries", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/evenements-de-securite", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 13.8, 14.4 (ADR-0100) : rapport d'exploitation, incidents reçus d'Alertmanager.
                web("/exploitation/incidents", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 18.13, 16.13 (ADR-0130) : registre des tentatives sur compte inconnu, en lecture.
                web("/exploitation/tentatives-sur-compte-inconnu", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // DYN-SA-09, critères 18.3, 18.10 (ADR-0148) : actes de l'exploitation sur les établissements.
                web("/exploitation/journal", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 13.8, 13.2 (US-587, ADR-0190) : vue d'ensemble des établissements, filtres et export.
                web("/exploitation/vue-d-ensemble", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // US-630 (ADR-0250) : facturation des usagers court et long terme, en totaux seulement.
                web("/exploitation/facturation-des-usagers", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Devis 14.2, 13.8 (ADR-0105) : file du soutien, traitement et délais.
                web("/exploitation/billetterie", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/destructions", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/soutien", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                // Critère 11.3 (ADR-0098) : comptes PostgreSQL de lecture analytique, par établissement.
                web("/exploitation/lecture-analytique", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/modeles-de-parametrage", "modele", ROLE_TS_SUPER_ADMIN),
                /*
                 * Onglets de l'application du domicile : chacun s'ouvre par la permission « domicile »
                 * de son module, de sorte qu'un rôle personnalisé (un proche limité aux messages, par
                 * exemple) n'en reçoive qu'une partie. Ce qu'on y lit reste décidé, adresse par
                 * adresse, par le titre d'accès au dossier — soi-même ou le proche consenti.
                 */
                // Devis 5.8, 4.3, 10.1 (US-594, ADR-0193) : l'accueil de la personne, ouvert avec ce qu'on attend d'elle.
                domicile("accueil", TELESURVEILLANCE),
                domicile("taches", TELESURVEILLANCE),
                domicile("questionnaires", "questionnaires"),
                domicile("messages", "communication"),
                domicile("sante", "dossier-sante"),
                domicile("fiches", "education"),
                domicile("compte", "identite"),
                // Devis 6.4, 6.5 (US-590, ADR-0193) : la journée de l'intervenante, écran d'ouverture sur le téléphone.
                mobile("journee", ReglesDeLaTourneeDeLEtablissement.MODULE, ROLE_TS_INTERVENANT)
                        .ouvertPar("terrain.tournee.consulter"),
                // Lot F (critères 6.4, 6.8 et 6.9, ADR-0050) : la tournée hors ligne de l'intervenant.
                mobile("tournee", ReglesDeLaTourneeDeLEtablissement.MODULE, ROLE_TS_INTERVENANT)
                        .ouvertPar("terrain.tournee.consulter"),
                /*
                 * Devis 5.6, 5.7 (US-589, ADR-0193) : les tâches sur le téléphone. Mêmes rôles que « /taches » : ceux
                 * dont le modèle porte la permission (DYN-09). L'application n'en fait un onglet que pour l'intervenante.
                 */
                mobile("taches-intervenante", PRISE_EN_CHARGE, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE,
                        ROLE_TS_INSCRIPTION, ROLE_TS_PARC).ouvertPar("prise-en-charge.taches.consulter"),
                // Devis 10.1, 6.5 (US-592, ADR-0193) : les messages de l'équipe sur le téléphone, mêmes rôles que « /echanges ».
                mobile("messages-equipe", "communication", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION)
                        .ouvertPar("communication.echanges.participer")));
    }

    /**
     * Onglet mobile ouvert par la permission « domicile » de son module; ses rôles sont ceux qui
     * l'ouvraient avant elle, et qui décident encore quand les permissions ne sont pas résolues.
     */
    private static EcranDeNavigation domicile(String onglet, String module) {
        return mobile(onglet, module, ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE)
                .ouvertPar(module + ".domicile.consulter");
    }

    /* Même calendrier que la garde des modules : le menu et l'API basculent au même instant. */
    @Bean
    public CalculerLaNavigation calculerLaNavigation(PlanDeNavigation plan,
                                                     CatalogueDesModules catalogue,
                                                     DepotModulesDuTenant depot,
                                                     CalendrierDesEtablissements calendrier) {
        return new CalculerLaNavigation(plan, catalogue, depot, calendrier);
    }

    /* Même calendrier encore : une sous-partie disparaît de l'écran au moment où son API se ferme. */
    @Bean
    public ConsulterLesModulesOfferts consulterLesModulesOfferts(CatalogueDesModules catalogue,
                                                                 DepotModulesDuTenant depot,
                                                                 CalendrierDesEtablissements calendrier,
                                                                 GardeDesFonctionnalites fonctionnalites) {
        return new ConsulterLesModulesOfferts(catalogue, depot, calendrier, fonctionnalites);
    }
}
