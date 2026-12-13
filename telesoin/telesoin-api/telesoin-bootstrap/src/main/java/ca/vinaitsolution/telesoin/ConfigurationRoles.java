package ca.vinaitsolution.telesoin;

import static ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole.de;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_ADMINISTRATION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_EXTRACTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INSCRIPTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_MILIEU_VIE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PARC;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PARTENAIRE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PROCHE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.questionnaire.LibellesDesRoles;
import ca.vinaitsolution.telesoin.application.identite.CumulDesRolesDeDepart;
import ca.vinaitsolution.telesoin.application.identite.ExporterLaMatriceDesRoles;
import ca.vinaitsolution.telesoin.application.identite.GererLaSeparationDesTaches;
import ca.vinaitsolution.telesoin.application.identite.GererLesRoles;
import ca.vinaitsolution.telesoin.application.identite.PoserLesPairesDeBase;
import ca.vinaitsolution.telesoin.application.identite.ResoudreLesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.PairesDeSeparationDeBase;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Rôles de départ (ADR-0007, DYN-04) : l'équivalent, en permissions, de chaque rôle codé d'un
 * établissement.
 *
 * <p>Pour une permission que vérifie un cas d'utilisation, les modèles qui la contiennent doivent
 * être exactement les rôles de départ que cite la vérification — {@code PermissionsDesModelesTest}
 * le contrôle. C'est ce qui garde le comportement constant : depuis l'élément 4, toutes les
 * vérifications d'établissement décident par permission. Quand la porte du transport ou un cas
 * d'utilisation n'ouvrait une fonction qu'à une partie des rôles cités, la permission reprend ce
 * que le cas d'utilisation décide; la porte garde alors son filtre (voir {@code ConfigurationSecurite}).
 * Les quelques permissions qu'aucune vérification ne cite encore (mesures, assistant, synthèses)
 * décrivent ce que le rôle fait par d'autres chemins — la qualité de la personne vis-à-vis de
 * l'usager.
 */
@Configuration
public class ConfigurationRoles {

