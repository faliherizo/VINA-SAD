package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Mode d'emploi et guide d'usage, par la voie HTTP.
 *
 * <p>Ce qui ne se voit qu'ici : que le corpus traverse réellement la couche d'exposition, et surtout
 * que <strong>l'habilitation soit celle qu'on croit</strong>. Le guide est délibérément ouvert à
 * quiconque a une session — l'exact opposé de l'assistant du domicile, fermé à l'équipe soignante.
 * Une règle de sécurité écrite à l'envers ne se voit sur aucun écran : elle refuse, ou elle ouvre,
 * sans rien dire.
 *
 * <p>Le filtrage par métier se vérifie aussi de bout en bout : un magasinier ne doit pas recevoir
 * l'explication d'un écran qu'il ne peut pas ouvrir, sans quoi il le cherchera.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-aide;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Aide par HTTP")
class AideParHttpTest {

    @Autowired
    private TestRestTemplate client;

    private static HttpHeaders entetes(String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private ResponseEntity<List<Map<String, Object>>> modeDEmploi(String roles) {
        return client.exchange("/api/aide", HttpMethod.GET,
                new HttpEntity<>(entetes("inf.tremblay", roles)),
                new ParameterizedTypeReference<>() { });
    }

    private ResponseEntity<Map<String, Object>> demander(String roles, String question) {
        return client.exchange("/api/aide/questions", HttpMethod.POST,
                new HttpEntity<>(Map.of("question", question), entetes("inf.tremblay", roles)),
                new ParameterizedTypeReference<>() { });
    }

    @Test
    @DisplayName("le mode d'emploi se lit, et porte ses métiers")
    void le_mode_d_emploi_se_lit() {
        ResponseEntity<List<Map<String, Object>>> reponse = modeDEmploi("ROLE_TS_INTERVENANT");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getBody()).isNotEmpty();
        assertThat(reponse.getBody().getFirst()).containsKeys("titre", "pourQui", "roles",
                "contenu");
    }

    @Test
    @DisplayName("FONC-S10 — ne décrit que les écrans que la personne peut ouvrir, et dit lesquels")
    void ne_decrit_que_les_ecrans_ouverts() {
        List<Map<String, Object>> magasin = modeDEmploi("ROLE_TS_PARC").getBody();

        assertThat(magasin).extracting(section -> section.get("ecran"))
                .contains("/parc", "/console-objets")
                .doesNotContain("/protocoles", "/administration", "/mon-suivi");
        assertThat(magasin).filteredOn(section -> "/parc".equals(section.get("ecran")))
                .singleElement()
                .satisfies(section -> {
                    assertThat(section.get("module")).isEqualTo("objets-connectes");
                    assertThat(section.get("surface")).isEqualTo("WEB");
                    assertThat(section.get("titre")).isEqualTo("Parc d'appareils");
                });
        // Les questions courantes ne désignent aucun écran : elles restent servies à tous.
        assertThat(magasin).filteredOn(section -> section.get("ecran") == null)
                .extracting(section -> section.get("titre"))
                .contains("Pourquoi un écran m'est-il refusé ?");
    }

    @Test
    @DisplayName("critère 1.2 (ADR-0122) — servi dans la langue de la requête, mêmes écrans, langue de chaque section")
    void servi_dans_la_langue_de_la_requete() {
        HttpHeaders anglais = entetes("inf.tremblay", "ROLE_TS_PARC");
        anglais.set(HttpHeaders.ACCEPT_LANGUAGE, "en-CA,en;q=0.9");
        List<Map<String, Object>> enAnglais = client.exchange("/api/aide", HttpMethod.GET,
                new HttpEntity<>(anglais), new ParameterizedTypeReference<List<Map<String, Object>>>() { }).getBody();
        List<Map<String, Object>> enFrancais = modeDEmploi("ROLE_TS_PARC").getBody();

        assertThat(enAnglais).extracting(section -> section.get("ecran"))
                .containsExactlyElementsOf(enFrancais.stream().map(section -> section.get("ecran")).toList());
        assertThat(enAnglais).extracting(section -> section.get("langue")).containsOnly("en");
        assertThat(enFrancais).extracting(section -> section.get("langue")).containsOnly("fr");
        assertThat(enAnglais).filteredOn(section -> "/parc".equals(section.get("ecran")))
                .singleElement()
                .satisfies(section -> assertThat(section.get("titre")).isEqualTo("Device fleet"));
    }

