package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederation;
import ca.vinaitsolution.telesoin.application.identite.DeciderDesRolesProposes;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.application.identite.GererLesRoles;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.GererLesAccesLocaux;
import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.PolitiquesParParametres;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.application.identite.ProposerDesRolesParGroupes;
import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParFederation;
import ca.vinaitsolution.telesoin.application.identite.SuspensionDuSecondFacteur;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.CertificatsDuClient;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.securite.AssertionDuClient;
import ca.vinaitsolution.telesoin.infrastructure.securite.CertificatsDuClientParLeCoffre;
import ca.vinaitsolution.telesoin.infrastructure.securite.CoffreParVariablesDEnvironnement;
import ca.vinaitsolution.telesoin.infrastructure.securite.EssaiDuFournisseurOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.FederationOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.GardeDesAdressesSortantes;
import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.ValidationDuJetonDIdentite;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.web.client.RestClient;

/**
 * Identités et accès : fédération par établissement, règles de connexion, limitation de débit
 * (devis 18.1 à 18.14; ADR-0025).
 *
 * <p>Il n'y a plus de fournisseur unique déclaré au démarrage : chaque établissement déclare le sien,
 * à l'écran d'exploitation. Seule l'adresse de retour de la plateforme est une propriété — c'est la
 * même pour tous les fournisseurs.
 */
