package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Adaptateur OpenID Connect — ce que l'on accepte d'un fournisseur.
 *
 * <p><strong>Ce que ces essais ne prouvent pas.</strong> Ils n'établissent pas que la fédération
 * fonctionne : cela demande Entra ID ou le Service d'authentification gouvernemental, et ni la
 * découverte, ni la validation de signature, ni la propagation de déconnexion ne peuvent être
 * éprouvées ici. Ce sont des essais de forme, et l'adaptateur reste non vérifié tant qu'un
 * fournisseur réel n'a pas été branché.
 *
 * <p><strong>Ce qu'ils prouvent.</strong> Que rien de ce qu'un fournisseur peut rendre — panne,
 * réponse vide, jeton absent, jeton mal formé, revendication manquante — n'aboutit à une identité
 * attestée. C'est la seule chose qui compte ici : une attestation de complaisance ouvrirait une
 * session au nom de quelqu'un d'autre.
 */
class FederationOidcTest {

    private static final String AUTORISATION = "https://idp.exemple.quebec/oauth2/authorize";
    private static final String JETON = "https://idp.exemple.quebec/oauth2/token";
    private static final String RETOUR = "https://telesoin.exemple.quebec/api/session/federation/retour";

    private RestClient.Builder constructeur;
    private MockRestServiceServer serveur;
    private final ObjectMapper lecteur = new ObjectMapper();

    @BeforeEach
    void preparer() {
        constructeur = RestClient.builder();
        serveur = MockRestServiceServer.bindTo(constructeur).build();
    }

    private FederationOidc federation() {
        return new FederationOidc(constructeur.build(), lecteur, AUTORISATION, JETON,
                "telesoin", "secret-du-client", RETOUR, "preferred_username",
                "Annuaire de l'établissement");
    }

    /** Jeton d'identité factice : trois parties, dont seule la charge utile est lue. */
    private static String jetonPortant(String chargeUtile) {
        String encode = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(chargeUtile.getBytes(StandardCharsets.UTF_8));
        return "entete." + encode + ".signature";
    }

    @Test
    void elle_se_declare_configuree_et_se_nomme() {
        assertThat(federation().estConfigure()).isTrue();
        assertThat(federation().libelle()).isEqualTo("Annuaire de l'établissement");
    }

    @Test
    void l_adresse_d_autorisation_porte_l_etat_et_l_adresse_de_retour() {
        String adresse = federation().adresseDAutorisation("etat-imprevisible+/=");

        assertThat(adresse).startsWith(AUTORISATION + "?");
        assertThat(adresse).contains("response_type=code");
        assertThat(adresse).contains("client_id=telesoin");
        // Encodés : un état contenant « + » ou « / » serait autrement tronqué ou déformé, et la
        // comparaison au retour échouerait sur une connexion pourtant légitime.
        assertThat(adresse).contains("state=etat-imprevisible%2B%2F%3D");
        assertThat(adresse).contains("redirect_uri=https%3A%2F%2Ftelesoin.exemple.quebec");
        // Le secret du client n'a rien à faire dans une adresse que le navigateur affiche, met en
        // favori et transmet dans l'en-tête de provenance.
        assertThat(adresse).doesNotContain("secret-du-client");
    }

    @Test
    void une_attestation_complete_rend_l_identifiant_en_minuscules() {
        // L'identifiant sert de clef de recherche du compte : « INF.Tremblay » et « inf.tremblay »
        // désignent la même personne, et l'annuaire ne garantit pas la casse.
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"" + jetonPortant("{\"preferred_username\":\"INF.Tremblay\"}")
                        + "\"}", MediaType.APPLICATION_JSON));

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).contains("inf.tremblay");
        serveur.verify();
    }

    @Test
    void le_champ_lu_est_celui_que_l_etablissement_a_designe() {
        // Les fournisseurs ne s'accordent pas : « preferred_username » chez l'un, « upn » ou
        // « email » chez l'autre. Imposer un champ obligerait à renommer les comptes.
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"" + jetonPortant("{\"upn\":\"inf.tremblay@exemple.quebec\"}")
                        + "\"}", MediaType.APPLICATION_JSON));

        FederationOidc surUpn = new FederationOidc(constructeur.build(), lecteur, AUTORISATION,
                JETON, "telesoin", "secret", RETOUR, "upn", "Annuaire");

        assertThat(surUpn.identifiantAtteste("un-code", "un-etat"))
                .contains("inf.tremblay@exemple.quebec");
    }

    @Test
    void un_fournisseur_en_panne_n_atteste_rien() {
        // L'absence vaut refus. Un adaptateur qui laisserait remonter l'exception ferait apparaître
        // une erreur de serveur là où il faut une redirection vers l'écran de connexion.
        serveur.expect(requestTo(JETON)).andRespond(withServerError());

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }

    @Test
    void une_reponse_sans_jeton_d_identite_n_atteste_rien() {
        // Un jeton d'accès seul n'atteste d'aucune identité : il autorise à appeler une interface,
        // ce qui n'est pas la même chose que dire qui l'on est.
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"access_token\":\"jeton-d-acces\"}", MediaType.APPLICATION_JSON));

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }

    @Test
    void un_jeton_vide_n_atteste_rien() {
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"\"}", MediaType.APPLICATION_JSON));

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }

    @Test
    void un_jeton_mal_forme_n_atteste_rien() {
        // Deux points séparent trois parties. Un jeton d'une seule partie n'est pas un jeton, et
        // tenter d'en lire la charge utile ferait remonter une exception jusqu'au navigateur.
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"pas-un-jeton\"}", MediaType.APPLICATION_JSON));

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }

    @Test
    void une_charge_utile_illisible_n_atteste_rien() {
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"" + jetonPortant("ceci n'est pas du JSON") + "\"}",
                MediaType.APPLICATION_JSON));

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }

    @Test
    void une_revendication_absente_ou_vide_n_atteste_rien() {
        /*
         * Le contrôle le plus important de la série.
         *
         * Un jeton parfaitement valide dont le champ attendu manque doit refuser, jamais rendre
         * une chaîne vide : cette chaîne servirait ensuite de clef de recherche du compte, et le
         * jour où un compte porterait un identifiant vide, n'importe quelle attestation ouvrirait
         * sa session.
         */
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"" + jetonPortant("{\"sub\":\"abc-123\"}") + "\"}",
                MediaType.APPLICATION_JSON));
        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();

        serveur.reset();
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "{\"id_token\":\"" + jetonPortant("{\"preferred_username\":\"   \"}") + "\"}",
                MediaType.APPLICATION_JSON));
        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }

    @Test
    void une_reponse_illisible_du_fournisseur_n_atteste_rien() {
        serveur.expect(requestTo(JETON)).andRespond(withSuccess(
                "ce n'est pas du JSON", MediaType.APPLICATION_JSON));

        assertThat(federation().identifiantAtteste("un-code", "un-etat")).isEmpty();
    }
}
