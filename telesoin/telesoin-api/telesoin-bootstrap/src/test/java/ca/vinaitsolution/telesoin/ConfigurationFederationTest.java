package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.FournisseurDIdentite;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/**
 * Le choix du fournisseur d'identité — c'est ici que se décide qui authentifie les soignants.
 *
 * <p>Comme pour l'assistant, cette classe ne calcule rien et ne se voit pas à l'écran. Elle décide
 * pourtant si l'ouverture de session dépend d'un service extérieur. Une erreur de branchement ne
 * produirait aucune panne — seulement un bouton absent là où l'établissement croit avoir activé sa
 * fédération, ou un bouton présent qui ne mène nulle part.
 *
 * <p>D'où la règle éprouvée ici : <strong>rien par défaut, et toute configuration incomplète échoue
 * au démarrage</strong>.
 */
class ConfigurationFederationTest {

    private final ConfigurationFederation configuration = new ConfigurationFederation();
    private final ObjectMapper lecteur = new ObjectMapper();

    private FournisseurDIdentite choisir(String moteur, String autorisation, String jeton,
                                         String client, String secret, String retour) {
        return configuration.fournisseurDIdentite(moteur, autorisation, jeton, client, secret,
                retour, "preferred_username", "Annuaire", lecteur);
    }

    private FournisseurDIdentite complet(String moteur) {
        return choisir(moteur, "https://idp.exemple.quebec/authorize",
                "https://idp.exemple.quebec/token", "telesoin", "secret",
                "https://telesoin.exemple.quebec/api/session/federation/retour");
    }

    @Test
    void sans_configuration_aucune_federation() {
        // Le défaut : la connexion se fait par mot de passe et second facteur, et l'écran de
        // connexion n'affiche aucun bouton.
        assertThat(complet("aucune").estConfigure()).isFalse();
        assertThat(choisir(null, "", "", "", "", "").estConfigure()).isFalse();
    }

    @Test
    void un_moteur_inconnu_ne_federe_rien_plutot_que_de_deviner() {
        // Une faute de frappe fait obtenir moins, jamais plus.
        assertThat(complet("oidc-v2").estConfigure()).isFalse();
        assertThat(complet("saml").estConfigure()).isFalse();
    }

    @Test
    void le_moteur_oidc_se_configure_sans_egard_a_la_casse() {
        assertThat(complet("  OIDC  ").estConfigure()).isTrue();
        assertThat(complet("oidc").libelle()).isEqualTo("Annuaire");
    }

    @Test
    void le_moteur_oidc_exige_chacune_de_ses_adresses() {
        /*
         * Aucun repli silencieux sur le mot de passe.
         *
         * Un établissement qui croit avoir activé sa fédération doit l'apprendre au démarrage du
         * serveur, non par le premier utilisateur qui appelle le soutien parce que le bouton a
         * disparu.
         */
        assertThatThrownBy(() -> choisir("oidc", "", "https://idp/token", "c", "s", "https://r"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.federation.autorisation");
        assertThatThrownBy(() -> choisir("oidc", "https://idp/auth", "", "c", "s", "https://r"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.federation.jeton");
        assertThatThrownBy(() -> choisir("oidc", "https://idp/auth", "https://idp/token", "", "s",
                "https://r"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("identifiant-client");
        assertThatThrownBy(() -> choisir("oidc", "https://idp/auth", "https://idp/token", "c", "",
                "https://r"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("secret-client");
        assertThatThrownBy(() -> choisir("oidc", "https://idp/auth", "https://idp/token", "c", "s",
                ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.federation.retour");
    }

    @Test
    void le_secret_du_client_se_reclame_par_variable_d_environnement() {
        // Le message dit où placer le secret. Un message qui n'en dirait rien conduirait à
        // l'écrire dans le fichier de configuration, et donc dans le dépôt.
        assertThatThrownBy(() -> choisir("oidc", "https://idp/auth", "https://idp/token", "c", "",
                "https://r"))
                .hasMessageContaining("jamais dans le dépôt");
    }

    @Test
    void un_libelle_absent_se_remplace_par_une_formule_neutre() {
        // Le bouton doit dire quelque chose : « Se connecter avec  » laisserait une phrase
        // tronquée sur l'écran de connexion.
        FournisseurDIdentite sansLibelle = configuration.fournisseurDIdentite("oidc",
                "https://idp/auth", "https://idp/token", "c", "s", "https://r", "", "", lecteur);

        assertThat(sansLibelle.libelle()).isEqualTo("le fournisseur d'identité de votre établissement");
    }
}
