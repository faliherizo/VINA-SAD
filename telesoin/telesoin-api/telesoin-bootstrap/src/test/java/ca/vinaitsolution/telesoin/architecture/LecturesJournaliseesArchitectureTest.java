package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Devis 16.13 et 18.13 (lot 11, ADR-0031) — chaque lecture d'un renseignement de santé laisse une
 * trace au journal de l'établissement.
 *
 * <p>Le journal est tenu par un aspect ({@code AspectJournalisation}) qui consigne toute méthode
 * portant {@link Journalise} : un cas d'utilisation sans l'annotation ne laisse aucune trace, et
 * rien ne le signale. Cet essai en fait une règle vérifiée. Est <em>à journaliser</em> toute méthode
 * publique d'un cas d'utilisation qui reçoit un {@link ContexteAutorisation} — c'est-à-dire qu'une
 * personne déclenche — et qui :
 *
 * <ul>
 *   <li>appartient à un contexte qui tient des renseignements de santé
 *       ({@link #CONTEXTES_DE_SANTE}), qu'elle lise ou écrive;</li>
 *   <li>ou, dans tout autre contexte, désigne un usager ({@link IdentifiantUsager}).</li>
 * </ul>
 *
 * <p>Elle est en règle si elle porte {@link Journalise}, ou si <strong>tous</strong> ses appelants
 * sont eux-mêmes en règle — une lecture composée par un cas d'utilisation journalisé (les quatre
 * volets du dossier de santé, lus par {@code ConsulterLeDossierDeSante}) n'a pas à laisser quatre
 * traces de plus. Un seul appelant non journalisé, un contrôleur par exemple, et elle redevient
 * fautive. Sinon, elle figure nommément parmi les {@link #EXCEPTIONS}, avec son motif.
 *
 * <p>Refus par défaut : un contexte nouveau doit être classé avant que l'essai passe, et une
 * exception qui ne sert plus fait échouer l'essai, pour qu'elle ne survive pas à sa raison.
 */
@DisplayName("Chaque lecture d'un renseignement de santé est journalisée (devis 16.13, ADR-0031)")
class LecturesJournaliseesArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            // Les classes d'essai des modules voisins arrivent par leur archive « -tests » : leurs
            // appels ne sont pas des appelants de production.
            .withImportOption(emplacement -> !emplacement.contains("-tests.jar")
                    && !emplacement.contains("/test-classes/"))
            .importPackages("ca.vinaitsolution.telesoin");

    private static final Pattern CONTEXTE =
            Pattern.compile("^ca\\.vinaitsolution\\.telesoin\\.application\\.(\\w+)$");

    /** Contexte → les renseignements de santé qu'il tient. */
    private static final Map<String, String> CONTEXTES_DE_SANTE = Map.ofEntries(
            Map.entry("alerte", "alertes cliniques d'un usager"),
            Map.entry("analytique", "vues analytiques pseudonymisées : demandes, occurrences, services rendus, plans, "
                    + "évaluations, notes, orientations, mandats et heures autorisées de l'établissement (ADR-0222); "
                    + "constructeur de rapports, flux OData et comptes de lecture (ADR-0098)"),
            Map.entry("assistance", "questions posées à l'assistant, qui portent souvent le symptôme"),
            Map.entry("charge", "charges de travail et de cas : visites planifiées et rendues, usagers attribués à "
                    + "chaque intervenant et leur historique (ADR-0045)"),
            Map.entry("chronologie", "chronologie unifiée et historique du dossier d'un usager : notes, fiches, "
                    + "plans, demandes, interventions, consentements, santé (ADR-0042)"),
            Map.entry("cohorte", "usagers suivis et leur état"),
            Map.entry("communication", "messages, appels et rappels échangés avec un usager"),
            Map.entry("consentement", "consentements d'un usager"),
            Map.entry("conservation", "calendrier de conservation, gels désignant un usager, épuration et "
                    + "destruction des dossiers échus (ADR-0036)"),
            Map.entry("demande", "demandes de services : motif, besoins, usager visé"),
            Map.entry("demarrage", "import des dossiers de démarrage : identités rapprochées du registre, suivis "
                    + "ouverts et rapports qui désignent les fiches (ADR-0128)"),
            Map.entry("donnees", "export et destruction de toutes les données de l'établissement"),
            Map.entry("piecejointe", "pièces jointes au dossier : consultation et téléchargement journalisés (ADR-0061)"),
            Map.entry("facturation", "factures de prestataires : lignes nominatives (NAM), consultation, import et "
                    + "décision journalisés (ADR-0067)"),
            Map.entry("interfacage", "messages d'interface et changements de situation : lecture du contenu et des "
                    + "changements journalisée; tableau de suivi sans renseignement de santé (ADR-0063)"),
            Map.entry("cles", "registre du cycle de vie des clés, sans renseignement de santé; consultation journalisée "
                    + "(ADR-0060)"),
            Map.entry("dossier", "dossier de télésurveillance : mesures, alertes, suivi"),
            Map.entry("education", "fiches éducatives remises à un usager"),
            Map.entry("espaceusager", "ce que l'usager ou son proche lit de son propre dossier"),
            Map.entry("evaluation", "extraction des données d'évaluation"),
            Map.entry("interpretation", "synthèses d'aide à l'interprétation"),
            Map.entry("intervention", "notes d'intervention"),
            Map.entry("mesure", "mesures reçues"),
            Map.entry("objetconnecte", "trames reçues des objets connectés"),
            Map.entry("partenaire", "mandats confiés aux partenaires : usagers, demandes, messages et signalements "
                    + "(ADR-0047)"),
            Map.entry("plan", "plans d'intervention : problématiques, objectifs, moyens et résultats d'un usager"),
            Map.entry("planification", "interventions planifiées d'un usager : service, lieu, mode, participants "
                    + "(ADR-0040)"),
            Map.entry("questionnaire", "formulaires remplis au sujet d'un usager"),
            Map.entry("rappel", "rappels de mesures adressés à un usager et leur horaire (ADR-0166)"),
            Map.entry("servicerendu", "services rendus à un usager : statut, période, lieu, tâches, justification "
                    + "(ADR-0043)"),
            Map.entry("rapport", "rapports produits sur les données de l'établissement"),
            Map.entry("sante", "dossier de santé : problèmes, allergies, médication, consultations"),
            Map.entry("signature", "signatures, cosignatures et approbations des plans et fiches d'un usager "
                    + "(ADR-0041)"),
            Map.entry("suivi", "épisodes de suivi"),
            Map.entry("tableaubord", "file d'alertes"),
            Map.entry("tache", "tâches de suivi d'un usager"),
            Map.entry("tournee", "paquet de tournée et saisies de terrain : visites, usagers, consignes, plans, "
                    + "confirmations et notes rejouées (ADR-0050)"),
            Map.entry("usager", "registre, fiche et consignes de sécurité d'un usager"));

    /**
     * Contexte → pourquoi il ne tient aucun renseignement de santé. Ses méthodes qui désignent un
     * usager restent néanmoins soumises à la règle.
     */
    private static final Map<String, String> CONTEXTES_SANS_SANTE = Map.ofEntries(
            Map.entry("antivirus", "contrôle antivirus d'un fichier reçu : il rend un verdict, ne lit ni ne garde "
                    + "rien; les dépôts qui l'appellent sont journalisés, avec le verdict d'un refus (ADR-0094)"),
            Map.entry("compte", "compte de la personne connectée"),
            Map.entry("clientexterne", "clients de l'API d'échange externe : configuration, aucun usager; écritures et "
                    + "appels journalisés (ADR-0096)"),
            Map.entry("cyclevie", "définition des cycles de vie : configuration"),
            Map.entry("dictionnaire", "dictionnaire des interventions et des services : définitions, unités et "
                    + "correspondances de nomenclature, sans usager; ses écritures sont journalisées (ADR-0034)"),
            Map.entry("documentation", "mode d'emploi de l'application"),
            Map.entry("exercice", "règles de consignation et champs d'exercice des comptes : configuration, aucun "
                    + "usager; les écritures sont journalisées (ADR-0039)"),
            Map.entry("horaire", "horaires, exceptions et absences des intervenants : aucun usager; les "
                    + "écritures sont journalisées (ADR-0033)"),
            Map.entry("billetterie", "demandes de soutien de l'établissement et file du soutien (ADR-0105) : aucun "
                    + "usager désigné; ouverture, lectures et gestes journalisés"),
            Map.entry("travaux", "fenêtres de travaux planifiés de la plateforme et avis aux contacts des établissements "
                    + "(ADR-0187) : aucun usager; inscription et annulation journalisées"),
            Map.entry("incident", "incidents d'exploitation de la plateforme reçus d'Alertmanager (ADR-0100) : aucun "
                    + "usager ni établissement; la lecture du rapport est journalisée"),
            Map.entry("exploitation", "vue d'ensemble des établissements (ADR-0190) : état, licences, modules, "
                    + "nombre de comptes d'administration et dernier incident de chaque établissement, sans usager ni "
                    + "nom de personne; la lecture et l'export sont journalisés"),
            Map.entry("identite", "comptes, rôles et facteurs d'authentification, journalisés au titre des "
                    + "privilèges"),
            Map.entry("libelle", "libellés des écrans et des menus de l'interface : configuration, aucun usager; les "
                    + "écritures sont journalisées (ADR-0087)"),
            Map.entry("journal", "journal d'utilisation : références seulement (ADR-0013); sa consultation et son "
                    + "export sont eux-mêmes journalisés"),
            Map.entry("modele", "modèles de paramétrage"),
            Map.entry("notification", "notifications poussées au personnel (ADR-0095) : le texte est fixé par le "
                    + "sujet, sans usager ni renseignement de santé; chacun ne lit que les siennes"),
            // US-630 (ADR-0250) : des effectifs, montants et pseudonymes sans retour vers l'usager; la lecture du
            // détail par l'établissement est néanmoins journalisée (CONSULTER_LA_FACTURATION_DES_USAGERS).
            Map.entry("facturationusagers", "relevés de facturation des usagers : totaux et pseudonymes, sans "
                    + "identité ni renseignement de santé"),
            Map.entry("organisation", "territoires, points de service, équipes et paramètres locaux"),
            Map.entry("parc", "inventaire des appareils; leur attribution à un usager tombe sous la règle de "
                    + "l'identifiant d'usager"),
            Map.entry("plateforme", "modules, paramètres, gouvernance de l'IA et notes de version"),
            Map.entry("profil", "profil professionnel de la personne connectée"),
            Map.entry("protocole", "définition des protocoles, sans usager"),
            Map.entry("referentiel", "valeurs des référentiels"),
            Map.entry("securite", "registre des événements de sécurité, journalisé à part"),
            Map.entry("debit", "compteurs de quotas de requêtes (ADR-0049) : empreintes de clients et nombres, "
                    + "sans usager"),
            Map.entry("soutien", "accès de soutien de la plateforme : demandes, décisions, paramètres et journal "
                    + "lus sans l'usager concerné (ADR-0037); chaque lecture est journalisée chez l'établissement"),
            Map.entry("tenant", "registre des établissements et de leurs contrats"),
            Map.entry("volumetrie", "dénombrements agrégés"));

    private static final String CONFIGURATION = "configuration ou catalogue, sans usager ni renseignement de santé";
    private static final String DENOMBREMENT = "dénombrement agrégé, non nominatif";
    private static final String PARAMETRES_DU_LIEU = "paramètres de configuration résolus au lieu, sans renseignement "
            + "de santé";
    private static final String AVIS = "modifications à aviser au partenaire : n'en sort que la clé de l'avis (nature, "
            + "mandat ou accès, instant), sans contenu; lue au portail sous CONSULTER_LE_PORTAIL_PARTENAIRE, et par les "
            + "invitations, sans personne";
    private static final String GARDE = "garde d'accès : refuse ou laisse passer, ne rend aucune donnée";
    private static final String DEFINITION_D_INSTRUMENT = "définition d'un instrument, sans usager";
    private static final String ARCHIVAGE = "; lue aussi par l'archivage du dossier (ADR-0092), sans personne"
            + " connectée, sur une épuration dont l'approbation est journalisée";
    private static final String REGISTRE_DES_DONNEES = "registre de l'exploitation : dates, portée et empreintes, "
            + "aucune donnée de l'établissement";

    private static final String ECHANGES_D_INTERFACE = "adaptateur du journal d'interface (ADR-0135) : délègue au dépôt, "
            + "et ses appelants — moteur, suivi des interfaces — sont journalisés ou sans personne connectée";

    /** Méthode (classe.méthode) laissée sans trace → pourquoi ce n'est pas une lecture à journaliser. */
    /** ADR-0166 : mesures, alertes et synthèses versées à la chronologie quand la télésurveillance est offerte. */
    private static final String VOLET_DE_LA_CHRONOLOGIE = "volet facultatif du port de la chronologie, appelé par "
            + "ConsulterLaChronologie, qui journalise la lecture du dossier";

    private static final Map<String, String> EXCEPTIONS = Map.ofEntries(
            // US-646 (ADR-0263) : la situation de l'usager et l'avis à l'équipe servent aussi le traitement quotidien
            // des représentations, sous le contexte système; les gestes des personnes qui les appellent journalisent.
            Map.entry("SituationsDesUsagers.de", "âge et inaptitude de la fiche, lus par des gestes journalisés et par "
                    + "le traitement quotidien des représentations, qu'aucune personne ne déclenche (US-646)"),
            Map.entry("SituationsDesUsagers.geste", "horodate le geste au jour de l'établissement, sans rien lire "
                    + "du dossier (US-646)"),
            Map.entry("TachesDesAvisDeRepresentation.aviser", "ouvre la tâche de l'équipe sous le contexte système, "
                    + "appelée seulement par le traitement quotidien des représentations (US-646)"),
            // US-647 : le réseau des fusions ne rend que des identifiants de dossiers liés, sans renseignement de
            // santé; ses appelants (session, décision sur un doublon, consultation de la fusion) journalisent.
            Map.entry("LectureDuReseauDesFusions.autourDe", "lecture du réseau des fusions, appelée seulement par "
                    + "des gestes journalisés : n'en sortent que des identifiants de dossiers (US-647)"),
            Map.entry("RattacherLesServicesDeclares.rattacher", "servi au port des partenaires par la composition, "
                    + "appelé seulement par la décision sur un service déclaré, journalisée; il consigne lui-même "
                    + "RATTACHER_UN_SERVICE_DECLARE (ADR-0135)"),
            Map.entry("EchangesDInterfaceAuJournal.parProvenance", ECHANGES_D_INTERFACE),
            Map.entry("EchangesDInterfaceAuJournal.parIdentifiant", ECHANGES_D_INTERFACE),
            Map.entry("EchangesDInterfaceAuJournal.contenu", ECHANGES_D_INTERFACE),
            Map.entry("EchangesDInterfaceAuJournal.rechercher", ECHANGES_D_INTERFACE),
            Map.entry("EchangesDInterfaceAuJournal.bilan", ECHANGES_D_INTERFACE),
            Map.entry("EchangerDesMessages.vueDuMessageEnvoye", "rend à son auteur, pour la diffusion au fil ouvert, "
                    + "le seul message qu'il vient d'écrire; l'envoi est journalisé (ENVOYER_UN_MESSAGE) et aucun "
                    + "message d'autrui n'est rendu (US-633)"),
            Map.entry("NomsDesAuteursParLesDepots.nommer", "nomme les auteurs d'un fil déjà lu sous journal (fil), ou "
                    + "l'auteur seul du message qu'il vient d'envoyer (vueDuMessageEnvoye, ci-dessus) : aucun "
                    + "renseignement de santé, seulement des noms de personnes (US-633)"),
            Map.entry("MessagerieAvecLUsager.exigerPour", "garde d'une fonctionnalité retirable (US-567) : elle ne lit "
                    + "ni n'écrit rien du dossier; le cas d'utilisation qui l'appelle journalise sa lecture"),
            Map.entry("VoletsDuTelesuivi.recentes", VOLET_DE_LA_CHRONOLOGIE),
            Map.entry("VoletsDuTelesuivi.toutes", VOLET_DE_LA_CHRONOLOGIE),
            // ADR-0176 : administrations et suivi de la médication versés à la chronologie, sous les mêmes droits.
            Map.entry("SuiviDeLaMedicationALaChronologie.recentes", VOLET_DE_LA_CHRONOLOGIE),
            Map.entry("SuiviDeLaMedicationALaChronologie.toutes", VOLET_DE_LA_CHRONOLOGIE),
            Map.entry("FaitsAvecLesServicesDeclares.faits", "adaptateur du port des faits, appelé par le rapprochement "
                    + "d'une facture, lui-même journalisé (ADR-0119)"),
            Map.entry("ImporterLesDonneesDeDemarrage.format", CONFIGURATION + " : colonnes et gabarit du format de "
                    + "démarrage (ADR-0128)"),
            Map.entry("RapprocherLesFactures.formatEnVigueur", CONFIGURATION + " : nom du format d'import (ADR-0110)"),
            Map.entry("GererLesFormatsDeFacture.formats", CONFIGURATION + " : formats d'import (ADR-0110)"),
            Map.entry("RapprocherLesFactures.tarifs", CONFIGURATION + " : tarifs des ententes (ADR-0067)"),
            Map.entry("ImporterLesGrillesTarifaires.essayer", CONFIGURATION + " : essai à blanc d'une grille tarifaire, "
                    + "sans usager ni écriture (US-469)"),
            Map.entry("ImporterLesGrillesTarifaires.versions", CONFIGURATION + " : versions des grilles tarifaires "
                    + "(US-469)"),
            Map.entry("PermissionsConnuesDesComptes.detient", "permissions que les rôles d'un compte lui donnent, sans "
                    + "renseignement de santé; lues aussi par la veille planifiée de l'agenda pour trouver les "
                    + "responsables d'une équipe (ADR-0109)"),
            Map.entry("PorteursConnusDesTaches.chercher", "nom et identifiant des collègues qui gèrent les tâches, "
                    + "proposés dès trois caractères au champ « Confier à »; aucun renseignement de santé (ADR-0203)"),
            Map.entry("ProchesConnus.chercher", "nom et identifiant des proches qui ont un compte, proposés dès trois "
                    + "caractères à l'inscription d'une personne-ressource; aucun renseignement de santé (US-603)"),
            Map.entry("SuivreLesInterfaces.tableau", DENOMBREMENT + " : volumes et délais par flux (ADR-0063)"),
            Map.entry("SuivreLesInterfaces.messages", "provenance, statut et diagnostic des messages, sans leur contenu "
                    + "ni l'identifiant d'un usager (ADR-0063)"),
            Map.entry("SuivreLesInterfaces.message", "traitements d'un message et leur diagnostic, sans son contenu ni "
                    + "l'identifiant d'un usager (ADR-0063)"),
            Map.entry("SynchroniserAvecLIndexPatient.traiter", "traitement système d'un message de l'index patient : il "
                    + "écrit l'identité et ses versions à l'historique de la fiche, et le message reste au journal "
                    + "d'interface avec son traitement (ADR-0065)"),
            Map.entry("SignalerLesChangementsDeSituation.traiter", "traitement système d'un message reçu : il écrit un "
                    + "changement de situation, et le message reste au journal d'interface avec son traitement "
                    + "(ADR-0063)"),
            Map.entry("ConsulterLesCorrespondants.executer", "membres de l'équipe que l'usager peut joindre : "
                    + "noms de professionnels, rien du dossier"),
            Map.entry("EchangerDesMessages.marquerLu", "accusé de lecture : écrit une date, ne rend aucun contenu; "
                    + "la lecture du fil est journalisée (CONSULTER_LES_MESSAGES)"),
            Map.entry("HoraireDesRappels.enVigueur", CONFIGURATION),
            // Contexte « plan » classé santé après coup (e077302) : ces deux lectures ne désignent aucun usager.
            Map.entry("ConsulterLesPlansDIntervention.types", CONFIGURATION),
            // ADR-0056 : le ciblage de chaque type de plan et les valeurs offertes, sans usager; cibler est
            // journalisé (CIBLER_UN_TYPE_DE_PLAN).
            Map.entry("CiblerLesTypesDePlan.ciblages", CONFIGURATION),
            // ADR-0142 : les gabarits de plan, leur aperçu avant import et celui qu'un type suit, sans usager; l'import et
            // l'activation sont journalisés (IMPORTER_UN_GABARIT_DE_PLAN, ACTIVER_UN_GABARIT_DE_PLAN).
            Map.entry("AdministrerLesGabaritsDePlan.gabarits", CONFIGURATION),
            Map.entry("AdministrerLesGabaritsDePlan.apercu", CONFIGURATION),
            Map.entry("RedigerLesPlansDIntervention.gabaritApplicable", CONFIGURATION),
            // US-452 : les volets que la personne peut écrire, d'après sa permission et ses champs d'exercice; ne
            // nomme aucun usager.
            Map.entry("ConsulterLesVoletsPermis.executer", CONFIGURATION),
            Map.entry("DimensionsDeCiblage.offertes", "valeurs de référentiel, territoires et rôles qu'un ciblage peut "
                    + "nommer, sans usager"),
            Map.entry("ConsulterLeDictionnaireDeDonnees.lire", "description des tables et colonnes exportées, "
                    + "sans donnée (ADR-0034)"),
            Map.entry("GererLesVuesEnregistrees.lister", "paramètres des vues de rapport (filtres, tri, partage), "
                    + "sans résultat ni usager; leur enregistrement est journalisé (ENREGISTRER_UNE_VUE_DE_RAPPORT)"),
            Map.entry("GererLesCiblesDIndicateurs.consulter", "cibles de Santé Québec fixées par l'établissement "
                    + "(addenda 1, Q33; ADR-0175), sans usager; leur déclaration est journalisée "
                    + "(DECLARER_UNE_CIBLE_D_INDICATEUR)"),
            Map.entry("RedigerLesPlansDIntervention.responsables", "équipes actives et intervenants de "
                    + "l'établissement qu'un plan peut nommer : annuaire, sans usager ni contenu du dossier"),
            Map.entry("ReglerLesRappels.consulter", CONFIGURATION),
            // US-634 (ADR-0251) : le jeton technique d'un téléphone, sans rien lire ni écrire du dossier; chaque
            // appel qu'il fait sonner est journalisé à son ouverture et à l'entrée.
            Map.entry("EnregistrerUnAppareilDeSonnerie.enregistrer", "inscription du téléphone à la sonnerie : un "
                    + "jeton d'appareil, ni lu ni écrit au dossier; titre de rejoindre un appel exigé"),
            Map.entry("EnregistrerUnAppareilDeSonnerie.retirer", "retrait du jeton de son propre téléphone : rien du "
                    + "dossier n'est lu ni écrit"),
            Map.entry("PasserUnAppel.quitter", "départ d'un participant : ne lit ni n'écrit rien du dossier; "
                    + "l'entrée et la fin de l'appel sont journalisées"),
            Map.entry("PasserUnAppel.appelsOuvertsDe", "sonde des appels entrants : identifiant et état de "
                    + "l'appel, sans contenu clinique; l'ouverture et l'entrée sont journalisées"),
            Map.entry("PasserUnAppel.historique", "métadonnées d'appels (dates, durées, participants), sans "
                    + "contenu clinique; chaque appel est journalisé à l'ouverture, à l'entrée et à la fin"),
            Map.entry("PasserUnAppel.compteurs", DENOMBREMENT),
            Map.entry("SuivreUnDossierEnDirect.exigerLAbonnement", "garde d'abonnement au flux en direct d'un "
                    + "dossier ouvert : la lecture du dossier est journalisée (CONSULTER_DOSSIER)"),
            Map.entry("ConsulterLesDemandes.compteurs", DENOMBREMENT),
            Map.entry("ConduireLaFinDeContrat.consulter", REGISTRE_DES_DONNEES),
            Map.entry("ConduireLaFinDeContrat.verifierLaProduction", GARDE + "; la production est journalisée "
                    + "(EXPORTER_LES_DONNEES)"),
            Map.entry("ConsulterLesDestructions.lister", REGISTRE_DES_DONNEES),
            Map.entry("ConsulterLesDestructions.attestation", REGISTRE_DES_DONNEES),
            Map.entry("DetruireLesDonnees.lister", REGISTRE_DES_DONNEES),
            Map.entry("DetruireLesDonnees.attestation", REGISTRE_DES_DONNEES),
            Map.entry("ExporterLesDonnees.verifier", GARDE + "; l'export est journalisé (EXPORTER_LES_DONNEES)"),
            Map.entry("ExporterLesDonnees.lister", REGISTRE_DES_DONNEES),
            Map.entry("GererLesDemandesDeTransmission.lister", REGISTRE_DES_DONNEES),
            Map.entry("GererLaCleDuDestinataire.consulter", "empreinte, algorithme et date de la clé publique du "
                    + "destinataire (ADR-0083) : aucun renseignement de santé; son enregistrement est journalisé"),
            Map.entry("GererLeContenuEducatif.bibliotheque", CONFIGURATION),
            Map.entry("GererLeContenuEducatif.mesFiches", "fiches génériques lues par la personne à qui elles ont "
                    + "été remises; la remise est journalisée (REMETTRE_FICHE_EDUCATIVE)"),
            Map.entry("GererLeContenuEducatif.marquerLue", "accusé de lecture d'une fiche générique"),
            Map.entry("ConsulterMesAcces.executer", "personnes dont la personne connectée peut ouvrir l'espace : "
                    + "identités, sans renseignement de santé"),
            Map.entry("ConsulterDictionnaire.executer", "description des variables des jeux de données"),
            Map.entry("ExtraireJeuDeDonnees.verifierLAcces", GARDE + "; l'extraction est journalisée "
                    + "(EXTRAIRE_DONNEES)"),
            Map.entry("DocumenterUneIntervention.charge", DENOMBREMENT),
            // ADR-0039 : les types de note que la personne peut consigner, sans usager; la consignation qui
            // suit est journalisée (CONSIGNER_INTERVENTION).
            Map.entry("DocumenterUneIntervention.typesPermis", CONFIGURATION),
            // ADR-0057 : les gabarits de notes de l'établissement, sans usager; leur définition est journalisée
            // (DEFINIR_UN_GABARIT_DE_NOTE), et ceux proposés pour un usager le sont aussi. ADR-0219 : leurs
            // versions et leurs retraits se lisent de même; l'essai et le retrait sont journalisés.
            Map.entry("VersionsDesGabaritsDeNotes.lister", CONFIGURATION),
            Map.entry("VersionsDesGabaritsDeNotes.versions", CONFIGURATION),
            Map.entry("ConnecterUnAppareil.appairagesDe", "appareils appairés : modèle, numéro de série, état, sans "
                    + "mesure; l'appairage est journalisé (APPAIRER_APPAREIL), les trames le sont à la lecture"),
            Map.entry("ConnecterUnAppareil.lister", "appareils appairés : modèle, numéro de série, état, sans mesure"),
            Map.entry("ConsulterLeCatalogueDesAppareils.modeles", CONFIGURATION),
            Map.entry("ConsulterLeCatalogueDesAppareils.modele", CONFIGURATION),
            Map.entry("ConsulterLeCatalogueDesAppareils.exigerLaConsultation", GARDE),
            Map.entry("RedigerQuestionnaire.referentielsUtilisables", DEFINITION_D_INSTRUMENT),
            Map.entry("RedigerQuestionnaire.series", DEFINITION_D_INSTRUMENT),
            Map.entry("RedigerQuestionnaire.typesDeQuestion", DEFINITION_D_INSTRUMENT),
            Map.entry("RedigerQuestionnaire.provenances", DEFINITION_D_INSTRUMENT),
            Map.entry("RedigerQuestionnaire.consulter", DEFINITION_D_INSTRUMENT),
            Map.entry("RedigerQuestionnaire.lister", DEFINITION_D_INSTRUMENT),
            Map.entry("RedigerQuestionnaire.versions", DEFINITION_D_INSTRUMENT),
            Map.entry("RemplirUnFormulaire.offerts", CONFIGURATION),
            // ADR-0034 : description des colonnes du schéma, et paramètres de vues sans résultat (le rapport,
            // recalculé à l'ouverture, est lui-même journalisé).
            Map.entry("ProduireUnRapport.catalogue", CONFIGURATION),
            Map.entry("TenirLeProfilMedicamenteux.chercherUnProduit", "recherche au catalogue des produits, sans "
                    + "usager"),
            Map.entry("PorteeDuDossier.exigerLAcces", GARDE),
            // ADR-0092 : les sources du dossier sont lues aussi par l'archivage, sans personne connectée; l'épuration
            // qui l'ordonne est journalisée à son approbation (APPROUVER_UNE_EPURATION).
            Map.entry("ConsentementsAuDossier.estLisible", GARDE + ARCHIVAGE),
            Map.entry("DemandesAuDossier.estLisible", GARDE + ARCHIVAGE),
            Map.entry("FichesAuDossier.estLisible", GARDE + ARCHIVAGE),
            Map.entry("InterventionsAuDossier.estLisible", GARDE + ARCHIVAGE),
            Map.entry("NotesAuDossier.estLisible", GARDE + ARCHIVAGE),
            Map.entry("PlansAuDossier.estLisible", GARDE + ARCHIVAGE),
            // ADR-0178 : la garde des partenaires des plans au dossier, et celle qu'elle emprunte au module des plans.
            Map.entry("PartenairesDesPlansAuDossier.estLisible", GARDE + ARCHIVAGE),
            Map.entry("PlansOuvertsAuxPartenaires.plansLisibles", GARDE + ARCHIVAGE),
            Map.entry("ConsignesEnVigueurDeLaFiche.de", "consignes en vigueur lues par la chronologie" + ARCHIVAGE),
            Map.entry("GererLesConsignesDeSecurite.enVigueurPour", "consignes en vigueur lues par la chronologie"
                    + ARCHIVAGE),
            Map.entry("PorteeDuDossier.exiger", GARDE),
            // ADR-0197 : la borne territoriale, appelée par PorteeDuDossier.exiger — une garde, non un cas.
            Map.entry("BorneTerritorialeParReglage.exiger", GARDE),
            Map.entry("GererLesTaches.compteurs", DENOMBREMENT),
            Map.entry("ConsulterLaChargeDesTerritoires.consulter", DENOMBREMENT),
            // US-613 (ADR-0214) : les paramètres d'un module au lieu d'une équipe, d'une intervenante ou d'un usager;
            // l'usager n'y sert qu'à trouver son territoire, et le cas qui les lit journalise son propre acte.
            Map.entry("ParametresAuLieu.deLEquipe", PARAMETRES_DU_LIEU),
            Map.entry("ParametresAuLieu.deLIntervenant", PARAMETRES_DU_LIEU),
            Map.entry("ParametresAuLieu.deLUsager", PARAMETRES_DU_LIEU),
            Map.entry("ParametresAuLieu.desUsagers", PARAMETRES_DU_LIEU),
            Map.entry("GererLesUsagers.colonnesDImport", "description du format d'import"),
            // ADR-0047 : ports que le module des partenaires sert aux demandes et aux services rendus; l'appelant
            // exige la permission et journalise son propre acte.
            Map.entry("PartenairesPourLesAutresModules.destinataire", "nom, statut et services couverts d'un "
                    + "partenaire, sans usager; l'orientation qui le lit est journalisée (ORIENTER_UNE_DEMANDE)"),
            Map.entry("PartenairesPourLesAutresModules.mandatsDeLaPersonne", "demandes et dates des mandats de la "
                    + "personne, sans contenu; la confirmation qui les lit est journalisée (CONSULTER_UN_SERVICE_RENDU)"),
            Map.entry("GererLeParc.chezLUsager", "appareils prêtés : modèle et numéro de série, sans mesure; "
                    + "l'attribution est journalisée (ADMINISTRER_LE_PARC)"),
            // US-617 (ADR-0218) : les sources des avis au partenaire sont lues au portail, journalisé, et aussi par le
            // traitement périodique des invitations (ADR-0059), sous le contexte système, sans personne connectée.
            Map.entry("AvisDesDemandesConfiees.modifications", AVIS),
            Map.entry("AvisDesPiecesDeposees.modifications", AVIS),
            Map.entry("AvisDesPiecesPartagees.modifications", AVIS),
            Map.entry("AvisDesPlansPartages.modifications", AVIS),
            Map.entry("AvisDesServicesDeclares.modifications", AVIS),
            Map.entry("PlansOuvertsAuxPartenaires.pourLePortail", AVIS + "; du plan, seule la date d'entrée en "
                    + "vigueur est gardée"));

    private static Optional<String> contexteDe(JavaClass classe) {
        Matcher correspondance = CONTEXTE.matcher(classe.getPackageName());
        return correspondance.matches() ? Optional.of(correspondance.group(1)) : Optional.empty();
    }

    private static Stream<JavaClass> casDUtilisation() {
        return CLASSES.stream()
                .filter(classe -> contexteDe(classe).isPresent())
                .filter(classe -> classe.getModifiers().contains(JavaModifier.PUBLIC))
                .filter(classe -> !classe.isInterface() && !classe.isRecord() && !classe.isEnum()
                        && !classe.isAnnotation() && classe.isTopLevelClass());
    }

    private static boolean recoitUnContexte(JavaMethod methode) {
        return methode.getRawParameterTypes().stream().anyMatch(type -> type.isEquivalentTo(ContexteAutorisation.class));
    }

    private static boolean designeUnUsager(JavaMethod methode) {
        return methode.getRawParameterTypes().stream().anyMatch(type -> type.isEquivalentTo(IdentifiantUsager.class));
    }

    /** Méthodes publiques qu'une personne déclenche et que la règle couvre. */
    private static Stream<JavaMethod> methodesSoumises() {
        return casDUtilisation().flatMap(classe -> classe.getMethods().stream())
                .filter(methode -> methode.getModifiers().contains(JavaModifier.PUBLIC))
                .filter(methode -> !methode.getModifiers().contains(JavaModifier.STATIC))
                .filter(LecturesJournaliseesArchitectureTest::recoitUnContexte)
                .filter(methode -> CONTEXTES_DE_SANTE.containsKey(contexteDe(methode.getOwner()).orElseThrow())
                        || designeUnUsager(methode));
    }

    private static String cle(JavaCodeUnit methode) {
        return methode.getOwner().getSimpleName() + "." + methode.getName();
    }

    /** Les accès à la méthode, et à la méthode d'interface qu'elle réalise : on l'appelle souvent par son port. */
    private static Set<JavaCodeUnit> appelants(JavaMethod methode) {
        String[] parametres = methode.getRawParameterTypes().stream().map(JavaClass::getName).toArray(String[]::new);
        Stream<JavaMethod> declarations = Stream.concat(Stream.of(methode),
                methode.getOwner().getAllRawInterfaces().stream()
                        .map(port -> port.tryGetMethod(methode.getName(), parametres))
                        .flatMap(Optional::stream));
        return declarations.flatMap(declaration -> declaration.getAccessesToSelf().stream())
                .map(acces -> acces.getOrigin())
                .collect(Collectors.toSet());
    }

    /** Journalisée, ou appelée seulement par du code qui l'est (cycles exclus). */
    private static boolean enRegle(JavaCodeUnit unite, Set<JavaCodeUnit> parcourues) {
        if (unite.isAnnotatedWith(Journalise.class)) {
            return true;
        }
        if (!(unite instanceof JavaMethod methode) || !parcourues.add(unite)) {
            return false;
        }
        Set<JavaCodeUnit> appelants = appelants(methode);
        return !appelants.isEmpty() && appelants.stream().allMatch(appelant -> enRegle(appelant, parcourues));
    }

    private static SortedSet<String> fautives() {
        return methodesSoumises()
                .filter(methode -> !enRegle(methode, new HashSet<>()))
                .map(LecturesJournaliseesArchitectureTest::cle)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    @DisplayName("chaque contexte applicatif est classé : renseignements de santé ou non, avec son motif")
    void contextesClasses() {
        SortedSet<String> contextes = casDUtilisation().map(classe -> contexteDe(classe).orElseThrow())
                .collect(Collectors.toCollection(TreeSet::new));
        SortedSet<String> nonClasses = new TreeSet<>(contextes);
        nonClasses.removeAll(CONTEXTES_DE_SANTE.keySet());
        nonClasses.removeAll(CONTEXTES_SANS_SANTE.keySet());
        Set<String> enDouble = new TreeSet<>(CONTEXTES_DE_SANTE.keySet());
        enDouble.retainAll(CONTEXTES_SANS_SANTE.keySet());
        SortedSet<String> perimes = new TreeSet<>(CONTEXTES_DE_SANTE.keySet());
        perimes.addAll(CONTEXTES_SANS_SANTE.keySet());
        perimes.removeAll(contextes);

        assertThat(nonClasses).as("contextes à classer").isEmpty();
        assertThat(enDouble).as("contextes classés deux fois").isEmpty();
        assertThat(perimes).as("contextes classés qui n'existent plus").isEmpty();
    }

    @Test
    @DisplayName("chaque lecture ou écriture d'un renseignement de santé porte @Journalise, ou figure parmi les "
            + "exceptions motivées")
    void lecturesJournalisees() {
        SortedSet<String> nonExceptees = fautives();
        nonExceptees.removeAll(EXCEPTIONS.keySet());

        assertThat(methodesSoumises().count()).as("le périmètre n'est pas vide").isGreaterThan(100);
        assertThat(nonExceptees).as("cas d'utilisation sans trace au journal").isEmpty();
    }

    @Test
    @DisplayName("une exception qui ne correspond plus à une méthode laissée sans trace fait échouer l'essai")
    void exceptionsVivantes() {
        SortedSet<String> perimees = new TreeSet<>(EXCEPTIONS.keySet());
        perimees.removeAll(fautives());

        assertThat(perimees).as("exceptions sans objet").isEmpty();
        assertThat(EXCEPTIONS.values()).allSatisfy(motif -> assertThat(motif).isNotBlank());
    }

    @Test
    @DisplayName("une lecture composée n'est en règle que si tous ses appelants le sont")
    void compositionVerifiee() {
        SortedMap<String, Boolean> volets = new TreeMap<>();
        methodesSoumises().filter(methode -> methode.getOwner().getPackageName().endsWith(".sante"))
                .filter(methode -> methode.getName().equals("consulter"))
                .forEach(methode -> volets.put(cle(methode), enRegle(methode, new HashSet<>())));

        assertThat(volets).as("les quatre volets, lus par le dossier de santé journalisé")
                .containsOnlyKeys("TenirLaListeDesProblemes.consulter", "TenirLeProfilMedicamenteux.consulter",
                        "TenirLesAllergies.consulter", "TenirLesConsultations.consulter")
                .containsValues(true)
                .doesNotContainValue(false);
    }

    @Test
    @DisplayName("@Journalise n'est posée que sur une méthode qui reçoit le contexte : sans lui, l'aspect "
            + "n'écrit rien")
    void journaliseAvecUnContexte() {
        SortedSet<String> sansContexte = casDUtilisation().flatMap(classe -> classe.getMethods().stream())
                .filter(methode -> methode.isAnnotatedWith(Journalise.class))
                .filter(methode -> !recoitUnContexte(methode))
                .map(LecturesJournaliseesArchitectureTest::cle)
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(sansContexte).as("annotations sans effet").isEmpty();
    }

    @Test
    @DisplayName("un point d'entrée HTTP ne lit aucun dépôt : il passe par un cas d'utilisation, qui journalise")
    void pointsDEntreeParLesCasDUtilisation() {
        SortedSet<String> lecturesDirectes = CLASSES.stream()
                .filter(classe -> classe.getPackageName().equals("ca.vinaitsolution.telesoin.infrastructure.web"))
                .flatMap(classe -> classe.getFields().stream())
                .filter(champ -> champ.getRawType().getPackageName().startsWith("ca.vinaitsolution.telesoin.domain"))
                .filter(champ -> champ.getRawType().getSimpleName().startsWith("Depot"))
                .map(JavaField::getFullName)
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(lecturesDirectes).as("contrôleurs branchés sur un dépôt").isEmpty();
    }
}
