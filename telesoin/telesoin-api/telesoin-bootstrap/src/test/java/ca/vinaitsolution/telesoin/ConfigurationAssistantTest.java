package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

/**
 * Le choix du moteur d'assistance — c'est ici que se décide qui reçoit des renseignements de santé.
 *
 * <p>Cette classe ne calcule rien et ne se voit pas à l'écran, ce qui la rend facile à négliger.
 * Elle décide pourtant, à elle seule, si les questions posées par une personne suivie à domicile
 * restent dans le parc informatique de l'établissement ou partent chez un tiers. Une erreur de
 * branchement ne produirait aucune panne : elle produirait un envoi silencieux.
 *
 * <p>D'où la règle éprouvée ici : <strong>toute configuration douteuse échoue au démarrage</strong>.
 * Un serveur qui refuse de démarrer se remarque ; un assistant qui répond sous une identité que
 * l'établissement n'a pas choisie ne se remarque pas.
 */
class ConfigurationAssistantTest {

    private final ConfigurationAssistant configuration = new ConfigurationAssistant();
    private final ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();

    private AssistantConversationnel choisir(String moteur, String modele, String cle, String url,
                                             boolean horsDuParc) {
        return configuration.assistantConversationnel(moteur, modele, cle, url, "Fournisseur",
                horsDuParc, lecteur);
    }

    @Test
    void sans_configuration_l_assistant_reste_dans_le_parc() {
        // Le défaut n'est pas neutre : c'est le seul réglage sous lequel aucun renseignement de
        // santé ne sort, et c'est pourquoi il doit être atteint sans que personne n'ait rien à
        // écrire.
        AssistantConversationnel assistant = choisir("local", "", "", "", true);

        assertThat(assistant.transmetHorsDuParc()).isFalse();
        assertThat(assistant.signature()).contains("aucune donnée transmise hors du parc");
    }

    @Test
    void un_moteur_inconnu_retombe_sur_le_local_plutot_que_de_deviner() {
        // Une faute de frappe dans un fichier de configuration ne doit pas faire sortir des
        // données. Elle fait obtenir moins, jamais plus.
        assertThat(choisir("openai-turbo", "", "", "", true).transmetHorsDuParc()).isFalse();
        assertThat(choisir(null, "", "", "", true).transmetHorsDuParc()).isFalse();
        assertThat(choisir("  LOCAL  ", "", "", "", true).transmetHorsDuParc()).isFalse();
    }

    @Test
    void le_moteur_anthropic_exige_sa_clef() {
        assertThatThrownBy(() -> choisir("anthropic", "claude-haiku-4-5", "", "", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY")
                .hasMessageContaining("Aucun repli");
    }

    @Test
    void le_moteur_anthropic_configure_se_declare_hors_du_parc() {
        AssistantConversationnel assistant =
                choisir("ANTHROPIC", "claude-haiku-4-5", "clef-d-essai", "", true);

        assertThat(assistant.transmetHorsDuParc()).isTrue();
        assertThat(assistant.signature()).contains("claude-haiku-4-5").contains("Anthropic");
    }

    @Test
    void le_moteur_ouvert_exige_l_adresse_de_son_fournisseur() {
        /*
         * Pas de valeur par défaut, et c'est le point de ce contrôle.
         *
         * Faire pointer par défaut vers un fournisseur commercial ferait sortir des renseignements
         * de santé du Québec sur une simple ligne oubliée. Exiger l'adresse oblige à écrire noir
         * sur blanc à qui l'on parle.
         */
        assertThatThrownBy(() -> choisir("ouvert", "un-modele", "clef", "", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("url-base")
                .hasMessageContaining("qui recevra des renseignements de santé");
    }

    @Test
    void le_moteur_ouvert_refuse_le_modele_par_defaut_de_l_autre_moteur() {
        // « claude-haiku-4-5 » est la valeur par défaut de la propriété commune. La laisser passer
        // ferait demander à un fournisseur tiers un modèle qu'il ne connaît pas, et l'assistant
        // échouerait à la première question plutôt qu'au démarrage.
        assertThatThrownBy(() -> choisir("ouvert", "claude-haiku-4-5", "clef",
                "https://exemple.quebec/v1/chat/completions", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.assistant.modele");
    }

    @Test
    void un_modele_heberge_par_l_etablissement_se_configure_sans_clef() {
        // Un modèle installé sur les serveurs de l'établissement n'a pas de clef d'accès à
        // présenter. Exiger la clef lui interdirait la seule configuration où rien ne sort.
        AssistantConversationnel assistant = choisir("ouvert", "mistral-local", "",
                "https://ia.interne.etablissement.qc/v1/chat/completions", false);

        assertThat(assistant.transmetHorsDuParc()).isFalse();
        assertThat(assistant.signature()).contains("mistral-local").contains("Fournisseur");
    }

    @Test
    void un_fournisseur_externe_se_declare_hors_du_parc() {
        assertThat(choisir("ouvert", "gpt-5", "clef",
                "https://api.openai.com/v1/chat/completions", true).transmetHorsDuParc()).isTrue();
    }
}
