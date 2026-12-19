package ca.vinaitsolution.telesoin.infrastructure.dossierclinique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Dossier clinique interrogé en FHIR R4.
 *
 * <p>Les cas qui comptent ne sont pas ceux du chemin heureux. Un dossier clinique réel contient des
 * personnes hors régime d'assurance maladie, des ressources incomplètes, et il tombe parfois. Chacune
 * de ces situations doit produire un résultat utilisable — jamais une exception qui ferait tomber
 * l'écran d'inscription, car l'équipe garde alors les deux autres voies : le fichier et la saisie.
 *
 * <p>Le serveur FHIR est ici un vrai serveur HTTP local, non un double : c'est la seule façon de
 * vérifier que l'adaptateur compose bien sa requête et lit bien la réponse.
 */
@DisplayName("Dossier clinique FHIR")
class AnnuaireFhirDossierCliniqueTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private HttpServer serveur;
    /** La chaîne de requête de la dernière recherche reçue par le serveur d'essai. */
    private volatile String derniereRequete;

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    /** Démarre un serveur FHIR minimal qui rend toujours le même paquet. */
    private String demarrer(String bundle) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/Patient", echange -> {
            derniereRequete = echange.getRequestURI().getQuery();
            byte[] corps = bundle.getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", "application/fhir+json");
            echange.sendResponseHeaders(200, corps.length);
            echange.getResponseBody().write(corps);
            echange.close();
        });
        serveur.start();
        return "http://127.0.0.1:" + serveur.getAddress().getPort();
    }

    @Nested
    @DisplayName("Sans raccordement")
    class AnnuaireDeDemonstration {

        private final AnnuaireFhirDossierClinique annuaire =
                new AnnuaireFhirDossierClinique(JSON, "");

        @Test
        @DisplayName("dit qu'il n'est pas raccordé")
        void libelleExplicite() {
            // Rapatrier une identité fictive dans un dossier de suivi réel serait difficile à
            // défaire : l'écran doit pouvoir le dire à l'intervenante.
            assertThat(annuaire.libelleSource()).contains("démonstration");
        }

        @Test
        @DisplayName("rend des identités valides au sens du domaine")
        void identitesExploitables() {
            List<Usager.Identite> identites = annuaire.rechercher("");

            assertThat(identites).isNotEmpty();
            assertThat(identites).allSatisfy(identite -> {
                assertThat(identite.nam()).isNotNull();
                assertThat(identite.nom()).isNotBlank();
                assertThat(identite.dateDeNaissance()).isNotNull();
            });
        }

        @Test
        @DisplayName("filtre sur le nom, le prénom ou le numéro")
        void recherche() {
            assertThat(annuaire.rechercher("tremblay")).hasSize(1);
            assertThat(annuaire.rechercher("louise")).hasSize(1);
            assertThat(annuaire.rechercher("TREL")).hasSize(1);
            assertThat(annuaire.rechercher("cote")).as("sans égard aux accents")
                    .extracting(Usager.Identite::nom).containsExactly("Côté");
            assertThat(annuaire.rechercher("CÔTÉ")).hasSize(1);
            assertThat(annuaire.rechercher("personne-inexistante")).isEmpty();
        }

        @Test
        @DisplayName("retrouve une personne par son numéro, et pas une autre")
        void parNumero() {
            Optional<Usager.Identite> trouvee =
                    annuaire.parNam(new NumeroAssuranceMaladie("TREL48031212"));

            assertThat(trouvee).isPresent();
            assertThat(trouvee.orElseThrow().prenom()).isEqualTo("Louise");
            assertThat(annuaire.parNam(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Raccordé à un serveur FHIR")
    class ServeurFhir {

        @Test
        @DisplayName("lit un paquet de recherche et en tire les identités")
        void lectureDUnBundle() throws IOException {
            String adresse = demarrer("""
                    {"resourceType":"Bundle","type":"searchset","entry":[
                      {"resource":{"resourceType":"Patient",
                        "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"TREL48031212"}],
                        "name":[{"use":"official","family":"Tremblay","given":["Louise"]}],
                        "birthDate":"1948-03-12",
                        "telecom":[{"system":"phone","value":"418-555-0148"},
                                   {"system":"email","value":"l.t@example.test"}]}}
                    ]}""");

            AnnuaireFhirDossierClinique annuaire = new AnnuaireFhirDossierClinique(JSON, adresse);

            assertThat(annuaire.libelleSource()).contains("FHIR");
            assertThat(annuaire.rechercher("Tremblay")).singleElement().satisfies(identite -> {
                assertThat(identite.nom()).isEqualTo("Tremblay");
                assertThat(identite.prenom()).isEqualTo("Louise");
                assertThat(identite.dateDeNaissance()).isEqualTo(LocalDate.of(1948, 3, 12));
                assertThat(identite.telephone()).isEqualTo("418-555-0148");
                assertThat(identite.courriel()).isEqualTo("l.t@example.test");
            });
        }

        @Test
        @DisplayName("un numéro entier se cherche par l'identifiant, normalisé; un nom, par le nom")
        void parametreDeRecherche() throws IOException {
            String adresse = demarrer("""
                    {"resourceType":"Bundle","type":"searchset","entry":[
                      {"resource":{"resourceType":"Patient",
                        "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"GAGR52110518"}],
                        "name":[{"use":"official","family":"Gagnon","given":["Robert"]}]}}
                    ]}""");
            AnnuaireFhirDossierClinique annuaire = new AnnuaireFhirDossierClinique(JSON, adresse);

            assertThat(annuaire.rechercher("gagr 5211 0518")).extracting(Usager.Identite::nom).containsExactly("Gagnon");
            assertThat(derniereRequete).isEqualTo("identifier=GAGR52110518");
            assertThat(annuaire.rechercher("Gagnon")).hasSize(1);
            assertThat(derniereRequete).isEqualTo("name=Gagnon");
            annuaire.rechercher("GAGR");
            assertThat(derniereRequete).as("un fragment de numéro n'est pas un numéro").isEqualTo("name=GAGR");
        }

        @Test
        @DisplayName("un patient sans nom est écarté : une identité sans nom ne se rapproche de rien")
        void patientSansNom() throws IOException {
            String adresse = demarrer("""
                    {"resourceType":"Bundle","type":"searchset","entry":[
                      {"resource":{"resourceType":"Patient",
                        "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"TREL48031212"}],
                        "birthDate":"1948-03-12"}}
                    ]}""");

            assertThat(new AnnuaireFhirDossierClinique(JSON, adresse).rechercher("Tremblay")).isEmpty();
        }

        @Test
        @DisplayName("écarte les ressources inexploitables sans perdre les autres")
        void ressourcesInexploitables() throws IOException {
            String adresse = demarrer("""
                    {"resourceType":"Bundle","type":"searchset","entry":[
                      {"resource":{"resourceType":"Patient",
                        "identifier":[{"type":{"coding":[{"code":"MR"}]},"value":"12345"}],
                        "name":[{"family":"SansRegime","given":["Jean"]}],
                        "birthDate":"1960-01-01"}},
                      {"resource":{"resourceType":"Patient",
                        "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"NUMERO-FAUX"}],
                        "name":[{"family":"Fautif","given":["Paul"]}],
                        "birthDate":"1960-01-01"}},
                      {"resource":{"resourceType":"Patient",
                        "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"GAGR52110518"}],
                        "name":[{"family":"Gagnon","given":["Robert"]}],
                        "birthDate":"1952-11-05"}}
                    ]}""");

            // Un dossier clinique contient des personnes hors régime : refuser tout le lot pour
            // une ligne priverait l'équipe des autres.
            assertThat(new AnnuaireFhirDossierClinique(JSON, adresse).rechercher(""))
                    .extracting(Usager.Identite::nom)
                    .containsExactly("Gagnon");
        }

        @Test
        @DisplayName("un paquet vide ne rend rien, et n'échoue pas")
        void bundleVide() throws IOException {
            String adresse = demarrer("{\"resourceType\":\"Bundle\",\"type\":\"searchset\"}");

            assertThat(new AnnuaireFhirDossierClinique(JSON, adresse).rechercher("x")).isEmpty();
        }

        @Test
        @DisplayName("un serveur injoignable ne fait pas tomber l'écran d'inscription")
        void serveurInjoignable() {
            // Port fermé : la recherche rend une liste vide, que l'écran présente comme « aucun
            // résultat » plutôt que comme une panne. L'équipe garde le fichier et la saisie.
            AnnuaireFhirDossierClinique annuaire =
                    new AnnuaireFhirDossierClinique(JSON, "http://127.0.0.1:1");

            assertThat(annuaire.rechercher("Tremblay")).isEmpty();
            assertThat(annuaire.parNam(new NumeroAssuranceMaladie("TREL48031212"))).isEmpty();
        }
    }
}