    private static final String PROFIL = "identite.profil.modifier";
    /* ADR-0105 : ouvrir et suivre ses demandes de soutien. */
    private static final String DEMANDER_DU_SOUTIEN = "plateforme.billetterie.demander";
    private static final String MESSAGES = "communication.messages.echanger";
    /*
     * Addenda 1, Q35 (ADR-0182) : les échanges entre intervenants, pour qui travaille au suivi; créer et animer un groupe
     * transverse, pour le pilotage. Un partenaire n'y entre que par l'invitation d'un groupe, avec son portail.
     */
    private static final String ECHANGES = "communication.echanges.participer";
    private static final String ESPACE = "espace-usager.espace.consulter";
    private static final String JOURNAL = "plateforme.journal.consulter";
    private static final String UTILISATION = "plateforme.utilisation.consulter";
    private static final String LICENCES = "identite.licences.consulter";
    private static final String TACHES_CONSULTER = "prise-en-charge.taches.consulter";
    private static final String TACHES_GERER = "prise-en-charge.taches.gerer";
    private static final String TACHES_COMPTER = "prise-en-charge.taches.compter";
    private static final String PROTOCOLES_CONSULTER = "telesurveillance.protocoles.consulter";
    private static final String SUIVIS_GERER = "prise-en-charge.suivis.gerer";
    private static final String DOSSIER_CONSULTER = "dossier-sante.dossier.consulter";
    private static final String ALLERGIES = "dossier-sante.allergies.consigner";
    private static final String INTERVENTIONS_COMPTER = "dossier-sante.interventions.compter";
    private static final String CONSENTEMENT_AIDE = "telesurveillance.consentement-aide.gerer";
    private static final String USAGERS_CONSULTER = "usager.usagers.consulter";
    private static final String CONSENTEMENTS_GERER = "usager.consentements.gerer";
    private static final String CONSENTEMENTS_CONSULTER = "usager.consentements.consulter";
    private static final String FICHES_REMETTRE = "education.fiches.remettre";
    private static final String APPELS_COMPTER = "communication.appels.compter";
    private static final String RAPPELS_CONSULTER = "telesurveillance.rappels.consulter";
    private static final String ORGANISATION_CONSULTER = "organisation.organisation.consulter";
    private static final String POINTS_DE_SERVICE = "organisation.points-de-service.consulter";
    /*
     * Rattachements et charge des territoires (critère 1.3) : l'administration qui tient la structure,
     * et le pilotage clinique qui répartit la charge entre les équipes.
     */
    private static final String RATTACHEMENTS_INTERVENANTS = "organisation.rattachements.gerer";
    private static final String RATTACHEMENTS_USAGERS = "usager.rattachements.gerer";
    private static final String CHARGE_DES_TERRITOIRES = "usager.charge-des-territoires.consulter";
    /*
     * Fiche usager SAD (critères 3.2 à 3.5, ADR-0026) : la lisent ceux qui lisent le registre; la
     * modifient l'inscription et l'intervenant, qui recueillent adresses et contacts; les consignes de
     * sécurité se donnent par l'intervenant qui constate le risque et par le pilotage clinique.
     */
    private static final String FICHES_CONSULTER = "usager.fiches.consulter";
    private static final String FICHES_MODIFIER = "usager.fiches.modifier";
    /* US-642 (ADR-0244) : inviter l'usager ou un proche au portail, pour qui tient la fiche. */
    private static final String INVITER_AU_PORTAIL = "usager.comptes.inviter";
    private static final String CONSIGNES_CONSULTER = "usager.consignes.consulter";
    private static final String CONSIGNES_GERER = "usager.consignes.gerer";
    /*
     * Chronologie et historique du dossier (critères 3.4 et 3.6, ADR-0042) : ceux qui lisent le dossier de
     * santé — l'intervenant et le pilotage clinique. Chaque rubrique garde en plus sa propre permission.
     */
    private static final String CHRONOLOGIE = "usager.chronologie.consulter";
    /*
     * Export complet du dossier (critère 3.8, ADR-0054) : une extraction nominative de tout ce qu'on peut lire,
     * confiée au seul pilotage clinique par défaut. L'établissement l'accorde à d'autres rôles s'il le décide.
     */
    private static final String EXPORT_DU_DOSSIER = "usager.dossier.exporter";
    /*
     * Demandes de services (critères 2.1 à 2.5, ADR-0029) : l'inscription reçoit les demandes et lit la
     * file et les listes; l'intervenant et le pilotage clinique les traitent, les orientent et tiennent
     * les listes d'attente.
     */
    private static final String DEMANDES_CONSULTER = "demandes.demandes.consulter";
    private static final String DEMANDES_RECEVOIR = "demandes.demandes.recevoir";
    private static final String LISTES_CONSULTER = "demandes.listes-d-attente.consulter";
    private static final List<String> DEMANDES = List.of(DEMANDES_CONSULTER, DEMANDES_RECEVOIR,
            "demandes.demandes.traiter", "demandes.orientations.gerer", LISTES_CONSULTER,
            "demandes.listes-d-attente.gerer");

