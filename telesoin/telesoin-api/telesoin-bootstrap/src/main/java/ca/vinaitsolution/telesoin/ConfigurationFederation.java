package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.identite.AucuneFederation;
import ca.vinaitsolution.telesoin.domain.identite.FournisseurDIdentite;
import ca.vinaitsolution.telesoin.infrastructure.securite.FederationOidc;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Choix du fournisseur d'identité — même règle que pour l'assistant : rien par défaut.
 *
 * <p><strong>Sans configuration, aucune fédération.</strong> L'écran de connexion n'affiche alors
 * aucun bouton, et la connexion se fait par mot de passe et second facteur. Un défaut qui pointerait
 * vers un fournisseur ferait dépendre l'ouverture de session d'un service que personne n'a choisi.
 *
 * <p><strong>Réserve, à lire avant d'activer.</strong> Cet adaptateur n'a jamais été éprouvé contre
 * un fournisseur réel — ni Entra ID, ni le Service d'authentification gouvernemental. Il compile,
 * il est couvert par des essais de forme, et il lui manque la validation cryptographique de la
 * signature du jeton d'identité (voir {@link FederationOidc}). Il est livré comme un adaptateur
 * prêt à brancher, non comme un maillon vérifié.
 *
 * <p>Comme pour l'assistant, une configuration incomplète <strong>fait échouer le démarrage</strong>
 * plutôt que de retomber en silence sur le mot de passe : un bouton absent là où l'établissement
 * croit avoir activé sa fédération se remarquerait tard, et un bouton présent qui mène nulle part
 * ne se remarquerait qu'au premier utilisateur.
 */
@Configuration
public class ConfigurationFederation {

    private static final Duration DELAI_MAXIMAL = Duration.ofSeconds(15);

    @Bean
    public FournisseurDIdentite fournisseurDIdentite(
            @Value("${telesoin.federation.moteur:aucune}") String moteur,
            @Value("${telesoin.federation.autorisation:}") String autorisation,
            @Value("${telesoin.federation.jeton:}") String jeton,
            @Value("${telesoin.federation.identifiant-client:}") String identifiantClient,
            @Value("${telesoin.federation.secret-client:}") String secretClient,
            @Value("${telesoin.federation.retour:}") String retour,
            @Value("${telesoin.federation.champ-identifiant:preferred_username}")
            String champIdentifiant,
            @Value("${telesoin.federation.libelle:}") String libelle,
            ObjectMapper lecteur) {

        String choisi = moteur == null ? "aucune" : moteur.strip().toLowerCase(Locale.ROOT);
        if (!"oidc".equals(choisi)) {
            // Toute autre valeur, y compris une faute de frappe, ne fédère rien. Une erreur de
            // configuration doit faire obtenir moins, jamais plus.
            return new AucuneFederation();
        }

        exiger(autorisation, "telesoin.federation.autorisation",
                "l'adresse d'autorisation du fournisseur");
        exiger(jeton, "telesoin.federation.jeton", "l'adresse d'échange du code contre un jeton");
        exiger(identifiantClient, "telesoin.federation.identifiant-client",
                "l'identifiant que le fournisseur a attribué à la plateforme");
        exiger(secretClient, "telesoin.federation.secret-client",
                "le secret associé, à fournir par variable d'environnement et jamais dans le dépôt");
        exiger(retour, "telesoin.federation.retour",
                "l'adresse de retour, qui doit être déclarée à l'identique chez le fournisseur");

        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout((int) DELAI_MAXIMAL.toMillis());
        fabrique.setReadTimeout((int) DELAI_MAXIMAL.toMillis());

        return new FederationOidc(RestClient.builder().requestFactory(fabrique).build(), lecteur,
                autorisation, jeton, identifiantClient, secretClient, retour,
                champIdentifiant == null || champIdentifiant.isBlank()
                        ? "preferred_username" : champIdentifiant,
                libelle == null || libelle.isBlank()
                        ? "le fournisseur d'identité de votre établissement" : libelle);
    }

    private static void exiger(String valeur, String propriete, String ceQueCest) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.federation.moteur=oidc exige %s — %s. Aucun repli silencieux sur le "
                            .formatted(propriete, ceQueCest)
                            + "mot de passe : un établissement qui croit avoir activé sa fédération "
                            + "doit l'apprendre au démarrage, non au premier utilisateur.");
        }
    }
}
