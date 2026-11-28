package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederation;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.GererLesAccesLocaux;
import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.PolitiquesParParametres;
import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParFederation;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.securite.CoffreParVariablesDEnvironnement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FederationOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.GardeDesAdressesSortantes;
import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.ValidationDuJetonDIdentite;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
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

    private static final Duration DELAI_MAXIMAL = Duration.ofSeconds(15);

    @Bean
    public CoffreDeSecrets coffreDeSecrets() {
        return new CoffreParVariablesDEnvironnement(System::getenv);
    }

    @Bean
    public ProtocoleDeFederation protocoleDeFederation(ObjectMapper lecteur, CoffreDeSecrets coffre, Clock horloge,
                                                       @Value("${telesoin.federation.retour}") String retour,
                                                       @Value("${telesoin.federation.reseaux-internes-permis:false}")
                                                       boolean reseauxInternesPermis) {
        // L'émetteur est saisi à l'écran d'exploitation : sans garde, le serveur joindrait toute adresse de son
        // réseau (SSRF, TI-SSRF-01 à 03; ADR-0145). Les réseaux internes ne s'ouvrent qu'en développement et en essai.
        RestClient client = GardeDesAdressesSortantes.client(DELAI_MAXIMAL, reseauxInternesPermis);
        MetadonneesOidc metadonnees = new MetadonneesOidc(client, lecteur, horloge);
        return new FederationOidc(new FederationOidc.Collaborateurs(client, lecteur, metadonnees,
                new ValidationDuJetonDIdentite(metadonnees, horloge), coffre), retour);
    }

    /**
     * Règles de connexion. Le second facteur imposé ne se lève que hors production : un profil
     * « prod » qui le lèverait refuse de démarrer, plutôt que d'ouvrir en silence les comptes
     * privilégiés au mot de passe seul.
     */
    @Bean
    public ReglesDeConnexion reglesDeConnexion(ParametresDEtablissement parametres, DepotAccesLocaux accesLocaux,
                                               @Value("${telesoin.securite.second-facteur-impose:true}")
                                               boolean secondFacteurImpose, Environment environnement) {
        if (!secondFacteurImpose && Arrays.asList(environnement.getActiveProfiles()).contains("prod")) {
            throw new IllegalStateException("telesoin.securite.second-facteur-impose=false est refusé en "
                    + "production : le devis 18.5 impose le second facteur aux comptes privilégiés.");
        }
        return new ReglesDeConnexion(new PolitiquesParParametres(parametres), accesLocaux, secondFacteurImpose);
    }

    @Bean
    public SeConnecterParFederation seConnecterParFederation(DepotConfigurationsDeFederation configurations,
                                                             ProtocoleDeFederation protocole,
                                                             GenerateurDEtat generateurDEtat,
                                                             DepotLiaisonsInstitutionnelles liaisons,
                                                             DepotComptes comptes,
                                                             OuvrirUneSession ouvrirUneSession,
                                                             ReglesDeConnexion regles,
                                                             JournalDesAuthentifications journal, Clock horloge) {
        return new SeConnecterParFederation(new SeConnecterParFederation.Federation(configurations, protocole,
                generateurDEtat, liaisons), comptes, ouvrirUneSession, new OuvrirUneSession.Encadrement(regles, journal, horloge));
    }

    @Bean
    public ConfigurerLaFederation configurerLaFederation(DepotConfigurationsDeFederation configurations,
                                                         DepotEtablissements etablissements, CoffreDeSecrets coffre,
                                                         Clock horloge) {
        return new ConfigurerLaFederation(configurations, etablissements, coffre, horloge);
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
