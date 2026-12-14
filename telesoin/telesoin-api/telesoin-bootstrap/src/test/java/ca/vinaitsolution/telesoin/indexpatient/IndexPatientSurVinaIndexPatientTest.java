package ca.vinaitsolution.telesoin.indexpatient;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.interfacage.ContratDeLEmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.IdentiteRecue;
import ca.vinaitsolution.telesoin.domain.interfacage.InterrogationQbp;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations.IdentifiantDuPatient;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EmetteurMllp;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import javax.net.SocketFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Preuve d'acceptation de VINA Index patient (document 16, C3) : l'interrogation de l'index telle que Télésoin
 * l'émet en production — {@link InterrogationQbp} composé, envoyé par {@link EmetteurMllp}, réponse lue — contre
 * l'image du produit, chargée des identités fictives de l'annuaire de démonstration sous l'autorité IPM.
 *
 * <p>L'image se construit dans ~/project/vina-index-patient; absente (CI), l'essai ne s'exécute pas.
 */
@EssaiDIntegration
@EnabledIf("imageDisponible")
@DisplayName("Index patient : Télésoin interroge VINA Index patient réel (QBP^Q22 → RSP^K22)")
class IndexPatientSurVinaIndexPatientTest {

    static final String IMAGE = "vina-index-patient:0.1.0";
    private static final Network RESEAU = Network.newNetwork();
    @SuppressWarnings("resource")
    private static final PostgreSQLContainer<?> BASE = new PostgreSQLContainer<>("postgres:16-alpine")
            .withNetwork(RESEAU).withNetworkAliases("base");
    @SuppressWarnings("resource")
    private static final GenericContainer<?> INDEX = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withNetwork(RESEAU).withExposedPorts(2575, 8080)
            .withEnv("VIP_BD_URL", "jdbc:postgresql://base:5432/" + BASE.getDatabaseName())
            .withEnv("VIP_BD_UTILISATEUR", BASE.getUsername()).withEnv("VIP_BD_MOT_DE_PASSE", BASE.getPassword())
            .withEnv("VIP_CONTEXTES", "demonstration").withEnv("VIP_AUTORITE", "IPM")
            .waitingFor(Wait.forHttp("/actuator/health").forPort(8080).forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));
    private static EmetteurMllp emetteur;

    static boolean imageDisponible() {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            return false;
        }
        try {
            DockerClientFactory.instance().client().inspectImageCmd(IMAGE).exec();
            return true;
        } catch (RuntimeException absente) {
            return false;
        }
    }

    @BeforeAll
    static void demarrer() {
        BASE.start();
        INDEX.start();
        emetteur = new EmetteurMllp(new EmetteurMllp.Destination(INDEX.getHost(), INDEX.getMappedPort(2575),
                StandardCharsets.UTF_8, Duration.ofSeconds(10), SocketFactory.getDefault(),
                EmetteurMllp.ACCUSE_MAXIMAL_PAR_DEFAUT));
    }

    @AfterAll
    static void arreter() {
        INDEX.stop();
        BASE.stop();
        RESEAU.close();
    }

    private static InterrogationQbp.Reponse interroger(InterrogationQbp.Criteres criteres) {
        InterrogationQbp interrogation = new InterrogationQbp("Q-" + System.nanoTime(), "CN", criteres);
        return interrogation.lire(emetteur.envoyer(interrogation.composer(Instant.parse("2027-03-01T15:00:00Z"),
                ZoneId.of("America/Toronto"))));
    }

    @Test
    @DisplayName("par NAM : une identité complète, l'identifiant de l'index sous l'autorité IPM")
    void parNam() {
        InterrogationQbp.Reponse reponse = interroger(new InterrogationQbp.Criteres(Optional.of("COTM60071513"),
                Optional.empty(), "", "", Optional.empty()));
        assertThat(reponse.illisibles()).isZero();
        IdentiteRecue cote = reponse.personnes().getFirst();
        assertThat(reponse.personnes()).hasSize(1);
        assertThat(cote.identifiantDe("IPM")).contains("DEMO-000004");
        assertThat(cote.naissance()).contains(LocalDate.of(1960, 7, 15));
        assertThat(cote.enIdentite()).hasValueSatisfying(identite -> {
            assertThat(identite.nom()).isEqualTo("Côté");
            assertThat(identite.nam().valeur()).isEqualTo("COTM60071513");
        });
    }

    @Test
    @DisplayName("par nom et prénom sans accents; par identifiant de l'index, comme lorsqu'on retient une personne")
    void parNomEtParIdentifiant() {
        assertThat(interroger(new InterrogationQbp.Criteres(Optional.empty(), Optional.empty(), "cote", "marg",
                Optional.empty())).personnes()).extracting(personne -> personne.identifiantDe("IPM").orElseThrow())
                .containsExactly("DEMO-000004");
        assertThat(interroger(new InterrogationQbp.Criteres(Optional.empty(), Optional.of(new IdentifiantDuPatient(
                "DEMO-000001", "IPM")), "", "", Optional.empty())).personnes())
                .extracting(IdentiteRecue::nom).containsExactly("Tremblay");
    }

    @Test
    @DisplayName("aucune personne : NF; sans NAM ni naissance, l'identité n'est pas complète")
    void absenteOuIncomplete() {
        assertThat(interroger(new InterrogationQbp.Criteres(Optional.of("BOUJ37110506"), Optional.empty(), "", "",
                Optional.empty())).personnes()).isEmpty();
        InterrogationQbp.Reponse elodie = interroger(new InterrogationQbp.Criteres(Optional.empty(), Optional.empty(),
                "Côté-Tremblay", "Élodie", Optional.empty()));
        assertThat(elodie.personnes()).hasSize(1);
        assertThat(elodie.personnes().getFirst().enIdentite()).isEmpty();
    }

    /** Le contrat de l'émetteur HL7, joué contre le produit (US-651) : c'est la doublure de l'index du réseau. */
    @Nested
    @DisplayName("contrat de l'émetteur HL7 contre VINA Index patient")
    class ContratDuPort extends ContratDeLEmetteurHl7 {

        @Override
        protected EmetteurHl7 emetteur() {
            return emetteur;
        }

        @Override
        protected EmetteurHl7 emetteurSansReponse() {
            return new EmetteurMllp(new EmetteurMllp.Destination(INDEX.getHost(), 1, StandardCharsets.UTF_8,
                    Duration.ofSeconds(2), SocketFactory.getDefault(), EmetteurMllp.ACCUSE_MAXIMAL_PAR_DEFAUT));
        }
    }
}
