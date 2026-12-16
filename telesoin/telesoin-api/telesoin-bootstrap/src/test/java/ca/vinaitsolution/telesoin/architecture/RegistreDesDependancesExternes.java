package ca.vinaitsolution.telesoin.architecture;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Le registre des dépendances externes de Télésoin (US-651, ADR-0266) : pour chaque adaptateur sortant de
 * l'infrastructure, le système tiers qu'il joint, le port qu'il tient, la suite de contrat de ce port, les doublures
 * qui le remplacent dans les essais et sur la démonstration OVH, et l'accès réel qui reste à obtenir (⛔).
 *
 * <p>Les classes sont nommées par leur nom simple (ou {@code Englobante.Imbriquee}) : contrats et doublures vivent dans
 * les sources d'essai, souvent en visibilité de paquet, hors de portée d'une référence de classe. L'essai
 * {@link DependancesExternesArchitectureTest} résout chaque nom, et échoue sur un nom introuvable ou ambigu : un
 * renommage ne laisse pas d'entrée orpheline.
 *
 * <p>Une <strong>doublure</strong> est soit une classe (implantation du port, simulateur de protocole, banc qui lance
 * un conteneur), soit une image de conteneur épinglée par l'exécuteur du contrat. Le ⛔ ne désigne que l'accès réel —
 * compte, entente, identifiants de l'organisme —, jamais une fonction impossible à démontrer.
 *
 * <p>Ce document est le pendant exécutable de l'inventaire
 * {@code docs/XX977349-261102/analyse/02_architecture/16_doublures_et_produits_vina.md}, § 8.
 */
final class RegistreDesDependancesExternes {

    /**
     * Adaptateurs dont le contrat n'est joué que contre la doublure : la suite porte sur le comportement d'un modèle de
     * langage (orienter vers l'équipe, refuser une question de soin, ne rien inventer), qu'une réponse préparée d'avance
     * ne prouverait pas. La liste ne fait que se résorber; une lacune comblée en sort (essai {@code lacunesBornees}).
     */
    static final Set<String> LACUNES_ADMISES = Set.of("AssistantClaude", "InterpreteCliniqueClaude");

    private static final String LACUNE_MODELE = "contrat joué contre la doublure locale seulement : Ollama sert l'API "
            + "Messages mais y ignore la sortie structurée (output_config.format), donc aucune réponse conforme n'en "
            + "revient; l'adaptateur y est éprouvé pour son protocole et son indisponibilité "
            + "(AdaptateursAnthropicSurOllamaTest), et contre un serveur local pour la conversion (ADR-0270)";

    private static final String OLLAMA_ROLE = "petit modèle de langage réel servi par Ollama en conteneur (ADR-0270)";

    private static final String MAILPIT = "axllent/mailpit";
    private static final String MAILPIT_ROLE = "Mailpit, la boîte de démonstration (docker-compose.courriel.yml, "
            + "démo OVH — ADR-0265)";
    private static final String RELAIS_SMTP = "⛔ relais SMTP de l'établissement : hôte, compte et adresse d'expédition";

    private RegistreDesDependancesExternes() {
    }

    /** Une dépendance externe, vue par l'un de ses ports. */
    record Dependance(String systeme, String adaptateur, String port, String contrat, List<Doublure> doublures,
                      String accesReel, Optional<String> lacune) {

        Dependance {
            doublures = List.copyOf(doublures);
        }
    }

    /** Ce qui remplace le système réel : une classe, ou une image de conteneur. */
    record Doublure(String classe, String image, String role) {

        static Doublure classe(String classe, String role) {
            return new Doublure(classe, null, role);
        }

        static Doublure image(String image, String role) {
            return new Doublure(null, image, role);
        }

        boolean estUnConteneur() {
            return image != null;
        }

        @Override
        public String toString() {
            return (estUnConteneur() ? "image " + image : classe) + " (" + role + ")";
        }
    }

