package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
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
 * Second facteur d'authentification, par la voie HTTP.
 *
 * <p>Ce qui ne se voit qu'ici : que l'inscription traverse la couche d'exposition, que le secret
 * survive à un aller-retour en base, et surtout que la <strong>connexion en deux temps</strong>
 * fonctionne telle qu'une personne la vivra. Un essai de cas d'utilisation reçoit un dépôt en
 * mémoire ; il ne peut pas constater que le pas consommé a bien été écrit, ni que la session
 * refuse d'agir entre les deux étapes.
 *
 * <p>Le code temporel est calculé ici avec la même primitive que le serveur : c'est ce que fera le
 * téléphone de la personne, et cela vaut mieux que de figer une valeur qui deviendrait fausse à la
 * demi-minute suivante.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-second-facteur;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Second facteur par HTTP")
class SecondFacteurParHttpTest {

    private static final String COMPTE = "magasin.capitale";
    private static final String MOT_DE_PASSE = "Telesoin2026!";

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private CalculTotp calcul;

    /** En-têtes d'une administratrice : c'est elle qui désarme un facteur, jamais qui l'inscrit. */
    private static HttpHeaders entetesAdministration() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "admin.capitale");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION");
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    /**
     * Chaque scénario part d'un compte sans second facteur.
     *
     * <p>Ces essais partagent une base : sans ce nettoyage, l'un laissait un facteur actif que le
     * suivant trouvait en place, et l'amorce lui répondait « déjà actif » — un échec qui n'avait
     * rien à voir avec ce qu'il vérifiait. Des essais qui dépendent des restes du précédent
     * échouent dans un ordre et passent dans un autre, ce qui est la pire façon d'échouer.
     */
    @BeforeEach
    void repartirSansFacteur() {
        client.exchange("/api/second-facteur", HttpMethod.DELETE, new HttpEntity<>(entetes()),
                Void.class);
    }

    private static HttpHeaders entetes() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", COMPTE);
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_PARC");
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    /**
     * Code de la tranche suivante.
     *
     * <p>Nécessaire dès qu'un code vient d'être accepté : la règle d'usage unique refuse le même
     * pas une seconde fois, et la tolérance d'un pas rend celui-ci recevable. C'est aussi ce que
     * vivra la personne — le téléphone aura changé de code entre l'inscription et la connexion.
     */
    private String codeAuPasSuivant(String secret) {
        return calcul.codePour(secret,
                Instant.now().getEpochSecond() / CalculTotp.SECONDES_PAR_PAS + 1);
    }

    private String codeCourant(String secret) {
        return calcul.codePour(secret, Instant.now().getEpochSecond() / CalculTotp.SECONDES_PAR_PAS);
    }

    @Test
    @DisplayName("le parcours complet : inscrire, confirmer, puis se connecter en deux temps")
    void parcours_complet() {
        // --- 1. Aucun facteur au départ. C'est l'état de tous les comptes : il se déploie par
        // vagues, sans migration.
        ResponseEntity<Map<String, Object>> etat = client.exchange("/api/second-facteur",
                HttpMethod.GET, new HttpEntity<>(entetes()), new ParameterizedTypeReference<>() { });
        assertThat(etat.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(etat.getBody().get("configure")).isEqualTo(false);

        // --- 2. Amorce : le secret et l'adresse que lit un code graphique.
        ResponseEntity<Map<String, Object>> amorce = client.exchange("/api/second-facteur",
                HttpMethod.POST, new HttpEntity<>(entetes()),
                new ParameterizedTypeReference<>() { });
        assertThat(amorce.getStatusCode()).isEqualTo(HttpStatus.OK);
        String secret = amorce.getBody().get("secret").toString();
        assertThat(secret).isNotBlank();
        // L'émetteur figure dans l'adresse : sans lui, la personne verrait son identifiant dans une
        // liste de douze comptes sans savoir de quel service il s'agit.
        assertThat(amorce.getBody().get("adresseOtpauth").toString())
                .startsWith("otpauth://totp/")
                .contains("issuer=");

        // --- 3. Tant que ce n'est pas confirmé, rien n'est exigé : le facteur ne protège pas
        // encore, et c'est ce qui évite d'enfermer quelqu'un dehors.
        assertThat(ouvrirUneSession().getBody().get("secondFacteurExige")).isEqualTo(false);

        // --- 4. Confirmation : la personne prouve qu'elle sait produire un code.
        ResponseEntity<List<String>> secours = client.exchange("/api/second-facteur/confirmation",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("code", codeCourant(secret)), entetes()),
                new ParameterizedTypeReference<>() { });
        assertThat(secours.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(secours.getBody()).hasSize(8);

        // --- 5. Désormais, le mot de passe seul ne rend plus rien.
        ResponseEntity<Map<String, Object>> premiere = ouvrirUneSession();
        assertThat(premiere.getBody().get("secondFacteurExige")).isEqualTo(true);
        assertThat(premiere.getBody().get("nomAffichage")).isNull();
        assertThat(premiere.getBody().get("roles")).isEqualTo(List.of());
    }

    @Test
    @DisplayName("les codes de secours se renouvellent, et le facteur se retire")
    void renouvellement_et_retrait() {
        String secret = client.exchange("/api/second-facteur", HttpMethod.POST,
                new HttpEntity<>(entetes()), new ParameterizedTypeReference<Map<String, Object>>() { })
                .getBody().get("secret").toString();
        client.exchange("/api/second-facteur/confirmation", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", codeCourant(secret)), entetes()),
                new ParameterizedTypeReference<List<String>>() { });

        // Renouveler : c'est le geste qu'on fait quand on croit sa liste compromise.
        ResponseEntity<List<String>> renouveles = client.exchange("/api/second-facteur/codes-de-secours",
                HttpMethod.POST, new HttpEntity<>(entetes()),
                new ParameterizedTypeReference<>() { });
        assertThat(renouveles.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(renouveles.getBody()).hasSize(8);

        // Retirer : le compte revient au mot de passe seul, et la connexion redevient directe.
        assertThat(client.exchange("/api/second-facteur", HttpMethod.DELETE,
                new HttpEntity<>(entetes()), Void.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ouvrirUneSession().getBody().get("secondFacteurExige")).isEqualTo(false);
    }

    @Test
    @DisplayName("retirer le facteur d'autrui exige l'administration")
    void le_retrait_pour_autrui_est_reserve() {
        /*
         * C'est le point faible assumé du dispositif : ce geste ramène un compte au mot de passe
         * seul. L'ouvrir à tous reviendrait à offrir à chacun le moyen de désarmer la protection
         * de son voisin.
         */
        ResponseEntity<String> refuse = client.exchange(
                "/api/second-facteur/comptes/inf.tremblay", HttpMethod.DELETE,
                new HttpEntity<>(entetes()), String.class);

        assertThat(refuse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("le secret n'est jamais relu après l'inscription")
    void le_secret_ne_se_relit_pas() {
        // Le relire reviendrait à distribuer la clef du facteur à quiconque emprunte une session
        // ouverte — un poste laissé déverrouillé suffirait.
        client.exchange("/api/second-facteur", HttpMethod.POST, new HttpEntity<>(entetes()),
                new ParameterizedTypeReference<Map<String, Object>>() { });

        ResponseEntity<Map<String, Object>> etat = client.exchange("/api/second-facteur",
                HttpMethod.GET, new HttpEntity<>(entetes()), new ParameterizedTypeReference<>() { });

        assertThat(etat.getBody()).doesNotContainKey("secret");
        assertThat(etat.getBody()).containsKeys("configure", "actif", "codesDeSecoursRestants");
    }

    @Test
    @DisplayName("l'administration désarme un facteur, mais ne peut pas en inscrire un")
    void l_administration_desarme_sans_pouvoir_inscrire() {
        /*
         * Le téléphone perdu est le cas ordinaire : sans ce geste, la personne resterait enfermée
         * hors de son compte pour toujours. Sa contrepartie est qu'il ramène le compte au mot de
         * passe seul — d'où sa journalisation, et d'où l'absence d'adresse symétrique pour
         * *inscrire* un facteur à la place d'autrui. Un administrateur qui le pourrait pourrait
         * s'y substituer, et le facteur ne protégerait plus que contre les inconnus.
         */
        String secret = client.exchange("/api/second-facteur", HttpMethod.POST,
                new HttpEntity<>(entetes()),
                new ParameterizedTypeReference<Map<String, Object>>() { })
                .getBody().get("secret").toString();
        client.exchange("/api/second-facteur/confirmation", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", codeCourant(secret)), entetes()),
                new ParameterizedTypeReference<List<String>>() { });
        assertThat(ouvrirUneSession().getBody().get("secondFacteurExige")).isEqualTo(true);

        ResponseEntity<String> retrait = client.exchange(
                "/api/second-facteur/comptes/" + COMPTE, HttpMethod.DELETE,
                new HttpEntity<>(entetesAdministration()), String.class);

        assertThat(retrait.getStatusCode()).isEqualTo(HttpStatus.OK);
        // Le compte redevient joignable au mot de passe seul : c'est le but, et le risque.
        assertThat(ouvrirUneSession().getBody().get("secondFacteurExige")).isEqualTo(false);
    }

    @Test
    @DisplayName("un facteur actif ne se réamorce pas : il faut d'abord le retirer")
    void refuse_de_reamorcer_un_facteur_actif() {
        // Réamorcer sans retirer produirait un second secret pendant que le premier protège encore
        // — et la personne ne saurait plus lequel de ses deux enregistrements fait foi.
        String secret = client.exchange("/api/second-facteur", HttpMethod.POST,
                new HttpEntity<>(entetes()),
                new ParameterizedTypeReference<Map<String, Object>>() { })
                .getBody().get("secret").toString();
        client.exchange("/api/second-facteur/confirmation", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", codeCourant(secret)), entetes()),
                new ParameterizedTypeReference<List<String>>() { });

        ResponseEntity<String> reamorce = client.exchange("/api/second-facteur", HttpMethod.POST,
                new HttpEntity<>(entetes()), String.class);

        assertThat(reamorce.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(reamorce.getBody()).contains("Retirez-le");
    }

    @Test
    @DisplayName("la connexion en deux temps aboutit, telle qu'une personne la vivra")
    void la_connexion_en_deux_temps_aboutit() {
        /*
         * L'essai qui manquait, et c'est celui qui compte : les précédents s'arrêtaient à la
         * première étape et prouvaient seulement qu'elle refuse. Toute la seconde — le compte
         * retenu en session, la vérification du code, le renouvellement de session, le dépôt de
         * l'identité — n'était traversée par rien.
         *
         * Le témoin de session est transporté à la main : c'est ce lien entre les deux appels qui
         * fait exister l'attente, et un client qui l'oublie ne vérifie pas le parcours mais deux
         * requêtes sans rapport.
         */
        String secret = client.exchange("/api/second-facteur", HttpMethod.POST,
                new HttpEntity<>(entetes()),
                new ParameterizedTypeReference<Map<String, Object>>() { })
                .getBody().get("secret").toString();
        client.exchange("/api/second-facteur/confirmation", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", codeCourant(secret)), entetes()),
                new ParameterizedTypeReference<List<String>>() { });

        HttpHeaders sansIdentite = new HttpHeaders();
        sansIdentite.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<Map<String, Object>> premiere = client.exchange("/api/session",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("identifiant", COMPTE, "motDePasse", MOT_DE_PASSE),
                        sansIdentite),
                new ParameterizedTypeReference<>() { });
        assertThat(premiere.getBody().get("secondFacteurExige")).isEqualTo(true);

        HttpHeaders suite = new HttpHeaders();
        suite.setContentType(MediaType.APPLICATION_JSON);
        List<String> temoins = premiere.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertThat(temoins).withFailMessage("la première étape doit ouvrir une session d'attente")
                .isNotNull();
        for (String temoin : temoins) {
            suite.add(HttpHeaders.COOKIE, temoin.split(";", 2)[0]);
        }
        Object jeton = premiere.getBody().get("jetonAntiRejeu");
        if (jeton != null) {
            suite.set("X-XSRF-TOKEN", jeton.toString());
        }

        ResponseEntity<Map<String, Object>> seconde = client.exchange("/api/session/second-facteur",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("code", codeAuPasSuivant(secret), "codeDeSecours", false),
                        suite),
                new ParameterizedTypeReference<>() { });

        assertThat(seconde.getStatusCode()).isEqualTo(HttpStatus.OK);
        // L'identité n'apparaît qu'ici, et nulle part avant.
        assertThat(seconde.getBody().get("nomAffichage")).isNotNull();
        assertThat(seconde.getBody().get("secondFacteurExige")).isEqualTo(false);
        assertThat((List<?>) seconde.getBody().get("roles")).isNotEmpty();
    }

    @Test
    @DisplayName("la seconde étape refuse sans connexion en attente")
    void refuse_la_seconde_etape_sans_premiere() {
        // Arriver ici sans avoir franchi la première étape n'est pas une erreur de manipulation :
        // c'est une tentative de sauter le mot de passe.
        ResponseEntity<String> reponse = client.exchange("/api/session/second-facteur",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "123456", "codeDeSecours", false),
                        new HttpHeaders()),
                String.class);

        assertThat(reponse.getStatusCode()).isIn(HttpStatus.FORBIDDEN, HttpStatus.UNAUTHORIZED,
                HttpStatus.BAD_REQUEST);
    }

    private ResponseEntity<Map<String, Object>> ouvrirUneSession() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return client.exchange("/api/session", HttpMethod.POST,
                new HttpEntity<>(Map.of("identifiant", COMPTE, "motDePasse", MOT_DE_PASSE), entetes),
                new ParameterizedTypeReference<>() { });
    }
}
