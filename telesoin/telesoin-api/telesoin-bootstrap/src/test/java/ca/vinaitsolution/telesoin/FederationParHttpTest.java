package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.FournisseurDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Connexion fédérée, par la voie HTTP.
 *
 * <p><strong>Ce que ces essais ne prouvent pas.</strong> Que la fédération fonctionne avec un
 * fournisseur réel : le fournisseur est ici un double, et ni la découverte, ni la validation de
 * signature, ni la propagation de déconnexion ne sont en jeu. Cette réserve figure aussi dans le
 * code de l'adaptateur, et elle tient tant qu'un fournisseur réel n'a pas été branché.
 *
 * <p><strong>Ce qu'ils prouvent, et qu'aucun essai de cas d'utilisation ne peut atteindre.</strong>
 * Que l'état voyage bien par la session côté serveur et non par la requête ; qu'il est
 * <strong>consommé</strong>, donc qu'un retour ne se rejoue pas ; qu'un retour refusé ne laisse
 * aucune session derrière lui ; et qu'un retour accepté en ouvre une vraie, avec son témoin
 * {@code HttpOnly}.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:telesoin-federation;MODE=PostgreSQL;"
                        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
                // Comme pour l'authentification par mot de passe : les en-têtes de développement
                // sont éteints, sans quoi ces essais ne prouveraient rien de la production.
                "telesoin.securite.entetes-de-developpement=false",
                "telesoin.federation.retour-application=/connexion"})
@ActiveProfiles("dev")
@DisplayName("Connexion fédérée")
class FederationParHttpTest {

    /**
     * Fournisseur d'essai, réglable en cours de route.
     *
     * <p>Un seul contexte Spring pour les deux situations — fédération absente et fédération
     * configurée — plutôt que deux classes d'essai : démarrer deux fois l'application coûte une
     * minute pour éprouver un aiguillage d'une ligne.
     */
    static final class FournisseurReglable implements FournisseurDIdentite {
        boolean configure;
        String identifiantAtteste;
        String dernierEtatVu;

        @Override
        public boolean estConfigure() {
            return configure;
        }

        @Override
        public String adresseDAutorisation(String etat) {
            return "https://idp.exemple.quebec/autoriser?state=" + etat;
        }

        @Override
        public Optional<String> identifiantAtteste(String code, String etat) {
            dernierEtatVu = etat;
            return "bon-code".equals(code)
                    ? Optional.ofNullable(identifiantAtteste)
                    : Optional.empty();
        }

        @Override
        public String libelle() {
            return "Annuaire de l'établissement";
        }
    }

    @TestConfiguration
    static class Doublure {
        @Bean
        @Primary
        FournisseurReglable fournisseurReglable() {
            return new FournisseurReglable();
        }
    }

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private FournisseurReglable fournisseur;

    @Autowired
    private DepotSecondsFacteurs depotFacteurs;

    @Autowired
    private CalculTotp calcul;

    /**
     * Les redirections ne sont pas suivies.
     *
     * <p>Sans cela, le client poursuivait jusqu'à l'écran de connexion — qui exige une session —
     * et chaque essai lisait un 401 au lieu de la redirection qu'il voulait observer. L'issue de
     * la fédération se lit dans l'adresse de destination, et il faut donc s'arrêter dessus.
     */
    @BeforeEach
    void neSuivrePasLesRedirections() {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory() {
            @Override
            protected void prepareConnection(HttpURLConnection connexion, String methode)
                    throws IOException {
                super.prepareConnection(connexion, methode);
                connexion.setInstanceFollowRedirects(false);
            }
        };
        client.getRestTemplate().setRequestFactory(fabrique);
    }

    @BeforeEach
    void repartirSansFederation() {
        fournisseur.configure = false;
        fournisseur.identifiantAtteste = null;
        fournisseur.dernierEtatVu = null;
    }