    /**
     * Une classe qui appelle hors du processus sans être un adaptateur de port : elle sert un adaptateur déclaré
     * ({@code rattachement}), écoute un appel entrant, ou relie à un composant que l'exploitation héberge.
     */
    record Auxiliaire(String classe, Optional<String> rattachement, String motif) {
    }

    private static Dependance dependance(String systeme, String adaptateur, String port, String contrat,
                                         String accesReel, Doublure... doublures) {
        return new Dependance(systeme, adaptateur, port, contrat, List.of(doublures), accesReel, Optional.empty());
    }

    private static Dependance avecLacune(String systeme, String adaptateur, String port, String contrat,
                                         String accesReel, Doublure... doublures) {
        return new Dependance(systeme, adaptateur, port, contrat, List.of(doublures), accesReel,
                Optional.of(LACUNE_MODELE));
    }

    private static Auxiliaire sert(String classe, String adaptateur, String motif) {
        return new Auxiliaire(classe, Optional.of(adaptateur), motif);
    }

    private static Auxiliaire horsPort(String classe, String motif) {
        return new Auxiliaire(classe, Optional.empty(), motif);
    }

    static List<Dependance> dependances() {
        return List.of(
                dependance("Antivirus (clamd)", "AnalyseurClamAv", "AnalyseurDeFichiers",
                        "ContratDeLAnalyseurDeFichiers", "⛔ produit et mise à jour des signatures retenus par "
                                + "l'organisme (D-11)",
                        Doublure.classe("AnalyseurDeFichiersSimule", "double du port, EICAR reconnu"),
                        Doublure.image("clamav/clamav", "clamd réel en conteneur, pile de démonstration")),
                avecLacune("Fournisseur d'IA distant (API Messages)", "AssistantClaude", "AssistantConversationnel",
                        "ContratDAssistantTest", "⛔ fournisseur retenu, entente et clé (aucun par défaut)",
                        Doublure.classe("AssistantLocal", "assistant local sans modèle, celui de la démonstration")),
                dependance("Moteur d'IA au protocole ouvert", "AssistantOuvert", "AssistantConversationnel",
                        "ContratDAssistantTest", "⛔ moteur retenu par l'organisme (aucun par défaut)",
                        Doublure.classe("AssistantLocal", "assistant local sans modèle, celui de la démonstration"),
                        Doublure.classe("MoteurOllamaDEssai", OLLAMA_ROLE)),
                dependance("Moteur d'IA au protocole ouvert", "GuideOuvert", "GuideDeLApplication",
                        "ContratDuGuideTest", "⛔ moteur retenu par l'organisme (aucun par défaut)",
                        Doublure.classe("GuideLocal", "guide local par recherche dans l'aide"),
                        Doublure.classe("MoteurOllamaDEssai", OLLAMA_ROLE)),
                avecLacune("Fournisseur d'IA distant (API Messages)", "InterpreteCliniqueClaude", "InterpreteClinique",
                        "ContratDeLInterpreteClinique", "⛔ fournisseur retenu, entente et clé (aucun par défaut)",
                        Doublure.classe("InterpreteCliniqueLocal", "lecture locale par règles, sans modèle")),
                dependance("Coffre de clés OpenBao", "ServiceDeClesOpenBao", "ServiceDeCles", "ContratDuServiceDeCles",
                        "aucun : coffre auto-hébergé (ADR-0161)",
                        Doublure.classe("ServiceDeClesEnMemoire", "double du port"),
                        Doublure.classe("SimulateurOpenBao", "simulateur du dialogue transit et AppRole"),
                        Doublure.classe("CoffreDeClesOpenBaoDEssai", "OpenBao réel en conteneur, démo OVH")),
                dependance("Azure Key Vault", "ServiceDeClesAzureKeyVault", "ServiceDeCles", "ContratDuServiceDeCles",
                        "⛔ abonnement Azure de production et coffre de l'organisme (E-12, QR-19)",
                        Doublure.classe("ServiceDeClesEnMemoire", "double du port"),
                        Doublure.image("nagyesta/lowkey-vault", "émulateur Lowkey Vault, bac à sable")),
                dependance("Relais SMTP (avis aux partenaires)", "CourrierDesPartenairesSmtp", "CourrierDesPartenaires",
                        "ContratDuCourrierDesPartenaires", RELAIS_SMTP,
                        Doublure.classe("RelaisDEssai", "relais SMTP d'essai, en mémoire"),
                        Doublure.image(MAILPIT, MAILPIT_ROLE)),
                dependance("Relais SMTP (invitations au portail)", "MessagerieDesInvitationsParCourriel",
                        "MessagerieDesInvitations", "ContratDeLaMessagerieDesInvitations", RELAIS_SMTP,
                        Doublure.classe("RelaisDEssai", "relais SMTP d'essai, en mémoire"),
                        Doublure.image(MAILPIT, MAILPIT_ROLE)),
                dependance("Fournisseur de textos (SMS)", "MessagerieDesInvitationsParTextoSimule",
                        "MessagerieDesInvitations", "ContratDeLaMessagerieDesInvitations",
                        "⛔ fournisseur de textos de l'organisme : entente, compte et numéro d'expéditeur (US-644); "
                                + "l'adaptateur réel se branche sur le même port et le même contrat",
                        Doublure.classe("RelaisDEssai", "relais SMTP d'essai, en mémoire"),
                        Doublure.image(MAILPIT, "texto simulé remis à Mailpit, démo OVH (ADR-0265)")),
                dependance("Relais SMTP (notifications)", "PasserelleCourrielSmtp", "PasserelleDEnvoi",
                        "ContratDeLaPasserelleDEnvoi", RELAIS_SMTP,
                        Doublure.classe("RelaisDEssai", "relais SMTP d'essai, en mémoire"),
                        Doublure.image(MAILPIT, MAILPIT_ROLE)),
                dependance("Relais SMTP (avis de travaux)", "CourrierDesTravauxSmtp", "CourrierDesTravaux",
                        "ContratDuCourrierDesTravaux", RELAIS_SMTP,
                        Doublure.classe("RelaisDEssai", "relais SMTP d'essai, en mémoire"),
                        Doublure.image(MAILPIT, MAILPIT_ROLE)),
                dependance("Azure Blob Storage (pièces)", "EntrepotDeDocumentsAzureBlob", "EntrepotDeDocuments",
                        "ContratDeLEntrepotDeDocuments", "⛔ compte de stockage Azure de production (E-10, QR-19)",
                        Doublure.classe("EntrepotDeDocumentsEnMemoire", "double du port"),
                        Doublure.classe("BacASableAzurite", "émulateur Azurite en conteneur")),
                dependance("Stockage objet S3 (pièces)", "EntrepotDeDocumentsS3", "EntrepotDeDocuments",
                        "ContratDeLEntrepotDeDocuments", "aucun : MinIO auto-hébergé sur la démo OVH (ADR-0161)",
                        Doublure.classe("EntrepotDeDocumentsEnMemoire", "double du port"),
                        Doublure.classe("SimulateurS3", "simulateur du dialogue S3"),
                        Doublure.classe("BacASableDHebergement", "MinIO réel en conteneur, démo OVH")),
                dependance("Dossier clinique informatisé (annuaire FHIR R4)", "AnnuaireFhirDossierClinique",
                        "AnnuaireDossierClinique", "ContratDeLAnnuaireDuDossierClinique",
                        "⛔ point d'entrée FHIR du DCI de l'organisme (E-04)",
                        Doublure.classe("ServeurFhirLocal", "serveur FHIR local à réponses fixées"),
                        Doublure.image("hapiproject/hapi", "HAPI FHIR JPA, docker-compose.dossier-clinique.yml")),
                dependance("Serveur de dépôt SFTP (I-CLSC, sortant)", "DepotDeFichiersSftp", "DepotDeFichiers",
                        "ContratDuDepotDeFichiers", "⛔ serveur, compte et clé d'hôte de l'organisme (E-01)",
                        Doublure.classe("ServeurSftpEmbarque", "serveur SFTP embarqué (Apache MINA SSHD)")),
                dependance("Serveur de dépôt SFTP (I-CLSC, entrant)", "SourceDeFichiersSftp", "SourceDeFichiers",
                        "ContratDeLaSourceDeFichiers", "⛔ serveur, compte et clé d'hôte de l'organisme (E-01)",
                        Doublure.classe("ServeurSftpEmbarque", "serveur SFTP embarqué (Apache MINA SSHD)"),
                        Doublure.classe("ReceptionICLSCEnMemoire", "double du port")),
                dependance("Systèmes HL7 v2 du réseau (MLLP : DCI, index patient)", "EmetteurMllp", "EmetteurHl7",
                        "ContratDeLEmetteurHl7", "⛔ points d'entrée MLLP/TLS du DCI et de l'index régional (E-02, E-04)",
                        Doublure.classe("IndexPatientSimule", "double du port"),
                        Doublure.classe("RecepteurMllpDEssai", "récepteur MLLP à accusé réglable"),
                        Doublure.image("vina-index-patient", "produit VINA, docker-compose.index-patient.yml")),
                dependance("Azure Blob immuable (témoins du journal)", "CoffreDesAncragesAzureBlob",
                        "CoffreDesAncrages", "ContratDuCoffreDesAncrages",
                        "⛔ compte Azure à immuabilité de version (E-10, ADR-0134)",
                        Doublure.classe("JournalChaineEnMemoire", "double du port"),
                        Doublure.classe("BacASableAzurite", "émulateur Azurite en conteneur")),
                dependance("Stockage S3 à verrou (témoins du journal)", "CoffreDesAncragesS3", "CoffreDesAncrages",
                        "ContratDuCoffreDesAncrages", "aucun : MinIO auto-hébergé sur la démo OVH (ADR-0115)",
                        Doublure.classe("JournalChaineEnMemoire", "double du port"),
                        Doublure.classe("BacASableDHebergement", "MinIO à verrou COMPLIANCE en conteneur")),
                dependance("Passerelle de notifications poussées (contrat Expo Push)", "CanalExpoPush",
                        "CanalDeNotification", "ContratDuCanalDeNotification",
                        "⛔ comptes Apple Developer et Firebase de l'organisme (E-16)",
                        Doublure.classe("SimulateurExpoPush", "simulateur du contrat public"),
                        Doublure.image("vina-poussee", "produit VINA, docker-compose.poussee.yml")),
                dependance("Passerelle de notifications poussées (reçus)", "CanalExpoPush", "PasserelleDesRecus",
                        "ContratDeLaPasserelleDesRecus", "⛔ comptes Apple Developer et Firebase de l'organisme (E-16)",
                        Doublure.classe("SimulateurExpoPush", "simulateur du contrat public"),
                        Doublure.image("vina-poussee", "produit VINA, docker-compose.poussee.yml")),
                dependance("Géocodeur (Nominatim)", "GeocodeurNominatim", "Geocodeur", "ContratDuGeocodeur",
                        "aucun : Nominatim auto-hébergé (ADR-0062); ⛔ hébergement canadien de production (E-11)",
                        Doublure.classe("SimulateurNominatim", "simulateur à lieux publics de Rimouski")),
                dependance("Moteur d'itinéraires (OSRM, matrices)", "MatriceOsrm", "MatriceDeDeplacements.Calcul",
                        "ContratDuMoteurDItineraires", "aucun : OSRM auto-hébergé (ADR-0062)",
                        Doublure.classe("RoutesEnMemoire", "double à vol d'oiseau"),
                        Doublure.image("ghcr.io/project-osrm/osrm-backend", "OSRM sur le réseau de Rimouski")),
                dependance("Moteur d'itinéraires (OSRM, tracés)", "TraceOsrm", "TraceDeRoute.Calcul",
                        "ContratDuMoteurDItineraires", "aucun : OSRM auto-hébergé (ADR-0062)",
                        Doublure.classe("RoutesEnMemoire", "double à vol d'oiseau"),
                        Doublure.image("ghcr.io/project-osrm/osrm-backend", "OSRM sur le réseau de Rimouski")),
                dependance("Optimiseur de tournées (VROOM)", "OptimiseurVroom", "PlanDeRoutes.Optimiseur",
                        "ContratDeLOptimiseurDeRoutes", "aucun : VROOM auto-hébergé (ADR-0097)",
                        Doublure.image("ghcr.io/vroom-project/vroom-docker", "VROOM en conteneur, pile de "
                                + "démonstration")),
                dependance("Fournisseur d'identités OIDC (Entra ID, Keycloak, SQIN)", "FederationOidc",
                        "ProtocoleDeFederation", "ContratDuProtocoleDeFederation",
                        "⛔ locataire Entra ID de l'organisme, consentement et groupes (US-629, ADR-0249); "
                                + "entente SQIN (US-649)",
                        Doublure.classe("FournisseurOidcSimule", "fournisseur simulé, forme publique d'Entra ID v2.0"),
                        Doublure.classe("FederationEntraSurKeycloakTest", "Keycloak réel, royaumes entra-simule "
                                + "(bac à sable, démo OVH — US-631)")),
                dependance("Fournisseur d'identités OIDC (essai de connexion)", "EssaiDuFournisseurOidc",
                        "EssaiDuFournisseur", "ContratDeLEssaiDuFournisseur",
                        "⛔ locataire Entra ID de l'organisme (US-629)",
                        Doublure.classe("FournisseurOidcSimule", "fournisseur simulé, forme publique d'Entra ID v2.0"),
                        Doublure.classe("FederationEntraSurKeycloakTest", "Keycloak réel, royaumes entra-simule "
                                + "(bac à sable, démo OVH — US-631)")),
                dependance("VinaSign (sceau d'empreinte)", "SignatureElectroniqueVinaSign",
                        "ServiceDeSignatureElectronique", "ContratDuServiceDeSignatureElectronique",
                        "⛔ compte client Télésoin sur vinasign.vinaitsolution.com (US-636)",
                        Doublure.classe("SimulateurVinaSign", "simulateur de l'API v1"),
                        Doublure.classe("BacASableVinaSign", "le vrai VinaSign en conteneurs")),
                dependance("VinaSign Time (horodatage RFC 3161)", "HorodatageVinaSignTime",
                        "ServiceDeSignatureElectronique", "ContratDuServiceDeSignatureElectronique",
                        "⛔ portée « horodatage » du compte client Télésoin sur vinasign.vinaitsolution.com (US-653)",
                        Doublure.classe("SimulateurVinaSign", "simulateur de l'API v1, vrais jetons RFC 3161"),
                        Doublure.classe("BacASableVinaSign", "le vrai VinaSign en conteneurs")),
                dependance("VinaSign (signature personnelle)", "SignaturePersonnelleVinaSign",
                        "ServiceDeSignaturePersonnelle", "ContratDuServiceDeSignaturePersonnelle",
                        "⛔ compte client Télésoin sur vinasign.vinaitsolution.com (US-636)",
                        Doublure.classe("SimulateurVinaSign", "simulateur de l'API v1"),
                        Doublure.classe("BacASableVinaSign", "le vrai VinaSign en conteneurs")),
                dependance("Plateforme VHP (état du module SAD)", "EtatDesModulesVhpHttp", "EtatDesModulesVhp",
                        "ContratDeLEtatDesModulesVhp",
                        "⛔ secret du client vhp-sad-api et identifiant du tenant, sur la plateforme déployée (US-639)",
                        Doublure.classe("SimulateurPlateformeVhp", "simulateur de l'API de service et de son émetteur"),
                        Doublure.classe("PlateformeVhpEnMemoire", "la plateforme en mémoire, pour l'application")),
                dependance("Plateforme VHP (manifeste du module SAD)", "PublicationDuManifesteVhpHttp",
                        "PublicationDuManifesteVhp", "ContratDeLaPublicationDuManifesteVhp",
                        "⛔ secret du client vhp-sad-api, sur la plateforme déployée (US-639)",
                        Doublure.classe("SimulateurPlateformeVhp", "simulateur de l'API de service et de son émetteur"),
                        Doublure.classe("PlateformeVhpEnMemoire", "la plateforme en mémoire, pour l'application")),
                dependance("APNs (voie VoIP)", "PasserelleApnsVoip", "PasserelleDeSonnerie",
                        "ContratDeLaPasserelleDeSonnerie", "⛔ compte Apple Developer, clé .p8 et droit VoIP (E-16)",
                        Doublure.classe("SimulateurDeVoie", "simulateur fidèle au contrat public d'Apple"),
                        Doublure.classe("PasserelleDeSonnerieSimulee", "voie simulée, celle de la démonstration")),
                dependance("FCM HTTP v1", "PasserelleFcm", "PasserelleDeSonnerie", "ContratDeLaPasserelleDeSonnerie",
                        "⛔ projet Firebase et compte de service de l'organisme (E-16)",
                        Doublure.classe("SimulateurDeVoie", "simulateur fidèle au contrat public de Google"),
                        Doublure.classe("PasserelleDeSonnerieSimulee", "voie simulée, celle de la démonstration")));
    }

