package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Assistant parlant le protocole ouvert — ce que l'on accepte du fournisseur.
 *
 * <p>Ce qui est éprouvé ici n'est pas la qualité d'un modèle : c'est que <strong>rien de ce qu'un
 * fournisseur peut rendre ne franchit les règles de la plateforme</strong>. Un modèle en surcharge,
 * un filtre de contenu déclenché, une réponse tronquée ou une réponse sans source doivent tous
 * aboutir au même endroit : l'assistant se tait et l'écran propose d'écrire à l'équipe.
 */
class AssistantOuvertTest {

    private static final String ADRESSE = "https://modele.exemple.quebec/v1/chat/completions";

    private RestClient.Builder constructeur;
    private MockRestServiceServer serveur;
    private final ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();

    @BeforeEach
    void preparer() {
        constructeur = RestClient.builder().baseUrl(ADRESSE);
        serveur = MockRestServiceServer.bindTo(constructeur).build();
    }

    private AssistantOuvert assistant() {
        return new AssistantOuvert(constructeur.build(), lecteur, "modele-quebec",
                "Fournisseur souverain", false);
    }

    private static QuestionDuDomicile question() {
        return new QuestionDuDomicile("Quand est ma prochaine mesure ?", "MPOC-1",
                "la personne suivie elle-même",
                List.of(new ElementDuDossier("vos mesures attendues",
                        "Saturation, attendue le 2026-08-26")),
                Instant.parse("2026-08-25T12:00:00Z"));
    }

    private static String enveloppe(String structure) {
        return "{\"choices\":[{\"message\":{\"content\":" + structure + "}}]}";
    }

    @Test
    void rend_une_reponse_sourcee_telle_que_le_modele_l_a_produite() {
        serveur.expect(requestTo(ADRESSE))
                .andRespond(withSuccess(enveloppe("""
                        "{\\"texte\\":\\"Votre saturation est attendue demain.\\",\
                        \\"sources\\":[\\"vos mesures attendues\\"],\
                        \\"orienteVersLEquipe\\":false,\\"motifDOrientation\\":null,\
                        \\"messageProposeALEquipe\\":null}"
                        """), MediaType.APPLICATION_JSON));

        ReponseAssistant reponse = assistant().repondre(question());

        assertThat(reponse.texte()).isEqualTo("Votre saturation est attendue demain.");
        assertThat(reponse.sources()).containsExactly("vos mesures attendues");
        assertThat(reponse.orienteVersLEquipe()).isFalse();
        serveur.verify();
    }

    @Test
    void transmet_la_consigne_et_le_schema_strict_au_fournisseur() {
        serveur.expect(requestTo(ADRESSE))
                .andExpect(requete -> {
                    JsonNode envoye = lire(new String(
                            ((org.springframework.mock.http.client.MockClientHttpRequest) requete)
                                    .getBodyAsBytes(), java.nio.charset.StandardCharsets.UTF_8));
                    // La consigne part telle quelle : c'est elle qui tient l'assistant hors du
                    // conseil clinique, et un fournisseur qui ne la recevrait pas n'aurait aucune
                    // raison de s'en tenir au dossier.
                    assertThat(envoye.path("messages").path(0).path("content").asString())
                            .isEqualTo(ConsigneDAssistance.TEXTE);
                    // « strict » et « additionalProperties: false » sont ce qui empêche le modèle
                    // de rendre du texte libre. Sans eux, la contrainte de structure n'est qu'un
                    // souhait.
                    assertThat(envoye.path("response_format").path("json_schema").path("strict")
                            .asBoolean()).isTrue();
                    assertThat(envoye.path("response_format").path("json_schema").path("schema")
                            .path("additionalProperties").asBoolean()).isFalse();
                    // Le schéma part tel que le code le déclare : c'est cet essai, et non une
                    // relecture à chaque question, qui garantit qu'il est du JSON valide.
                    assertThat(envoye.path("response_format").path("json_schema").path("schema"))
                            .isEqualTo(lire(AssistantOuvert.SCHEMA));
                    // Une aide qui reformule un dossier n'a rien à gagner à varier.
                    assertThat(envoye.path("temperature").asInt()).isZero();
                })
                .andRespond(withSuccess(enveloppe("""
                        "{\\"texte\\":\\"Rien n'est attendu de vous.\\",\
                        \\"sources\\":[\\"vos mesures attendues\\"],\
                        \\"orienteVersLEquipe\\":false,\\"motifDOrientation\\":null,\
                        \\"messageProposeALEquipe\\":null}"
                        """), MediaType.APPLICATION_JSON));

        assistant().repondre(question());
        serveur.verify();
    }