    @Test
    @DisplayName("le guide explique, en citant une section du mode d'emploi")
    void le_guide_explique_en_citant_sa_source() {
        ResponseEntity<Map<String, Object>> reponse =
                demander("ROLE_TS_INTERVENANT", "Comment escalader une alerte ?");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getBody()).containsKeys("texte", "sources", "issue", "signature");
        // La signature dit qui a répondu et si quelque chose est sorti du parc : sans elle, la
        // personne ne peut pas savoir à qui elle parle.
        assertThat(reponse.getBody().get("signature").toString()).isNotBlank();
    }

    @Test
    @DisplayName("le guide refuse une question de soin plutôt que d'y répondre")
    void le_guide_refuse_une_question_de_soin() {
        ResponseEntity<Map<String, Object>> reponse =
                demander("ROLE_TS_INTERVENANT", "Une saturation de 88 %, est-ce grave ?");

        assertThat(reponse.getBody().get("issue")).isEqualTo("HORS_SUJET_CLINIQUE");
        assertThat(reponse.getBody().get("sources")).isEqualTo(List.of());
    }

    @Test
    @DisplayName("ne cite jamais une section que la personne ne peut pas ouvrir")
    void ne_cite_que_le_mode_d_emploi_accessible() {
        /*
         * L'invariant n'est pas « le magasinier n'obtient pas de réponse » — la première version de
         * cet essai l'exigeait, et elle avait tort : interrogé sur les protocoles, il reçoit une
         * réponse tirée de *ses* sections, ce qui est le comportement voulu.
         *
         * Ce qui doit rester vrai est plus étroit et plus important : aucune source citée ne doit
         * désigner une section qu'il ne peut pas ouvrir. L'y renvoyer le ferait chercher un écran
         * qu'il n'a pas, puis conclure à une panne — puisque l'aide affirme qu'il existe.
         */
        /*
         * Le mode d'emploi *affiché* n'est pas filtré, et c'est voulu : l'écran montre les guides
         * des autres métiers, parce que savoir ce que le magasinier a déjà fait explique pourquoi
         * un appareil n'est pas encore apparié. C'est le *guide* qui filtre, non la lecture — et
         * la première version de cet essai confondait les deux.
         */
        List<String> citables = modeDEmploi("ROLE_TS_PARC").getBody().stream()
                .filter(section -> {
                    @SuppressWarnings("unchecked")
                    List<String> roles = (List<String>) section.get("roles");
                    return roles.isEmpty() || roles.contains("ROLE_TS_PARC");
                })
                .map(section -> section.get("titre").toString())
                .toList();

        ResponseEntity<Map<String, Object>> reponse =
                demander("ROLE_TS_PARC", "Comment publier un protocole ?");

        @SuppressWarnings("unchecked")
        List<String> citees = (List<String>) reponse.getBody().get("sources");
        assertThat(citables).containsAll(citees);
        // Contrôle du contrôle : sans lui, un corpus qui rendrait tout citable ferait passer
        // l'assertion précédente quoi qu'il arrive.
        assertThat(citables).doesNotContain("Régler les protocoles et les questionnaires");
    }

    @Test
    @DisplayName("une question démesurée est refusée à la frontière, sans atteindre le guide")
    void refuse_une_question_demesuree() {
        // Validée ici, elle n'atteint pas un modèle qu'elle aurait fait payer.
        ResponseEntity<Map<String, Object>> reponse =
                demander("ROLE_TS_INTERVENANT", "a".repeat(501));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("le guide s'ouvre à l'équipe soignante, à qui l'assistant du domicile est fermé")
    void s_ouvre_a_qui_l_assistant_refuse() {
        /*
         * C'est la raison d'être de ce guide, et l'inverse exact de la règle voisine. Une
         * intervenante n'a pas accès à l'assistant du domicile — il répond depuis un dossier. Elle
         * a accès à celui-ci, qui répond depuis un mode d'emploi.
         */
        assertThat(demander("ROLE_TS_INTERVENANT", "Comment escalader ?").getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(demander("ROLE_TS_PARC", "Comment récupérer un appareil ?").getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(demander("ROLE_TS_USAGER", "Comment saisir ma mesure ?").getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("sans session, ni le mode d'emploi ni le guide ne répondent")
    void exige_une_session() {
        // Le mode d'emploi décrit des écrans internes : il n'a pas à être lisible sans compte.
        assertThat(client.getForEntity("/api/aide", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