    static List<Auxiliaire> auxiliaires() {
        return List.of(
                sert("ClientOpenBao", "ServiceDeClesOpenBao", "dialogue HTTP transit et AppRole de l'adaptateur"),
                sert("ImmuabiliteVerrouilleeAzure", "CoffreDesAncragesAzureBlob",
                        "garde d'immuabilité lue sur le conteneur au démarrage"),
                sert("ExigenceDImmuabilite", "CoffreDesAncragesAzureBlob", "interface de la garde d'immuabilité"),
                sert("JetonsVinaSign", "SignatureElectroniqueVinaSign", "jeton OAuth2 par assertion JWT de VinaSign"),
                sert("AppelsDeLaPlateformeVhp", "EtatDesModulesVhpHttp", "appel authentifié à l'API de service VHP"),
                sert("JetonsPlateformeVhp", "EtatDesModulesVhpHttp", "jeton de service VHP, une portée par instance"),
                sert("MetadonneesOidc", "FederationOidc", "découverte et clés publiées du fournisseur"),
                sert("ChiffrementMllp", "EmetteurMllp", "prises TLS 1.3 de MLLP, à l'émission comme à l'écoute"),
                sert("CanalVersLeService", "AnalyseurClamAv", "canal TCP vers clamd, en clair ou en TLS"),
                sert("CanalTls", "AnalyseurClamAv", "canal TLS vérifié vers clamd (Devis 16.9)"),
                sert("CanalEnClair", "AnalyseurClamAv", "canal en clair vers clamd, poste de développement"),
                horsPort("GardeDesAdressesSortantes", "intercepteur qui refuse toute adresse sortante non autorisée : "
                        + "garde, non appel"),
                horsPort("EcouteurMllp", "entrant : écoute HL7 v2 des systèmes du réseau, éprouvée par "
                        + "InterfacesHl7SurPostgresTest; l'émetteur de ces messages est la doublure vina-banc-hl7"),
                horsPort("RelaisVersUnCourtierExterne", "composant hébergé : courtier STOMP ActiveMQ Artemis de "
                        + "l'exploitation, comme la base; éprouvé par TempsReelSurPlusieursInstancesTest"));
    }
}