    /**
     * Plans d'intervention (critères 4.2 et 4.11, ADR-0030) : les lisent ceux qui lisent le dossier de
     * santé — l'intervenant et le pilotage clinique —; les rédige l'intervenant, qui consigne au dossier.
     */
    private static final String PLANS_CONSULTER = "dossier-sante.plans.consulter";
    private static final String PLANS_REDIGER = "dossier-sante.plans.rediger";
    /*
     * Pièces jointes au dossier (critère 3.7, ADR-0061) : les lisent ceux qui lisent le dossier — l'intervenant et le
     * pilotage clinique —; les dépose et les retire l'intervenant, qui consigne au dossier.
     */
    private static final String PIECES_CONSULTER = "dossier-sante.pieces-jointes.consulter";
    private static final String PIECES_DEPOSER = "dossier-sante.pieces-jointes.deposer";
    /*
     * Signature des documents cliniques (critère 4.8, ADR-0041) : l'intervenant signe ce qu'il rédige; il
     * cosigne et approuve, comme le pilotage clinique, quand la règle exige un rôle qu'il tient — c'est le
     * rôle exigé, vérifié par le domaine, qui décide, non la permission seule. L'administration configure
     * les règles.
     */
    private static final String SIGNATURES_CONSULTER = "dossier-sante.signatures.consulter";
    private static final String SIGNATURES_SIGNER = "dossier-sante.signatures.signer";
    private static final List<String> SIGNATURES_DECIDER = List.of(SIGNATURES_CONSULTER,
            "dossier-sante.signatures.cosigner", "dossier-sante.signatures.approuver");
    /*
     * Horaires et absences (critère 5.1, ADR-0033) : chacun lit son horaire et déclare ses absences; le
     * pilotage clinique voit la semaine de ses équipes et gère leurs horaires, exceptions et absences.
     */
    private static final List<String> MON_HORAIRE = List.of("horaires.mon-horaire.consulter",
            "horaires.absences.declarer");
    private static final List<String> HORAIRES_DES_EQUIPES = List.of("horaires.equipe.consulter",
            "horaires.horaires.gerer");
    /*
     * Planification et agenda (critères 5.2, 5.3 et 5.8, ADR-0040) : l'intervenant lit son agenda et peut
     * recevoir une intervention planifiée; le pilotage clinique planifie, assigne, voit l'agenda de ses
     * équipes et reconnaît les compétences des intervenants.
     */
    private static final List<String> MON_AGENDA = List.of("planification.agenda.consulter",
            "planification.interventions.realiser");
    private static final List<String> PLANIFICATION_DES_EQUIPES = List.of("planification.equipe.consulter",
            "planification.interventions.planifier", "planification.competences.gerer",
            // Continuité (ADR-0044) : remplacer, suspendre et reprendre, transférer une charge — plans confiés et
            // suivis réattribués compris (ADR-0058), sans rédiger les plans ni gérer le cycle de vie des suivis.
            "planification.continuite.gerer", "dossier-sante.plans.confier", "prise-en-charge.suivis.reattribuer",
            // US-585 (ADR-0184) : lever un conflit bloquant par une dérogation motivée, consignée et journalisée.
            "planification.conflits.deroger");
    /*
     * Services rendus (critères 7.1 à 7.6, ADR-0043) : l'intervenant confirme ce qu'il a rendu et en propose
     * la correction; le pilotage saisit a posteriori, approuve les corrections des autres et suit les écarts.
     */
    private static final List<String> MES_SERVICES_RENDUS = List.of("services-rendus.services.consulter",
            "services-rendus.services.confirmer", "services-rendus.corrections.proposer",
            // ADR-0103 : faire signer l'usager, confirmer géolocalisé; offerts seulement si l'établissement les active.
            "services-rendus.services.recueillir-la-signature-de-l-usager",
            "services-rendus.services.confirmer-par-geolocalisation");
    /*
     * Tournée hors ligne (critères 6.4, 6.8 et 6.9, ADR-0050) : l'intervenant télécharge sa tournée et
     * synchronise ce qu'il a saisi sans réseau; chaque saisie rejouée exige en plus sa propre permission.
     */
    private static final List<String> MA_TOURNEE = List.of("terrain.tournee.consulter",
            "terrain.saisies.synchroniser");
    /*
     * Réconciliation des saisies de terrain en conflit (critère 6.9, ADR-0084) : l'équipe de la visite, intervenants
     * et pilotage; appliquer exige en plus les droits du module qui reçoit la saisie.
     */
    private static final String RECONCILIER_LES_SAISIES = "terrain.saisies.reconcilier";
    private static final List<String> SERVICES_RENDUS_DES_EQUIPES = List.of("services-rendus.services.consulter",
            "services-rendus.services.saisir", "services-rendus.corrections.proposer",
            "services-rendus.corrections.approuver", "services-rendus.ecarts.consulter",
            // ADR-0103 : consigner l'appel de confirmation; offert seulement si l'établissement l'active.
            "services-rendus.services.consigner-un-appel-de-confirmation",
            // Lot E5 (critères 5.6 et 3.5, ADR-0051) : le suivi des interventions de ses équipes.
            "services-rendus.interventions.suivre");
    /*
     * Charges de travail et charges de cas (critères 5.9 et 5.10, ADR-0045) : le pilotage lit la charge de ses
     * équipes et attribue les usagers aux intervenants.
     */
    private static final List<String> CHARGES_DES_EQUIPES = List.of("charges.travail.consulter",
            "charges.cas.consulter", "charges.cas.attribuer");
    /*
     * Partenaires et mandats (critères 8.1 à 8.6, ADR-0047) : l'intervenant lit le répertoire pour orienter, et
     * suit avec le pilotage les mandats de ses équipes; le pilotage et l'administration tiennent le répertoire;
     * seule l'administration, qui tient les comptes, en rattache un à un partenaire.
     */
    private static final String REPERTOIRE_CONSULTER = "partenaires.repertoire.consulter";
    private static final String REPERTOIRE_GERER = "partenaires.repertoire.gerer";
    private static final List<String> MANDATS_DES_PARTENAIRES = List.of("partenaires.mandats.consulter",
            "partenaires.mandats.gerer");
    private static final String APPAIRER = "objets-connectes.appareils.appairer";
    private static final String APPAREILS_CONSULTER = "objets-connectes.appareils.consulter";
    private static final String PARC_CONSULTER = "objets-connectes.parc.consulter";
    private static final String PARC_SUIVRE = "objets-connectes.parc.suivre";
    private static final String PARC_COMPTER = "objets-connectes.parc.compter";
    /* Catalogue des appareils (DYN-09) : exactement les rôles qu'admettait la porte du transport. */
    private static final String CATALOGUE = "objets-connectes.catalogue.consulter";
    private static final String QUESTIONNAIRES_CONSULTER = "questionnaires.questionnaires.consulter";
    private static final String RAPPORTS_PRODUIRE = "rapports.rapports.produire";
    private static final String RAPPORTS_CONSULTER = "rapports.rapports.consulter";
    private static final String EXTRAIRE = "rapports.donnees.extraire";
    private static final String VOLUMETRIE = "rapports.volumetrie.consulter";
    /*
     * Lot K1 (critères 11.2 à 11.4, ADR-0034). Les deux dictionnaires se lisent par qui produit ou exploite
     * des rapports et par l'administration; seul le pilotage ouvre le détail nominatif d'un indicateur et
     * partage des vues — l'extraction travaille sur des données pseudonymisées; seule l'administration
     * modifie le dictionnaire des interventions et des services, comme les référentiels qu'il complète.
     */
    private static final String DICTIONNAIRE_DE_DONNEES = "rapports.dictionnaire.consulter";
    private static final String DICTIONNAIRE_DES_INTERVENTIONS = "referentiel.dictionnaire.consulter";
    /* Critère 11.3 (ADR-0098) : le constructeur de rapports, pour qui produit des rapports — sur des vues pseudonymisées. */
    private static final String CONSTRUIRE_DES_RAPPORTS = "rapports.analytique.construire";
    /* Console d'essai des objets (DYN-09) : exactement les rôles qui ouvraient l'écran. */
    private static final String CONSOLE = "objets-connectes.console.utiliser";
    /*
     * Onglets de l'application du domicile (DYN-09) : une permission par module, portée par
     * exactement les rôles qui les ouvraient, pour qu'un rôle personnalisé puisse n'en recevoir
     * qu'une partie.
     */
    private static final List<String> DOMICILE = List.of("telesurveillance.domicile.consulter",
            "questionnaires.domicile.consulter", "communication.domicile.consulter",
            "dossier-sante.domicile.consulter", "education.domicile.consulter", "identite.domicile.consulter");

