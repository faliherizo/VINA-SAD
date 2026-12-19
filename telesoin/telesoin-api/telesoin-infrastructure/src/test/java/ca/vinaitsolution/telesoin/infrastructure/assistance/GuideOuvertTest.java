package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ca.vinaitsolution.telesoin.domain.assistance.GuideIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Guide d'usage confié à un modèle — ce que l'on accepte du fournisseur.
 *
 * <p>Ce qui est éprouvé n'est pas la qualité des réponses, qui dépend du modèle : c'est que
 * <strong>rien de ce qu'un fournisseur peut rendre ne franchisse les règles de la plateforme</strong>.
 * Une réponse tronquée, un filtre de contenu déclenché, une issue inventée : tous doivent aboutir
 * au même endroit — le guide se tait, et le mode d'emploi reste sous les yeux.
 */
class GuideOuvertTest {

    private static final String ADRESSE = "https://modele.exemple.quebec/v1/chat/completions";

    private RestClient.Builder constructeur;
    private MockRestServiceServer serveur;
    private final ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();

    @BeforeEach
    void preparer() {
        constructeur = RestClient.builder().baseUrl(ADRESSE);
        serveur = MockRestServiceServer.bindTo(constructeur).build();
    }

    private GuideOuvert guide() {
        return new GuideOuvert(constructeur.build(), lecteur, "modele-quebec",
                "Fournisseur souverain", false);
    }

    private static QuestionDUsage question() {
        return new QuestionDUsage("Comment escalader une alerte ?",
                "une intervenante qui suit une cohorte",
                List.of(new SectionDAide("Suivre sa cohorte", "Intervenante",
                        List.of(Role.ROLE_TS_INTERVENANT), "Le bouton Escalader demande un motif.")),
                Instant.parse("2026-08-25T12:00:00Z"));
    }

    private static String enveloppe(String structure) {
        return "{\"choices\":[{\"message\":{\"content\":" + structure + "}}]}";
    }

    @Test
    @DisplayName("une question de soin repérée est refusée sans partir vers le modèle")
    void une_question_de_soin_ne_part_pas() {
        QuestionDUsage deSoin = new QuestionDUsage("Une SATURATION de 88 %, est-ce grave ?",
                "une intervenante qui suit une cohorte", question().modeDEmploi(),
                Instant.parse("2026-08-25T12:00:00Z"));

        // Aucune requête n'est attendue : le serveur d'essai échouerait au premier appel.
        ReponseDUsage reponse = guide().repondre(deSoin);

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
        assertThat(reponse.texte()).contains("jugement clinique");
        assertThat(reponse.sources()).isEmpty();
        serveur.verify();
    }