@Configuration
public class ConfigurationFederation {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationFederation.class);
    private static final Duration DELAI_MAXIMAL = Duration.ofSeconds(15);

    @Bean
    public CoffreDeSecrets coffreDeSecrets() {
        return new CoffreParVariablesDEnvironnement(System::getenv);
    }

    /**
     * Découverte et clefs des fournisseurs, partagées par la connexion et l'essai de l'écran d'exploitation.
     *
     * <p>L'émetteur est saisi à l'écran d'exploitation : sans garde, le serveur joindrait toute adresse de son réseau
     * (SSRF, TI-SSRF-01 à 03; ADR-0145). Les réseaux internes ne s'ouvrent qu'en développement et en essai.
     */
    @Bean
    public MetadonneesOidc metadonneesOidc(ObjectMapper lecteur, Clock horloge,
                                           @Value("${telesoin.federation.reseaux-internes-permis:false}")
                                           boolean reseauxInternesPermis) {
        return new MetadonneesOidc(GardeDesAdressesSortantes.client(DELAI_MAXIMAL, reseauxInternesPermis), lecteur,
                horloge);
    }

    @Bean
    public ProtocoleDeFederation protocoleDeFederation(ObjectMapper lecteur, CoffreDeSecrets coffre, Clock horloge,
                                                       MetadonneesOidc metadonnees, GenerateurDEtat generateurDEtat,
                                                       @Value("${telesoin.federation.retour}") String retour,
                                                       @Value("${telesoin.federation.reseaux-internes-permis:false}")
                                                       boolean reseauxInternesPermis) {
        RestClient client = GardeDesAdressesSortantes.client(DELAI_MAXIMAL, reseauxInternesPermis);
        return new FederationOidc(new FederationOidc.Collaborateurs(client, lecteur, metadonnees,
                new ValidationDuJetonDIdentite(metadonnees, horloge), coffre,
                new AssertionDuClient(horloge, generateurDEtat)), retour);
    }

    /** ADR-0249 : échéance du certificat du client, lue au coffre. */
    @Bean
    public CertificatsDuClient certificatsDuClient(CoffreDeSecrets coffre) {
        return new CertificatsDuClientParLeCoffre(coffre);
    }

    /** ADR-0249 : essai de connexion d'un fournisseur, à l'écran d'exploitation. */
    @Bean
    public EssaiDuFournisseur essaiDuFournisseur(MetadonneesOidc metadonnees, CoffreDeSecrets coffre, Clock horloge) {
        return new EssaiDuFournisseurOidc(metadonnees, coffre, horloge);
    }

    /**
     * Règles de connexion. Le second facteur imposé ne se lève que hors production : un profil
     * « prod » qui le lèverait refuse de démarrer, plutôt que d'ouvrir en silence les comptes
     * privilégiés au mot de passe seul.
     */
    @Bean
    public ReglesDeConnexion reglesDeConnexion(ParametresDEtablissement parametres, DepotAccesLocaux accesLocaux,
                                               @Value("${telesoin.securite.second-facteur-impose:true}")
                                               boolean secondFacteurImpose, Environment environnement,
                                               @Value("${telesoin.securite.second-facteur-suspendu-jusqua:}")
                                               String suspenduJusqua, Clock horloge,
                                               ca.vinaitsolution.telesoin.application.identite
                                                       .ImpositionsDuSecondFacteur impositions) {
        if (!secondFacteurImpose && Arrays.asList(environnement.getActiveProfiles()).contains("prod")) {
            throw new IllegalStateException("telesoin.securite.second-facteur-impose=false est refusé en "
                    + "production : le devis 18.5 impose le second facteur aux comptes privilégiés.");
        }
        return new ReglesDeConnexion(new PolitiquesParParametres(parametres), accesLocaux, secondFacteurImpose,
                suspension(suspenduJusqua, horloge), impositions);
    }

    /*
     * Suspension datée de l'enrôlement imposé (TELESOIN_SECOND_FACTEUR_SUSPENDU_JUSQUA) : une date — l'obligation
     * revient à minuit, heure de Québec, au soir de ce jour — ou un instant ISO. Au-delà de 14 jours, le démarrage
     * échoue; tant qu'elle court, le journal le dit à chaque démarrage.
     */
    static SuspensionDuSecondFacteur suspension(String suspenduJusqua, Clock horloge) {
        if (suspenduJusqua == null || suspenduJusqua.isBlank()) {
            return SuspensionDuSecondFacteur.AUCUNE;
        }
        String valeur = suspenduJusqua.strip();
        Instant echeance = valeur.contains("T") ? Instant.parse(valeur)
                : LocalDate.parse(valeur).plusDays(1).atStartOfDay(ZoneId.of("America/Toronto")).toInstant();
        SuspensionDuSecondFacteur suspension = SuspensionDuSecondFacteur.jusqua(echeance, horloge.instant());
        if (suspension.estEnCoursA(horloge.instant())) {
            JOURNAL.warn("Second facteur imposé SUSPENDU jusqu'au {} (TELESOIN_SECOND_FACTEUR_SUSPENDU_JUSQUA) : "
                    + "les comptes privilégiés se connectent sans l'enrôler d'ici là.", echeance);
        }
        return suspension;
    }

    @Bean
    public SeConnecterParFederation seConnecterParFederation(DepotConfigurationsDeFederation configurations,
                                                             ProtocoleDeFederation protocole,
                                                             GenerateurDEtat generateurDEtat,
                                                             DepotLiaisonsInstitutionnelles liaisons,
                                                             ProposerDesRolesParGroupes proposer,
                                                             DepotLiaisonsPreparees preparees,
                                                             DepotComptes comptes,
                                                             OuvrirUneSession ouvrirUneSession,
                                                             ReglesDeConnexion regles,
                                                             JournalDesAuthentifications journal, Clock horloge) {
        return new SeConnecterParFederation(new SeConnecterParFederation.Federation(configurations, protocole,
                generateurDEtat, liaisons, proposer, preparees), comptes, ouvrirUneSession,
                new OuvrirUneSession.Encadrement(regles, journal, horloge));
    }

    /** ADR-0249 : à la première connexion, les groupes du jeton proposent des rôles; rien n'est attribué. */
    @Bean
    public ProposerDesRolesParGroupes proposerDesRolesParGroupes(DepotCorrespondancesDeGroupes correspondances,
                                                                 DepotPropositionsDeRoles propositions,
                                                                 DepotAttributionsDeRoles attributions,
                                                                 ChargementDesRoles roles) {
        return new ProposerDesRolesParGroupes(correspondances, propositions, attributions, roles::nouvelIdentifiant);
    }

    /** ADR-0261 : l'administration prépare la liaison d'un compte; l'échéance est un paramètre du module « identite ». */
    @Bean
    public PreparerLesLiaisonsInstitutionnelles preparerLesLiaisonsInstitutionnelles(
            DepotLiaisonsPreparees preparees, DepotLiaisonsInstitutionnelles liaisons, DepotComptes comptes,
            DepotConfigurationsDeFederation configurations, ParametresDEtablissement parametres,
            ChargementDesRoles roles, Clock horloge) {
        return new PreparerLesLiaisonsInstitutionnelles(new PreparerLesLiaisonsInstitutionnelles.Depots(preparees,
                liaisons, comptes, configurations), new PolitiquesParParametres(parametres), roles::nouvelIdentifiant,
                horloge);
    }

    @Bean
    public GererLesCorrespondancesDeGroupes gererLesCorrespondancesDeGroupes(ChargementDesRoles roles,
                                                                             DepotCorrespondancesDeGroupes depot) {
        return new GererLesCorrespondancesDeGroupes(roles, depot);
    }

    @Bean
    public DeciderDesRolesProposes deciderDesRolesProposes(ChargementDesRoles roles,
                                                           DepotPropositionsDeRoles propositions,
                                                           GererLesRoles gererLesRoles) {
        return new DeciderDesRolesProposes(roles, propositions, gererLesRoles);
    }

    @Bean
    public ConfigurerLaFederation configurerLaFederation(DepotConfigurationsDeFederation configurations,
                                                         DepotEtablissements etablissements, CoffreDeSecrets coffre,
                                                         CertificatsDuClient certificats, EssaiDuFournisseur essai,
                                                         Clock horloge) {
        return new ConfigurerLaFederation(configurations, etablissements,
                new ConfigurerLaFederation.Verifications(coffre, certificats, essai), horloge);
    }

    @Bean
    public GererLesAccesLocaux gererLesAccesLocaux(DepotAccesLocaux accesLocaux, DepotComptes comptes,
                                                   DepotEtablissements etablissements, Clock horloge) {
        return new GererLesAccesLocaux(accesLocaux, comptes, etablissements, horloge);
    }

    @Bean
    public FreinDesTentatives freinDesTentatives(
            CompteurDeTentatives compteur,
            @Value("${telesoin.securite.debit.adresse-tentatives:30}") int parAdresse,
            @Value("${telesoin.securite.debit.adresse-fenetre-minutes:5}") long fenetreAdresse,
            @Value("${telesoin.securite.debit.identifiant-tentatives:10}") int parIdentifiant,
            @Value("${telesoin.securite.debit.identifiant-fenetre-minutes:15}") long fenetreIdentifiant) {
        return new FreinDesTentatives(compteur,
                new FreinDesTentatives.Limite(parAdresse, Duration.ofMinutes(fenetreAdresse)),
                new FreinDesTentatives.Limite(parIdentifiant, Duration.ofMinutes(fenetreIdentifiant)));
    }
}