    /*
     * Actes de soin sur le dossier d'autrui (FONC-T01) : exactement le rôle codé qui les décidait
     * (AccesAuDossier). L'usager et ses proches les accomplissent à leur propre titre — identité,
     * consentement —, non par ces permissions.
     */
    private static final List<String> ACTES_DE_SOIN = List.of("communication.messages.ecrire-au-dossier",
            "communication.appels.participer", "telesurveillance.mesures.saisir-pour-autrui",
            "telesurveillance.interpretations.demander");

    public static List<ModeleDeRole> modeles() {
        return List.of(
                de(ROLE_TS_INTERVENANT, "Intervenant", true, avec(Stream.of(ACTES_DE_SOIN, DEMANDES,
                                MON_HORAIRE, MON_AGENDA, SIGNATURES_DECIDER, MES_SERVICES_RENDUS, MANDATS_DES_PARTENAIRES,
                                MA_TOURNEE)
                                .flatMap(List::stream).toList(), PROFIL, MESSAGES, ECHANGES, REPERTOIRE_CONSULTER,
                        RECONCILIER_LES_SAISIES,
                        "telesurveillance.alertes.consulter", "telesurveillance.alertes.traiter",
                        "telesurveillance.cohorte.consulter", "telesurveillance.mesures.saisir",
                        TACHES_CONSULTER, TACHES_GERER, TACHES_COMPTER, PROTOCOLES_CONSULTER, SUIVIS_GERER,
                        DOSSIER_CONSULTER, "dossier-sante.dossier.consigner", ALLERGIES,
                        "telesurveillance.interpretations.statuer", "telesurveillance.interpretations.consulter",
                        INTERVENTIONS_COMPTER, CONSENTEMENT_AIDE, USAGERS_CONSULTER, CONSENTEMENTS_GERER,
                        CONSENTEMENTS_CONSULTER, "education.fiches.consulter", FICHES_REMETTRE,
                        "communication.appels.ouvrir", APPELS_COMPTER, RAPPELS_CONSULTER, ORGANISATION_CONSULTER,
                        POINTS_DE_SERVICE, APPAIRER, APPAREILS_CONSULTER, PARC_CONSULTER, PARC_SUIVRE,
                        PARC_COMPTER, CATALOGUE, "ia-assistance.assistant.interroger", "ia-assistance.syntheses.produire",
                        "questionnaires.formulaires.remplir", QUESTIONNAIRES_CONSULTER, VOLUMETRIE, CONSOLE,
                        FICHES_CONSULTER, FICHES_MODIFIER, INVITER_AU_PORTAIL, CONSIGNES_CONSULTER, CONSIGNES_GERER,
                        PLANS_CONSULTER, PLANS_REDIGER, SIGNATURES_SIGNER, CHRONOLOGIE, PIECES_CONSULTER, PIECES_DEPOSER,
                        DEMANDER_DU_SOUTIEN)),
                de(ROLE_TS_INSCRIPTION, "Inscription", true, avec(MON_HORAIRE, PROFIL, ECHANGES, USAGERS_CONSULTER,
                        "usager.usagers.inscrire", "usager.doublons.gerer",
                        // Addenda 1, Q13 (ADR-0177) : l'import des évaluations du RSIPA, par ceux qui tiennent le
                        // registre et voient déjà les NAM qu'un essai montre.
                        "usager.rsipa.importer",
                        DEMANDES_CONSULTER, DEMANDES_RECEVOIR, LISTES_CONSULTER,
                        FICHES_CONSULTER, FICHES_MODIFIER, INVITER_AU_PORTAIL, CONSIGNES_CONSULTER,
                        CONSENTEMENTS_GERER, CONSENTEMENTS_CONSULTER, "telesurveillance.cohorte.consulter",
                        TACHES_CONSULTER, TACHES_GERER, TACHES_COMPTER, SUIVIS_GERER, "telesurveillance.suivis.inscrire",
                        ALLERGIES, CONSENTEMENT_AIDE, ORGANISATION_CONSULTER, POINTS_DE_SERVICE, RAPPELS_CONSULTER,
                        APPAIRER, APPAREILS_CONSULTER, "objets-connectes.parc.attribuer", CATALOGUE)),
                de(ROLE_TS_PILOTAGE, "Pilotage clinique", true, avec(Stream.of(DEMANDES, MON_HORAIRE,
                        HORAIRES_DES_EQUIPES, MON_AGENDA, PLANIFICATION_DES_EQUIPES, SIGNATURES_DECIDER,
                        SERVICES_RENDUS_DES_EQUIPES, CHARGES_DES_EQUIPES, MANDATS_DES_PARTENAIRES)
                        .flatMap(List::stream).toList(), PROFIL, MESSAGES, ECHANGES, "communication.echanges.animer",
                        JOURNAL, REPERTOIRE_CONSULTER, REPERTOIRE_GERER,
                        "telesurveillance.alertes.consulter", "telesurveillance.cohorte.consulter",
                        "telesurveillance.protocoles.configurer", PROTOCOLES_CONSULTER, TACHES_CONSULTER,
                        TACHES_COMPTER, "questionnaires.questionnaires.configurer", QUESTIONNAIRES_CONSULTER,
                        "questionnaires.versions.retirer",
                        ORGANISATION_CONSULTER, "organisation.organisation.gerer", POINTS_DE_SERVICE,
                        RATTACHEMENTS_INTERVENANTS, RATTACHEMENTS_USAGERS, CHARGE_DES_TERRITOIRES,
                        "education.fiches.publier", "education.fiches.consulter", FICHES_REMETTRE, DOSSIER_CONSULTER,
                        "telesurveillance.interpretations.consulter", INTERVENTIONS_COMPTER, USAGERS_CONSULTER,
                        CONSENTEMENTS_CONSULTER, "telesurveillance.rappels.regler", RAPPELS_CONSULTER, APPELS_COMPTER,
                        APPAREILS_CONSULTER, PARC_CONSULTER, PARC_COMPTER, CATALOGUE, RAPPORTS_PRODUIRE, RAPPORTS_CONSULTER,
                        EXTRAIRE, VOLUMETRIE, UTILISATION, LICENCES, CONSOLE, FICHES_CONSULTER, CONSIGNES_CONSULTER,
                        CONSIGNES_GERER, PLANS_CONSULTER, PIECES_CONSULTER, "rapports.detail.consulter", "rapports.vues.partager",
                        // Addenda 1, Q33 (ADR-0175) : les cibles de Santé Québec, fixées par le pilotage.
                        "rapports.cibles.gerer",
                        DICTIONNAIRE_DE_DONNEES, DICTIONNAIRE_DES_INTERVENTIONS, CONSTRUIRE_DES_RAPPORTS, CHRONOLOGIE,
                        EXPORT_DU_DOSSIER,
                        // ADR-0056 : le ciblage des types de plan, comme celui des formulaires.
                        "dossier-sante.plans.configurer",
                        // ADR-0063 : suivi des interfaces, reprise, lecture d'un message, changements de situation.
                        "interfaces.suivi.consulter", "interfaces.messages.reprendre", "interfaces.messages.lire",
                        "interfaces.situations.traiter",
                        // ADR-0067 : tarifs des ententes et factures des prestataires.
                        "facturation.factures.rapprocher",
                        // ADR-0110 : les formats d'import de ces factures.
                        "facturation.formats.administrer",
                        // ADR-0065 : la file des doublons d'usagers.
                        "usager.doublons.gerer",
                        // ADR-0084 : la réconciliation des saisies de terrain en conflit de ses équipes.
                        RECONCILIER_LES_SAISIES, DEMANDER_DU_SOUTIEN)),
                de(ROLE_TS_PARC, "Parc d'appareils", true, PROFIL, "objets-connectes.parc.gerer",
                        "objets-connectes.parc.attribuer", PARC_SUIVRE, PARC_CONSULTER, PARC_COMPTER, APPAIRER,
                        APPAREILS_CONSULTER, TACHES_CONSULTER, TACHES_GERER, TACHES_COMPTER, POINTS_DE_SERVICE,
                        CATALOGUE, CONSOLE),
                // Ni les compteurs de tâches ni la charge d'intervention (DYN-09) : la porte du
                // transport les refusait à l'extraction; la permission reprend ce qui s'appliquait.
                de(ROLE_TS_EXTRACTION, "Extraction", true, PROFIL, RAPPORTS_PRODUIRE, RAPPORTS_CONSULTER, EXTRAIRE,
                        VOLUMETRIE, UTILISATION, LICENCES, PARC_COMPTER, APPELS_COMPTER, DICTIONNAIRE_DE_DONNEES,
                        DICTIONNAIRE_DES_INTERVENTIONS, CONSTRUIRE_DES_RAPPORTS),
                de(ROLE_TS_ADMINISTRATION, "Administration de l'établissement", true, PROFIL, LICENCES,
                        "identite.comptes.gerer", "identite.roles.administrer", "referentiel.referentiels.administrer",
                        "plateforme.journal.consulter", "plateforme.parametres.administrer",
                        // ADR-0087 : les libellés de l'interface de l'établissement.
                        "plateforme.libelles.administrer",
                        "plateforme.gouvernance-ia.consulter", "plateforme.gouvernance-ia.choisir-moteur",
                        "plateforme.evenements-securite.consulter",
                        "plateforme.evenements-securite.observer", "plateforme.donnees.exporter",
                        "plateforme.cycles-de-vie.administrer", "plateforme.destructions.consulter", CATALOGUE,
                        CONSOLE, RATTACHEMENTS_INTERVENANTS, RATTACHEMENTS_USAGERS, CHARGE_DES_TERRITOIRES,
                        "organisation.parametres-locaux.administrer", DICTIONNAIRE_DE_DONNEES,
                        DICTIONNAIRE_DES_INTERVENTIONS, "referentiel.dictionnaire.administrer",
                        // ADR-0036 : l'approbation revient à l'administration, jamais à la personne qui a
                        // proposé (vérifié par le domaine, non par la permission).
                        "conservation.calendrier.consulter", "conservation.calendrier.administrer",
                        "conservation.gels.gerer", "conservation.epurations.proposer",
                        "conservation.epurations.approuver",
                        // ADR-0092 : la liste des dossiers archivés, le filtre « archivés » et la relecture de leur
                        // paquet, journalisée.
                        "conservation.archives.consulter",
                        // ADR-0037 : l'établissement autorise, refuse et révoque l'accès de soutien.
                        "plateforme.soutien.consulter", "plateforme.soutien.decider",
                        // ADR-0039 : règles de consignation et champs d'exercice des comptes, comme les rôles.
                        "identite.exercice.administrer",
                        // ADR-0041 : les règles de signature de l'établissement.
                        "dossier-sante.signatures.configurer",
                        // ADR-0047 : le répertoire des partenaires, et le rattachement des comptes partenaires.
                        REPERTOIRE_CONSULTER, REPERTOIRE_GERER, "partenaires.comptes.rattacher",
                        // ADR-0096 : les clients de l'API d'échange externe, sous un compte de service partenaire.
                        "partenaires.clients-externes.gerer",
                        // ADR-0141 : les règles et accès propres à chaque type de prestataire.
                        "partenaires.regles.administrer",
                        // ADR-0105 : ses demandes de soutien, et le suivi de toutes celles de l'établissement.
                        DEMANDER_DU_SOUTIEN, "plateforme.billetterie.suivre",
                        // ADR-0204 : l'espace de super-administration de l'établissement règle ses modules.
                        "plateforme.modules.activer",
                        // ADR-0128 : l'import des dossiers de démarrage (usagers et suivis), refusé à tout autre rôle.
                        "prise-en-charge.demarrage.importer",
                        /*
                         * US-635 (ADR-0240) : toute l'administration de l'application, par défaut — structure de
                         * l'établissement, réglage des rappels, formulaires et gabarits de notes, protocoles, types
                         * de plan, suivi technique des interfaces et formats de factures. Rien d'un dossier : ni la
                         * lecture d'un message d'interface (interfaces.messages.lire) ni aucune permission clinique.
                         */
                        ORGANISATION_CONSULTER, "organisation.organisation.gerer", POINTS_DE_SERVICE,
                        RAPPELS_CONSULTER, "telesurveillance.rappels.regler",
                        QUESTIONNAIRES_CONSULTER, "questionnaires.questionnaires.configurer",
                        "questionnaires.versions.retirer",
                        PROTOCOLES_CONSULTER, "telesurveillance.protocoles.configurer",
                        "dossier-sante.plans.configurer",
                        "interfaces.suivi.consulter", "interfaces.messages.reprendre",
                        "facturation.formats.administrer",
                        // US-630 (ADR-0250) : les relevés de facturation des usagers et leur détail pseudonymisé.
                        "plateforme.facturation-des-usagers.consulter"),
                de(ROLE_TS_USAGER, "Usager", false, avec(DOMICILE, PROFIL, MESSAGES, ESPACE,
                        "questionnaires.questionnaires.repondre", "telesurveillance.mesures.saisir",
                        "ia-assistance.assistant.interroger")),
                de(ROLE_TS_PROCHE, "Proche aidant", false, avec(DOMICILE, PROFIL, MESSAGES, ESPACE)),
                de(ROLE_TS_MILIEU_VIE, "Milieu de vie", true, avec(DOMICILE, PROFIL, MESSAGES, ESPACE,
                        "telesurveillance.mesures.saisir")),
                // ADR-0047 : le portail, et la confirmation des services rendus sous mandat; rien d'autre.
                de(ROLE_TS_PARTENAIRE, "Partenaire", true, PROFIL, "partenaires.portail.utiliser",
                        "services-rendus.services.confirmer-pour-un-partenaire"));
    }