    @Test
    void ne_laisse_pas_passer_une_reponse_sans_source() {
        // Le refus vient du domaine, non de l'adaptateur : quel que soit le fournisseur, une
        // réponse tirée de ce que le modèle a lu ailleurs n'atteint pas l'écran.
        serveur.expect(requestTo(ADRESSE))
                .andRespond(withSuccess(enveloppe("""
                        "{\\"texte\\":\\"Prenez votre mesure le matin, c'est mieux.\\",\
                        \\"sources\\":[],\\"orienteVersLEquipe\\":false,\
                        \\"motifDOrientation\\":null,\\"messageProposeALEquipe\\":null}"
                        """), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> assistant().repondre(question()))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("ne respecte pas les règles");
    }

    @Test
    void un_fournisseur_en_panne_fait_taire_l_assistant() {
        serveur.expect(requestTo(ADRESSE)).andRespond(withServerError());

        assertThatThrownBy(() -> assistant().repondre(question()))
                .isInstanceOf(AssistanceIndisponible.class);
    }

    @Test
    void une_enveloppe_sans_contenu_fait_taire_l_assistant() {
        // Filtre de contenu déclenché, quota épuisé, réponse tronquée : l'enveloppe arrive, le
        // contenu manque. Rien ne doit être deviné à sa place.
        serveur.expect(requestTo(ADRESSE))
                .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> assistant().repondre(question()))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("aucune réponse exploitable");
    }

    @Test
    void un_contenu_qui_n_est_pas_la_structure_attendue_fait_taire_l_assistant() {
        serveur.expect(requestTo(ADRESSE))
                .andRespond(withSuccess(enveloppe("\"Bonjour, je suis là pour vous aider !\""),
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> assistant().repondre(question()))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("illisible");
    }

    @Test
    void la_signature_nomme_le_modele_et_le_fournisseur() {
        // La personne doit pouvoir savoir qui lui a répondu ; « aide automatisée » ne suffit pas.
        assertThat(assistant().signature())
                .contains("modele-quebec")
                .contains("Fournisseur souverain");
    }

    @Test
    void un_modele_heberge_par_l_etablissement_ne_transmet_pas_hors_du_parc() {
        assertThat(assistant().transmetHorsDuParc()).isFalse();
        assertThat(new AssistantOuvert(constructeur.build(), lecteur, "gpt", "OpenAI", true)
                .transmetHorsDuParc()).isTrue();
    }

    @Test
    void le_schema_declare_exactement_les_champs_de_la_structure_attendue() {
        /*
         * Le schéma est écrit à la main — le protocole l'exige tel quel — et l'enregistrement Java
         * est ce que Jackson relit. Rien n'oblige les deux à concorder, et un champ ajouté d'un
         * seul côté ne produirait aucune erreur : le modèle cesserait simplement de le remplir, ce
         * qui ne se verrait qu'en clientèle.
         */
        Set<String> declares = lire(AssistantOuvert.SCHEMA).path("properties").propertyStream()
                .map(entree -> entree.getKey()).collect(Collectors.toSet());
        Set<String> attendus = Arrays.stream(ConsigneDAssistance.ReponseJson.class
                        .getRecordComponents())
                .map(RecordComponent::getName).collect(Collectors.toSet());

        assertThat(declares).isEqualTo(attendus);

        Set<String> obligatoires = lire(AssistantOuvert.SCHEMA).path("required").valueStream()
                .map(JsonNode::asText).collect(Collectors.toSet());
        assertThat(obligatoires).isEqualTo(attendus);
    }

    private JsonNode lire(String texte) {
        try {
            return lecteur.readTree(texte);
        } catch (Exception erreur) {
            throw new IllegalStateException(erreur);
        }
    }
}
