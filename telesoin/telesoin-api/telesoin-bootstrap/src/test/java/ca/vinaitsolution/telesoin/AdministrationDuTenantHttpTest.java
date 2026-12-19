package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * US-635 (ADR-0240) — par la voie HTTP, sous les seuls droits du rôle de départ « Administration de
 * l'établissement » : chaque lecture d'un écran d'administration est servie, chaque lecture clinique est refusée.
 *
 * <p>La liste des lectures d'administration est celle que font les écrans de la page « Administration » à leur
 * ouverture; un écran ajouté à cette page ajoute ici ses lectures. Seul le dictionnaire de données en est absent : il
 * lit le catalogue de PostgreSQL, que H2 n'imite pas; sa permission est vérifiée par {@code AdministrationDuTenantTest}.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-administration-du-tenant;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Administration du tenant par HTTP : toute l'administration, aucune lecture clinique (US-635)")
class AdministrationDuTenantHttpTest {

    private static final String LOUISE = "11111111-1111-4111-8111-111111111111";

    static final List<String> LECTURES_D_ADMINISTRATION = List.of(
            "/api/administration/comptes", "/api/administration/roles", "/api/administration/roles/permissions",
            "/api/administration/roles/incompatibilites", "/api/administration/roles/matrice",
            "/api/administration/referentiels", "/api/administration/parametres", "/api/administration/libelles",
            "/api/administration/cycles-de-vie", "/api/administration/cycles-de-vie/permissions-exigibles",
            "/api/administration/clients-externes", "/api/administration/regles-des-types-de-partenaires",
            "/api/administration/soutien/acces", "/api/administration/donnees/paquets",
            "/api/administration/donnees/demandes", "/api/administration/import-de-demarrage/format",
            "/api/administration/import-de-demarrage/rapports",
            "/api/organisation/territoires", "/api/organisation/points-de-service", "/api/organisation/equipes",
            "/api/organisation/mes-equipes", "/api/organisation/parametres-locaux",
            "/api/organisation/rattachements/intervenants", "/api/registre-usagers/rattachements",
            "/api/registre-usagers/charge-des-territoires", "/api/communication/reglage-des-rappels",
            "/api/protocoles", "/api/questionnaires", "/api/questionnaires/series",
            "/api/questionnaires/types-de-question", "/api/questionnaires/provenances",
            "/api/questionnaires/sources-de-preremplissage", "/api/questionnaires/applicabilite/dimensions",
            "/api/questionnaires/referentiels", "/api/interventions/gabarits",
            "/api/plans-d-intervention/types", "/api/plans-d-intervention/ciblages",
            "/api/plans-d-intervention/gabarits", "/api/signatures/regles",
            "/api/interfaces/suivi", "/api/interfaces/messages", "/api/facturation/formats",
            "/api/conservation/calendrier", "/api/conservation/gels", "/api/conservation/epurations",
            "/api/conservation/archives", "/api/destructions", "/api/gouvernance-ia", "/api/evenements-de-securite",
            "/api/utilisation/journal", "/api/consignation/references", "/api/consignation/regles",
            "/api/dictionnaire-des-interventions", "/api/partenaires",
            "/api/etablissement/modules", "/api/soutien/demandes", "/api/objets-connectes/modeles");

    static final List<String> LECTURES_CLINIQUES = List.of(
            "/api/tableau-bord/alertes", "/api/tableau-bord/cohorte", "/api/registre-usagers",
            "/api/registre-usagers/" + LOUISE, "/api/registre-usagers/" + LOUISE + "/fiche",
            "/api/registre-usagers/" + LOUISE + "/consignes-de-securite",
            "/api/registre-usagers/" + LOUISE + "/dossier/chronologie",
            "/api/registre-usagers/" + LOUISE + "/dossier/export",
            "/api/usagers/" + LOUISE + "/sante", "/api/usagers/" + LOUISE + "/interpretations",
            "/api/interpretations/en-attente", "/api/taches", "/api/demandes", "/api/planification/agenda",
            "/api/services-rendus/ecarts", "/api/interventions/usagers/" + LOUISE,
            "/api/plans-d-intervention/usagers/" + LOUISE, "/api/communication/usagers/" + LOUISE + "/messages",
            "/api/dossier-sante/usagers/" + LOUISE + "/pieces-jointes",
            "/api/formulaires/usagers/" + LOUISE + "/saisies", "/api/signatures/a-traiter",
            "/api/interfaces/changements-de-situation", "/api/interfaces/iclsc/faits", "/api/charges/cas",
            "/api/mandats-partenaires", "/api/extraction/dictionnaire");

    @Autowired
    private TestRestTemplate client;

    static List<String> lecturesDAdministration() {
        return LECTURES_D_ADMINISTRATION;
    }

    static List<String> lecturesCliniques() {
        return LECTURES_CLINIQUES;
    }

    private ResponseEntity<String> lire(String adresse) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "admin.capitale");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION");
        return client.exchange(adresse, HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lecturesDAdministration")
    @DisplayName("chaque lecture d'un écran d'administration est servie à l'administration")
    void administrationServie(String adresse) {
        ResponseEntity<String> reponse = lire(adresse);

        assertThat(reponse.getStatusCode().is2xxSuccessful()).as("%s → %s %s", adresse, reponse.getStatusCode(),
                reponse.getBody()).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lecturesCliniques")
    @DisplayName("chaque lecture clinique est refusée à l'administration, par un 403 lisible")
    void cliniqueRefusee(String adresse) {
        ResponseEntity<String> reponse = lire(adresse);

        assertThat(reponse.getStatusCode()).as("%s → %s", adresse, reponse.getBody()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