    private static String[] avec(List<String> communes, String... propres) {
        return Stream.concat(communes.stream(), Arrays.stream(propres))
                .toArray(String[]::new);
    }

    @Bean
    public CatalogueDesPermissions catalogueDesPermissions(CatalogueDesModules modules) {
        return CatalogueDesPermissions.depuis(modules);
    }

    @Bean
    public ChargementDesRoles chargementDesRoles(DepotRolesDEtablissement depot, Clock horloge) {
        return new ChargementDesRoles(modeles(), depot, UUID::randomUUID, horloge);
    }

    /** Les rôles se lisent par le libellé que l'établissement leur donne, jamais par leur code. */
    @Bean
    public LibellesDesRoles libellesDesRoles(ChargementDesRoles roles) {
        return LibellesDesRoles.desRolesDeDepart(roles::charger);
    }

    @Bean
    public ResoudreLesPermissions resoudreLesPermissions(ChargementDesRoles roles,
                                                         DepotAttributionsDeRoles attributions) {
        return new ResoudreLesPermissions(roles, attributions);
    }

    @Bean
    public GererLesRoles gererLesRoles(ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                       DepotComptes comptes, CatalogueDesPermissions catalogue,
                                       DepotIncompatibilitesDePermissions incompatibilites) {
        return new GererLesRoles(roles, attributions, comptes, catalogue, incompatibilites);
    }

