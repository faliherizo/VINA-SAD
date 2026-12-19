package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Choix du moteur du guide d'usage.
 *
 * <p>Le guide est le traitement le moins sensible de la plateforme — ce qui part au modèle est une
 * documentation. Le risque tient à la question, qu'une personne écrit : rien ne l'empêche d'y taper
 * un nom. D'où un défaut local, et une adresse sans valeur par défaut.
 */
class ConfigurationGuideTest {

    private final ConfigurationGuide configuration = new ConfigurationGuide();
    private final ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();

    private GuideDeLApplication choisir(String moteur, String modele, String url) {
        return configuration.guideDeLApplication(moteur, modele, "", url, "Fournisseur", true,
                lecteur);
    }

    @Test
    @DisplayName("sans configuration, le guide reste dans le parc")
    void le_defaut_ne_transmet_rien() {
        assertThat(choisir("local", "", "").transmetHorsDuParc()).isFalse();
    }

    @Test
    @DisplayName("un moteur inconnu retombe sur le local plutôt que de deviner")
    void un_moteur_inconnu_retombe_sur_le_local() {
        // Une faute de frappe fait obtenir moins, jamais plus.
        assertThat(choisir("ouvertt", "", "").transmetHorsDuParc()).isFalse();
        assertThat(choisir(null, "", "").transmetHorsDuParc()).isFalse();
        assertThat(choisir("  LOCAL ", "", "").transmetHorsDuParc()).isFalse();
    }

    @Test
    @DisplayName("le moteur ouvert exige l'adresse de son fournisseur")
    void le_moteur_ouvert_exige_une_adresse() {
        /*
         * Sans valeur par défaut, et c'est le point : une adresse par défaut pointant vers un
         * fournisseur commercial ferait sortir des questions du Québec sur une ligne omise.
         */
        assertThatThrownBy(() -> choisir("ouvert", "un-modele", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("url-base");
    }

    @Test
    @DisplayName("le moteur ouvert exige le nom du modèle")
    void le_moteur_ouvert_exige_un_modele() {
        assertThatThrownBy(() -> choisir("ouvert", "", "https://exemple.quebec/v1/chat"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("modele");
    }

    @Test
    @DisplayName("un modèle hébergé par l'établissement se configure sans clef")
    void un_modele_heberge_se_configure_sans_clef() {
        // Un modèle installé sur les serveurs de l'établissement n'a pas de clef à présenter.
        // L'exiger lui interdirait la seule configuration où rien ne sort.
        GuideDeLApplication guide = configuration.guideDeLApplication("ouvert", "mistral-local",
                "", "https://ia.interne.etablissement.qc/v1/chat", "Interne", false, lecteur);

        assertThat(guide.transmetHorsDuParc()).isFalse();
        assertThat(guide.signature()).contains("mistral-local").contains("Interne");
    }

    @Test
    @DisplayName("un fournisseur externe se déclare hors du parc")
    void un_fournisseur_externe_se_declare() {
        GuideDeLApplication guide = configuration.guideDeLApplication("ouvert", "gpt-5", "clef",
                "https://api.openai.com/v1/chat/completions", "OpenAI", true, lecteur);

        assertThat(guide.transmetHorsDuParc()).isTrue();
    }

    @Test
    @DisplayName("le fournisseur non nommé reste dicible dans la signature")
    void nomme_le_fournisseur_meme_lorsqu_il_n_est_pas_declare() {
        // La personne doit pouvoir savoir qui lui a répondu ; une signature muette ne le dit pas.
        GuideDeLApplication guide = configuration.guideDeLApplication("ouvert", "un-modele", "",
                "https://exemple.quebec/v1/chat", "", true, lecteur);

        assertThat(guide.signature()).contains("fournisseur déclaré");
    }
}