    @Test
    @DisplayName("rend l'explication telle que le modèle l'a produite, avec sa source")
    void rend_une_explication_sourcee() {
        serveur.expect(requestTo(ADRESSE)).andRespond(withSuccess(enveloppe("""
                "{\\"texte\\":\\"Le bouton Escalader demande un motif.\\",\
                \\"sources\\":[\\"Suivre sa cohorte\\"],\\"issue\\":\\"EXPLIQUEE\\"}"
                """), MediaType.APPLICATION_JSON));

        ReponseDUsage reponse = guide().repondre(question());

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.EXPLIQUEE);
        assertThat(reponse.sources()).containsExactly("Suivre sa cohorte");
        serveur.verify();
    }

    @Test
    @DisplayName("transmet la consigne, le mode d'emploi et le schéma strict")
    void transmet_ce_qu_il_faut_au_fournisseur() {
        serveur.expect(requestTo(ADRESSE))
                .andExpect(requete -> {
                    JsonNode envoye = lire(new String(
                            ((MockClientHttpRequest) requete).getBodyAsBytes(),
                            StandardCharsets.UTF_8));
                    // La consigne part telle quelle : c'est elle qui interdit l'avis clinique et
                    // l'invention d'un nom d'écran.
                    assertThat(envoye.path("messages").path(0).path("content").asString())
                            .isEqualTo(ConsigneDuGuide.TEXTE);
                    // Le mode d'emploi part avec la question : sans lui, le modèle répondrait de
                    // mémoire, c'est-à-dire d'après d'autres logiciels.
                    assertThat(envoye.path("messages").path(1).path("content").asString())
                            .contains("Suivre sa cohorte");
                    // Sans « strict », la plupart des fournisseurs cessent de garantir la structure.
                    assertThat(envoye.path("response_format").path("json_schema").path("strict")
                            .asBoolean()).isTrue();
                    // Le schéma part tel que le code le déclare : c'est cet essai, et non une
                    // relecture à chaque question, qui garantit qu'il est du JSON valide.
                    assertThat(envoye.path("response_format").path("json_schema").path("schema"))
                            .isEqualTo(lire(ConsigneDuGuide.SCHEMA));
                    assertThat(envoye.path("temperature").asInt()).isZero();
                })
                .andRespond(withSuccess(enveloppe("""
                        "{\\"texte\\":\\"Rien.\\",\\"sources\\":[],\\"issue\\":\\"INTROUVABLE\\"}"
                        """), MediaType.APPLICATION_JSON));

        guide().repondre(question());
        serveur.verify();
    }

    @Test
    @DisplayName("laisse le domaine refuser une explication sans source")
    void ne_laisse_pas_passer_une_explication_sans_source() {
        // Le refus vient du domaine, non de l'adaptateur : quel que soit le fournisseur, une
        // réponse qui ne cite rien n'atteint pas l'écran.
        serveur.expect(requestTo(ADRESSE)).andRespond(withSuccess(enveloppe("""
                "{\\"texte\\":\\"Allez dans Réglages avancés.\\",\\"sources\\":[],\
                \\"issue\\":\\"EXPLIQUEE\\"}"
                """), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> guide().repondre(question()))
                .isInstanceOf(GuideIndisponible.class)
                .hasMessageContaining("ne respecte pas les règles");
    }

    @Test
    @DisplayName("une section inventée fait taire le guide, même citée à côté d'une vraie, sans recopier son titre")
    void se_tait_devant_une_source_inventee() {
        serveur.expect(requestTo(ADRESSE)).andRespond(withSuccess(enveloppe("""
                "{\\"texte\\":\\"Ouvrez les réglages.\\",\
                \\"sources\\":[\\"Suivre sa cohorte\\",\\"Réglages avancés\\"],\\"issue\\":\\"EXPLIQUEE\\"}"
                """), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> guide().repondre(question()))
                .isInstanceOf(GuideIndisponible.class)
                .hasMessageContaining("absente du mode d'emploi")
                .hasMessageNotContaining("Réglages avancés");
    }

    @Test
    @DisplayName("une issue inconnue est traitée comme « introuvable », qui n'affirme rien")
    void retombe_sur_introuvable_devant_une_issue_inconnue() {
        /*
         * Un modèle peut rendre une valeur hors énumération malgré le schéma. Des trois issues,
         * « introuvable » est la seule qui n'affirme rien : la prendre par défaut fait dire au
         * guide qu'il ne sait pas, plutôt que d'expliquer sans source ou de refuser à tort.
         */
        serveur.expect(requestTo(ADRESSE)).andRespond(withSuccess(enveloppe("""
                "{\\"texte\\":\\"Je ne sais pas trop.\\",\\"sources\\":[],\\"issue\\":\\"PEUT_ETRE\\"}"
                """), MediaType.APPLICATION_JSON));

        assertThat(guide().repondre(question()).issue())
                .isEqualTo(ReponseDUsage.Issue.INTROUVABLE);
    }

    @Test
    @DisplayName("un refus clinique du modèle est rendu tel quel")
    void relaie_le_refus_clinique() {
        serveur.expect(requestTo(ADRESSE)).andRespond(withSuccess(enveloppe("""
                "{\\"texte\\":\\"Cela revient au jugement clinique.\\",\\"sources\\":[],\
                \\"issue\\":\\"HORS_SUJET_CLINIQUE\\"}"
                """), MediaType.APPLICATION_JSON));

        assertThat(guide().repondre(question()).issue())
                .isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
    }

    @Test
    @DisplayName("un fournisseur en panne fait taire le guide")
    void se_tait_quand_le_fournisseur_tombe() {
        serveur.expect(requestTo(ADRESSE)).andRespond(withServerError());

        assertThatThrownBy(() -> guide().repondre(question()))
                .isInstanceOf(GuideIndisponible.class);
    }

    @Test
    @DisplayName("une enveloppe sans contenu fait taire le guide")
    void se_tait_devant_une_enveloppe_vide() {
        serveur.expect(requestTo(ADRESSE))
                .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> guide().repondre(question()))
                .isInstanceOf(GuideIndisponible.class)
                .hasMessageContaining("aucune réponse");
    }

    @Test
    @DisplayName("un contenu qui n'est pas la structure attendue fait taire le guide")
    void se_tait_devant_du_texte_libre() {
        serveur.expect(requestTo(ADRESSE))
                .andRespond(withSuccess(enveloppe("\"Bonjour, je peux vous aider !\""),
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> guide().repondre(question()))
                .isInstanceOf(GuideIndisponible.class)
                .hasMessageContaining("illisible");
    }

    @Test
    @DisplayName("se nomme, et déclare si les données quittent le parc")
    void se_nomme_et_declare() {
        assertThat(guide().signature()).contains("modele-quebec").contains("Fournisseur souverain");
        assertThat(guide().transmetHorsDuParc()).isFalse();
        assertThat(new GuideOuvert(constructeur.build(), lecteur, "gpt", "OpenAI", true)
                .transmetHorsDuParc()).isTrue();
    }

    @Test
    @DisplayName("le schéma déclare exactement les champs de la structure attendue")
    void le_schema_ne_derive_pas_de_l_enregistrement() {
        /*
         * Le schéma est écrit à la main — le protocole l'exige tel quel — et l'enregistrement Java
         * est ce que Jackson relit. Rien n'oblige les deux à concorder, et un champ ajouté d'un
         * seul côté ne produirait aucune erreur : le modèle cesserait de le remplir, ce qui ne se
         * verrait qu'en clientèle.
         */
        Set<String> declares = lire(ConsigneDuGuide.SCHEMA).path("properties").propertyStream()
                .map(entree -> entree.getKey()).collect(Collectors.toSet());
        Set<String> attendus = Arrays.stream(ConsigneDuGuide.ReponseJson.class.getRecordComponents())
                .map(RecordComponent::getName).collect(Collectors.toSet());

        assertThat(declares).isEqualTo(attendus);
        assertThat(lire(ConsigneDuGuide.SCHEMA).path("required").valueStream()
                .map(JsonNode::asText).collect(Collectors.toSet())).isEqualTo(attendus);
    }

    @Test
    @DisplayName("le schéma énumère exactement les issues du domaine")
    void le_schema_enumere_les_issues_du_domaine() {
        // Une issue absente du schéma ne serait jamais rendue par le modèle ; une issue de trop
        // retomberait silencieusement sur « introuvable ».
        Set<String> declarees = lire(ConsigneDuGuide.SCHEMA)
                .path("properties").path("issue").path("enum").valueStream()
                .map(JsonNode::asText).collect(Collectors.toSet());

        assertThat(declarees).isEqualTo(Arrays.stream(ReponseDUsage.Issue.values())
                .map(Enum::name).collect(Collectors.toSet()));
    }

    private JsonNode lire(String texte) {
        try {
            return lecteur.readTree(texte);
        } catch (Exception erreur) {
            throw new IllegalStateException(erreur);
        }
    }

    @Test
    @DisplayName("sans section permise, la consigne le dit au lieu de laisser un vide")
    void consigneSansSection() {
        String exposee = ConsigneDuGuide.exposer(new QuestionDUsage("Comment fait-on ?",
                "une personne autorisée", List.of(), Instant.parse("2026-11-16T12:00:00Z")));

        assertThat(exposee).contains("(aucune section d'aide disponible)");
    }
}