    /** Critère 18.8 (ADR-0082) : aucune incompatibilité n'est semée, l'organisme déclare les siennes. */
    @Bean
    public GererLaSeparationDesTaches gererLaSeparationDesTaches(ChargementDesRoles roles,
                                                                 DepotIncompatibilitesDePermissions incompatibilites,
                                                                 CatalogueDesPermissions catalogue) {
        return new GererLaSeparationDesTaches(roles, incompatibilites, catalogue);
    }

    /** Critère 18.8 (US-627, ADR-0237) : les paires de base, posées à l'inscription d'un établissement. */
    @Bean
    public PoserLesPairesDeBase poserLesPairesDeBase(ChargementDesRoles roles,
                                                     DepotIncompatibilitesDePermissions incompatibilites,
                                                     CatalogueDesPermissions catalogue, Clock horloge) {
        return new PoserLesPairesDeBase(roles, incompatibilites, catalogue, PairesDeSeparationDeBase.PAIRES, horloge);
    }

    @Bean
    public CumulDesRolesDeDepart cumulDesRolesDeDepart(ChargementDesRoles roles,
                                                       DepotIncompatibilitesDePermissions incompatibilites) {
        return new CumulDesRolesDeDepart(roles, incompatibilites);
    }

    @Bean
    public ExporterLaMatriceDesRoles exporterLaMatriceDesRoles(ChargementDesRoles roles,
                                                               DepotIncompatibilitesDePermissions incompatibilites,
                                                               CatalogueDesPermissions catalogue) {
        return new ExporterLaMatriceDesRoles(roles, incompatibilites, catalogue);
    }
}
