package ca.vinaitsolution.telesoin.dossierclinique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.dossierclinique.AnnuaireFhirDossierClinique;
import ca.vinaitsolution.telesoin.infrastructure.dossierclinique.ContratDeLAnnuaireDuDossierClinique;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Évaluation de HAPI FHIR JPA Server (libre, Apache-2.0) comme annuaire d'identités du dossier clinique
 * (document 16, C5) : l'adaptateur {@link AnnuaireFhirDossierClinique}, branché sur un vrai serveur FHIR R4 chargé
 * des cinq identités de l'annuaire de démonstration, doit rendre ce que rend l'annuaire de démonstration. Si cet
 * essai passe, l'annuaire relève de la classe (a) — un logiciel libre auto-hébergé — et non d'un produit VINA.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Annuaire du dossier clinique sur HAPI FHIR JPA réel (document 16, C5)")
class AnnuaireDossierCliniqueSurHapiFhirTest {

    static final String IMAGE = "hapiproject/hapi:v8.12.0-2";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String[][] PERSONNES = {
        {"dci-1", "TREL48031212", "Tremblay", "Louise", "female", "1948-03-12"},
        {"dci-2", "GAGR52110518", "Gagnon", "Robert", "male", "1952-11-05"},
        {"dci-3", "BOUS73062012", "Boucher", "Sophie", "female", "1973-06-20"},
        {"dci-4", "COTM60071513", "Côté", "Marguerite", "female", "1960-07-15"},
        {"dci-5", "ROYN90101013", "Roy", "Nathalie", "female", "1990-10-10"},
    };
    @SuppressWarnings("resource")
    private static final GenericContainer<?> HAPI = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withEnv("hapi.fhir.fhir_version", "R4")
            .withExposedPorts(8080)
            .waitingFor(Wait.forHttp("/fhir/metadata").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(5)));
    private static AnnuaireFhirDossierClinique annuaire;

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @BeforeAll
    static void demarrer() throws Exception {
        HAPI.start();
        String base = "http://" + HAPI.getHost() + ":" + HAPI.getMappedPort(8080) + "/fhir";
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (String[] personne : PERSONNES) {
                String patient = """
                        {"resourceType":"Patient","id":"%s",
                         "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"%s"}],
                         "name":[{"use":"official","family":"%s","given":["%s"]}],
                         "gender":"%s","birthDate":"%s"}""".formatted((Object[]) personne);
                HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(URI.create(base + "/Patient/"
                                + personne[0])).header("Content-Type", "application/fhir+json")
                        .PUT(HttpRequest.BodyPublishers.ofString(patient)).build(),
                        HttpResponse.BodyHandlers.ofString());
                assertThat(reponse.statusCode()).as(reponse.body()).isBetween(200, 201);
            }
        }
        annuaire = new AnnuaireFhirDossierClinique(JSON, base);
    }

    @AfterAll
    static void arreter() {
        HAPI.stop();
    }

    @Test
    @DisplayName("se dit raccordé au dossier clinique réel")
    void source() {
        assertThat(annuaire.libelleSource()).contains("FHIR R4").doesNotContain("démonstration");
    }

    @Test
    @DisplayName("trouve par le nom de famille ou le prénom, sans égard à la casse ni aux accents")
    void parLeNom() {
        assertThat(annuaire.rechercher("tremblay")).extracting(Usager.Identite::prenom).containsExactly("Louise");
        assertThat(annuaire.rechercher("Louise")).extracting(Usager.Identite::nom).containsExactly("Tremblay");
        assertThat(annuaire.rechercher("cote")).extracting(Usager.Identite::prenom).containsExactly("Marguerite");
        assertThat(annuaire.rechercher("personne-inexistante")).isEmpty();
    }

    @Test
    @DisplayName("trouve par le numéro d'assurance maladie entier")
    void parLeNumero() {
        List<Usager.Identite> trouvees = annuaire.rechercher("GAGR52110518");
        assertThat(trouvees).extracting(Usager.Identite::nom).containsExactly("Gagnon");
    }

    @Test
    @DisplayName("retrouve une personne exacte par son numéro, et pas une autre")
    void parNam() {
        assertThat(annuaire.parNam(new NumeroAssuranceMaladie("TREL48031212")))
                .hasValueSatisfying(identite -> assertThat(identite.nom()).isEqualTo("Tremblay"));
        assertThat(annuaire.parNam(new NumeroAssuranceMaladie("ROYN90101013")))
                .hasValueSatisfying(identite -> assertThat(identite.prenom()).isEqualTo("Nathalie"));
    }

    /** Le contrat du port, joué contre HAPI FHIR JPA, la doublure de la démonstration (US-651). */
    @Nested
    @DisplayName("contrat de l'annuaire du dossier clinique contre HAPI FHIR JPA")
    class ContratDuPort extends ContratDeLAnnuaireDuDossierClinique {

        @Override
        protected AnnuaireDossierClinique annuaire() {
            return annuaire;
        }

        @Override
        protected AnnuaireDossierClinique annuaireInjoignable() {
            return new AnnuaireFhirDossierClinique(JSON, "http://127.0.0.1:1/fhir");
        }
    }
}