    private ResponseEntity<String> sansSuivreLesRedirections(String adresse, HttpHeaders entetes) {
        // TestRestTemplate ne suit pas les redirections par défaut : c'est précisément ce que l'on
        // veut observer ici, puisque l'issue de la fédération se lit dans l'adresse de destination.
        return client.exchange(adresse, HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    private static HttpHeaders avecTemoin(String temoin) {
        HttpHeaders entetes = new HttpHeaders();
        if (temoin != null) {
            entetes.add(HttpHeaders.COOKIE, temoin);
        }
        return entetes;
    }

    /**
     * Le témoin de session, tel que le navigateur le renverrait.
     *
     * <p>Choisi parmi les témoins posés, et non pris au premier : la réponse en pose aussi un pour
     * l'anti-rejeu, et le prendre pour la session faisait repartir chaque requête suivante sans
     * session — un échec qui ressemblait à un refus d'autorisation.
     */
    private static String temoinDe(ResponseEntity<?> reponse) {
        List<String> poses = reponse.getHeaders().get(HttpHeaders.SET_COOKIE);
        if (poses == null) {
            return null;
        }
        return poses.stream()
                .filter(pose -> pose.startsWith("JSESSIONID="))
                .map(pose -> pose.split(";", 2)[0])
                .findFirst()
                .orElse(null);
    }

    @Test
    void sans_fournisseur_configure_l_ecran_de_connexion_n_offre_rien() {
        ResponseEntity<String> offre = client.getForEntity("/api/session/federation", String.class);

        assertThat(offre.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(offre.getBody()).contains("\"disponible\":false");
    }

    @Test
    void sans_fournisseur_configure_il_n_y_a_nulle_part_ou_partir() {
        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);

        assertThat(depart.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void sans_fournisseur_configure_l_adresse_de_retour_n_ouvre_rien() {
        /*
         * L'essai qui compte le plus ici.
         *
         * L'adresse de retour existe même sans fédération : elle est câblée sans condition, pour
         * que le contrôle des adresses orphelines ait une vérité stable. Si elle acceptait un code
         * inventé, la plateforme s'ouvrirait sur une adresse que personne ne croit active.
         */
        ResponseEntity<String> retour = sansSuivreLesRedirections(
                "/api/session/federation/retour?code=bon-code&state=peu-importe", new HttpHeaders());

        assertThat(retour.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(retour.getHeaders().getLocation()).hasToString("/connexion?federation=refus");
    }

    @Test
    void l_offre_nomme_le_fournisseur_lorsqu_il_est_configure() {
        fournisseur.configure = true;

        ResponseEntity<String> offre = client.getForEntity("/api/session/federation", String.class);

        assertThat(offre.getBody()).contains("\"disponible\":true")
                .contains("Annuaire de l'établissement");
    }

    @Test
    void le_depart_rend_une_adresse_et_retient_l_etat_dans_la_session() {
        fournisseur.configure = true;

        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);

        assertThat(depart.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(depart.getBody()).contains("https://idp.exemple.quebec/autoriser?state=");
        // Une session est ouverte pour porter l'état : sans témoin, il n'y aurait rien à quoi
        // comparer au retour.
        assertThat(temoinDe(depart)).contains("JSESSIONID");
    }

    @Test
    void un_retour_sans_depart_prealable_est_refuse() {
        fournisseur.configure = true;
        fournisseur.identifiantAtteste = "inf.tremblay";

        ResponseEntity<String> retour = sansSuivreLesRedirections(
                "/api/session/federation/retour?code=bon-code&state=etat-invente", new HttpHeaders());

        assertThat(retour.getHeaders().getLocation()).hasToString("/connexion?federation=refus");
    }

    @Test
    void un_etat_qui_ne_concorde_pas_est_refuse() {
        fournisseur.configure = true;
        fournisseur.identifiantAtteste = "inf.tremblay";
        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);
        String temoin = temoinDe(depart);

        ResponseEntity<String> retour = sansSuivreLesRedirections(
                "/api/session/federation/retour?code=bon-code&state=etat-de-l-attaquant",
                avecTemoin(temoin));

        assertThat(retour.getHeaders().getLocation()).hasToString("/connexion?federation=refus");
    }

    @Test
    void un_retour_accepte_ouvre_une_vraie_session() {
        fournisseur.configure = true;
        fournisseur.identifiantAtteste = "magasin.capitale";
        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);
        String temoin = temoinDe(depart);
        String etat = etatDe(depart.getBody());

        ResponseEntity<String> retour = sansSuivreLesRedirections(
                "/api/session/federation/retour?code=bon-code&state=" + etat, avecTemoin(temoin));

        assertThat(retour.getHeaders().getLocation()).hasToString("/connexion?federation=ok");
        // La session est renouvelée à la promotion : c'est le nouveau témoin qui porte l'identité,
        // jamais celui sous lequel on attendait.
        String apresConnexion = temoinDe(retour);
        assertThat(apresConnexion).isNotNull().isNotEqualTo(temoin);

        ResponseEntity<String> session = client.exchange("/api/session", HttpMethod.GET,
                new HttpEntity<>(avecTemoin(apresConnexion)), String.class);
        assertThat(session.getBody()).contains("magasin.capitale");
        // L'établissement vient du compte, jamais du jeton ni de l'appelant.
        assertThat(session.getBody()).contains("SQ-CN");
    }

    @Test
    void l_etat_est_consomme_et_le_retour_ne_se_rejoue_pas() {
        /*
         * Sans consommation, l'adresse de retour resterait valable : rejouée depuis l'historique
         * du navigateur — ou depuis les journaux d'un intermédiaire, où elle figure en clair —
         * elle rouvrirait une session.
         */
        fournisseur.configure = true;
        fournisseur.identifiantAtteste = "magasin.capitale";
        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);
        String temoin = temoinDe(depart);
        String etat = etatDe(depart.getBody());
        String adresse = "/api/session/federation/retour?code=bon-code&state=" + etat;

        assertThat(sansSuivreLesRedirections(adresse, avecTemoin(temoin)).getHeaders().getLocation())
                .hasToString("/connexion?federation=ok");
        assertThat(sansSuivreLesRedirections(adresse, avecTemoin(temoin)).getHeaders().getLocation())
                .hasToString("/connexion?federation=refus");
    }

    @Test
    void un_compte_inconnu_de_la_plateforme_n_ouvre_aucune_session() {
        // Aucun compte n'est créé à la volée : figurer dans l'annuaire de l'établissement ne donne
        // pas accès à un outil qui ouvre des dossiers de santé.
        fournisseur.configure = true;
        fournisseur.identifiantAtteste = "stagiaire.de.passage";
        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);

        ResponseEntity<String> retour = sansSuivreLesRedirections(
                "/api/session/federation/retour?code=bon-code&state=" + etatDe(depart.getBody()),
                avecTemoin(temoinDe(depart)));

        assertThat(retour.getHeaders().getLocation()).hasToString("/connexion?federation=refus");
    }

    @Test
    void l_etat_transmis_au_fournisseur_est_celui_recu() {
        fournisseur.configure = true;
        fournisseur.identifiantAtteste = "magasin.capitale";
        ResponseEntity<String> depart =
                client.getForEntity("/api/session/federation/depart", String.class);
        String etat = etatDe(depart.getBody());

        sansSuivreLesRedirections("/api/session/federation/retour?code=bon-code&state=" + etat,
                avecTemoin(temoinDe(depart)));

        assertThat(fournisseur.dernierEtatVu).isEqualTo(etat);
    }

    @Test
    void la_federation_ne_dispense_pas_du_second_facteur_local() {
        /*
         * Le fournisseur a peut-être exigé un second facteur de son côté, mais nous n'en avons
         * aucune preuve vérifiable. Si le retour ouvrait la session d'un compte protégé par un
         * facteur, la fédération deviendrait le moyen de le contourner : il suffirait de passer
         * par cette porte plutôt que par le mot de passe.
         *
         * Compte distinct de ceux des autres essais, et facteur retiré à la fin : ces essais
         * partagent une base, et un facteur laissé actif changerait l'issue des suivants.
         */
        String compte = "dr.gagnon";
        String secret = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";
        depotFacteurs.enregistrer(SecondFacteur.reconstituer(compte, secret,
                new SecondFacteur.EtatPersiste(SecondFacteur.Etat.ACTIF, java.util.Set.of(), null, 0,
                        null)));
        try {
            fournisseur.configure = true;
            fournisseur.identifiantAtteste = compte;
            ResponseEntity<String> depart =
                    client.getForEntity("/api/session/federation/depart", String.class);

            ResponseEntity<String> retour = sansSuivreLesRedirections(
                    "/api/session/federation/retour?code=bon-code&state=" + etatDe(depart.getBody()),
                    avecTemoin(temoinDe(depart)));

            assertThat(retour.getHeaders().getLocation())
                    .hasToString("/connexion?federation=second-facteur");
            String enAttente = temoinDe(retour);
            assertThat(enAttente).isNotNull();

            // Entre les deux étapes, la session n'agit pour personne : aucune identité à relire.
            ResponseEntity<String> avantLeFacteur = client.exchange("/api/session", HttpMethod.GET,
                    new HttpEntity<>(avecTemoin(enAttente)), String.class);
            assertThat(avantLeFacteur.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

            // La seconde étape aboutit sur le compte retenu par le retour, et sur lui seul.
            HttpHeaders suite = avecTemoin(enAttente);
            suite.setContentType(MediaType.APPLICATION_JSON);
            String code = calcul.codePour(secret,
                    Instant.now().getEpochSecond() / CalculTotp.SECONDES_PAR_PAS);
            ResponseEntity<String> seconde = client.exchange("/api/session/second-facteur",
                    HttpMethod.POST,
                    new HttpEntity<>(Map.of("code", code, "codeDeSecours", false), suite),
                    String.class);
            assertThat(seconde.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(seconde.getBody()).contains(compte).contains("\"secondFacteurExige\":false");
        } finally {
            depotFacteurs.retirer(compte);
        }
    }

    /** L'état, tel qu'il figure dans l'adresse rendue par le départ. */
    private static String etatDe(String corpsDuDepart) {
        int debut = corpsDuDepart.indexOf("state=") + "state=".length();
        int fin = corpsDuDepart.indexOf('"', debut);
        return corpsDuDepart.substring(debut, fin);
    }
}
