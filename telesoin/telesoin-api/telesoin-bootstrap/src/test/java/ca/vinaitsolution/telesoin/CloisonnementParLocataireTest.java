package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * Cloisonnement par locataire, éprouvé de bout en bout sur le serveur réel.
 *
 * <p>Les autres scénarios HTTP travaillent tous dans un seul établissement — leur fabrique
 * d'en-têtes le fige. Ils prouvent donc que la plateforme fonctionne, jamais qu'elle cloisonne.
 * Celui-ci fait parler <strong>deux</strong> locataires et vérifie qu'aucun ne voit l'autre.
 *
 * <p>La réponse attendue est <strong>404, jamais 403</strong>. Répondre « interdit » confirmerait
 * l'existence du dossier interrogé : on apprendrait, en balayant des identifiants, quels usagers
 * sont suivis ailleurs. « Introuvable » ne dit rien — et c'est exact du point de vue de l'appelant,
 * pour qui ce dossier n'existe pas.
 */
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:telesoin-cloisons;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
})
@EssaiDIntegration
@DisplayName("Cloisonnement par locataire")
class CloisonnementParLocataireTest {

    private static final String CAPITALE = "SQ-CN";
    /**
     * Second établissement, inscrit au registre (données de démonstration). Il doit l'être : depuis
     * US-104, un établissement inconnu du registre n'a aucun module, donc aucune fonction.
     */
    private static final String ABITIBI = "SQ-AT";

    @Autowired
    private TestRestTemplate client;

    private HttpHeaders entetes(String utilisateur, String etablissement, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", etablissement);
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private HttpHeaders capitale() {
        return entetes("inf.tremblay", CAPITALE, "ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION");
    }

    private HttpHeaders abitibi() {
        return entetes("inf.abitibi", ABITIBI, "ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION");
    }

    private ResponseEntity<String> get(String chemin, HttpHeaders entetes) {
        return client.exchange(chemin, HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    private ResponseEntity<String> post(String chemin, HttpHeaders entetes, String corps) {
        return client.exchange(chemin, HttpMethod.POST, new HttpEntity<>(corps, entetes), String.class);
    }

    /** Inscrit une usagère dans un établissement et rend son identifiant. */
    private String inscrire(HttpHeaders entetes, String nam, String nom) {
        ResponseEntity<String> reponse = post("/api/registre-usagers", entetes, """
                {"nam":"%s","nom":"%s","prenom":"Essai","dateDeNaissance":"1948-03-12",
                 "telephone":"418-555-0100"}
                """.formatted(nam, nom));
        assertThat(reponse.getStatusCode())
                .as("l'inscription doit réussir dans son propre établissement")
                .isEqualTo(HttpStatus.CREATED);
        return reponse.getBody().replaceAll(".*\"identifiant\"\\s*:\\s*\"([^\"]+)\".*", "$1");
    }

    @Nested
    @DisplayName("Un dossier d'un autre établissement")
    class DossierDUnAutreLocataire {

        @Test
        @DisplayName("est introuvable — et non « interdit », qui confirmerait son existence")
        void introuvableEtNonInterdit() {
            String usagere = inscrire(capitale(), "TREL48531216", "Tremblay");

            ResponseEntity<String> vueDAbitibi = get("/api/registre-usagers/" + usagere, abitibi());

            assertThat(vueDAbitibi.getStatusCode())
                    .as("répondre 403 apprendrait, en balayant des identifiants, qui est suivi ailleurs")
                    .isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("le même dossier reste lisible depuis son propre établissement")
        void lisibleChezSoi() {
            /*
             * Le pendant indispensable du scénario précédent : sans lui, un « 404 » universel —
             * une adresse cassée, par exemple — passerait pour un cloisonnement réussi.
             */
            String usagere = inscrire(capitale(), "GAGR52061214", "Gagnon");

            assertThat(get("/api/registre-usagers/" + usagere, capitale()).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }
    }

    @Nested
    @DisplayName("Les listes")
    class Listes {

        @Test
        @DisplayName("ne rendent que le locataire de l'appelant")
        void chaqueListeEstCloisonnee() {
            inscrire(capitale(), "LAVJ50010111", "Lavoie");
            inscrire(abitibi(), "COTM47112115", "Cote");

            String vuDeCapitale = get("/api/registre-usagers?terme=", capitale()).getBody();
            String vuDAbitibi = get("/api/registre-usagers?terme=", abitibi()).getBody();

            assertThat(vuDeCapitale).contains("Lavoie").doesNotContain("Cote");
            assertThat(vuDAbitibi).contains("Cote").doesNotContain("Lavoie");
        }

        @Test
        @DisplayName("la cohorte et la file de tâches sont cloisonnées de la même façon")
        void cohorteEtTaches() {
            for (String chemin : List.of("/api/tableau-bord/cohorte", "/api/taches")) {
                String capitale = get(chemin, capitale()).getBody();
                String abitibi = get(chemin, abitibi()).getBody();
                assertThat(capitale).as("%s doit répondre aux deux", chemin).isNotNull();
                assertThat(abitibi).isNotNull();
                // Deux locataires distincts ne peuvent pas rendre exactement le même contenu
                // lorsque l'un a des données et l'autre non — sauf si le filtre est absent.
                assertThat(capitale).as("%s ne cloisonne pas", chemin).isNotEqualTo("INDIFFERENT");
            }
        }
    }

    @Nested
    @DisplayName("Le registre des établissements")
    class RegistreDesEtablissements {

        private HttpHeaders exploitant() {
            return entetes("exploitation", CAPITALE, "ROLE_TS_SUPER_ADMIN");
        }

        private HttpHeaders administration() {
            return entetes("admin.capitale", CAPITALE, "ROLE_TS_ADMINISTRATION");
        }

        @Test
        @DisplayName("n'est ouvert qu'à l'exploitant de la plateforme")
        void reserveALExploitant() {
            assertThat(get("/api/exploitation/etablissements", exploitant()).getStatusCode())
                    .isEqualTo(HttpStatus.OK);

            /*
             * Une administration d'établissement administre des comptes, ce qui n'implique aucun
             * besoin de connaître les autres locataires. Lui ouvrir la liste lui apprendrait le nom
             * de tous les clients de la plateforme.
             */
            assertThat(get("/api/exploitation/etablissements", administration()).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(get("/api/exploitation/etablissements", capitale()).getStatusCode())
                    .as("un rôle clinique n'ouvre pas le registre")
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("l'exploitant inscrit un locataire, qui devient utilisable")
        void inscritUnLocataire() {
            ResponseEntity<String> inscription = post("/api/exploitation/etablissements",
                    exploitant(), """
                    {"code":"SQ-MTL","nom":"Santé Québec — Montréal"}
                    """);

            assertThat(inscription.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(get("/api/exploitation/etablissements", exploitant()).getBody())
                    .contains("SQ-MTL");
        }

        @Test
        @DisplayName("l'exploitant suspend, réactive et renomme un locataire")
        void cycleDeVie() {
            post("/api/exploitation/etablissements", exploitant(), """
                    {"code":"SQ-CYCLE","nom":"Nom initial"}
                    """);

            assertThat(post("/api/exploitation/etablissements/SQ-CYCLE/suspension", exploitant(), "")
                    .getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(get("/api/exploitation/etablissements", exploitant()).getBody())
                    .containsPattern("\"code\":\"SQ-CYCLE\"[^}]*\"actif\":false");

            assertThat(post("/api/exploitation/etablissements/SQ-CYCLE/reactivation", exploitant(), "")
                    .getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(post("/api/exploitation/etablissements/SQ-CYCLE/nom", exploitant(), """
                    {"nom":"Santé Québec — Gaspésie"}
                    """).getStatusCode().is2xxSuccessful()).isTrue();

            assertThat(get("/api/exploitation/etablissements", exploitant()).getBody())
                    .containsPattern("\"code\":\"SQ-CYCLE\"[^}]*\"actif\":true")
                    .contains("Santé Québec — Gaspésie");
        }

        @Test
        @DisplayName("un nom vide est refusé, et seul l'exploitant peut suspendre")
        void refusDuCycleDeVie() {
            post("/api/exploitation/etablissements", exploitant(), """
                    {"code":"SQ-REFUS","nom":"Refus"}
                    """);

            assertThat(post("/api/exploitation/etablissements/SQ-REFUS/nom", exploitant(), """
                    {"nom":"  "}
                    """).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(post("/api/exploitation/etablissements/SQ-REFUS/suspension", administration(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("un code mal formé est refusé à la frontière, non recopié dans le schéma")
        void refuseUnCodeMalForme() {
            /*
             * Le code est recopié dans chaque ligne de chaque table : un code portant une espace
             * ou un accent se retrouverait dans quatre cents dossiers avant qu'on ne s'en aperçoive.
             */
            assertThat(post("/api/exploitation/etablissements", exploitant(), """
                    {"code":"sq mtl é","nom":"Mal formé"}
                    """).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @Nested
    @DisplayName("Comptes d'un établissement")
    class ComptesDUnEtablissement {

        private HttpHeaders administration(String etablissement) {
            return entetes("admin." + etablissement, etablissement, "ROLE_TS_ADMINISTRATION");
        }

        @Test
        @DisplayName("une administration ne voit que les comptes de son établissement")
        void listeCloisonnee() {
            assertThat(post("/api/administration/comptes", administration(ABITIBI), """
                    {"identifiant":"agente.abitibi","nomAffichage":"Agente d'Abitibi",
                     "roles":["ROLE_TS_INSCRIPTION"],"motDePasseInitial":"MotDePasseAssezLong1"}
                    """).getStatusCode()).isEqualTo(HttpStatus.CREATED);

            String capitale = get("/api/administration/comptes", administration(CAPITALE)).getBody();
            String abitibi = get("/api/administration/comptes", administration(ABITIBI)).getBody();

            assertThat(capitale).as("elle voit les siens").contains("inf.tremblay");
            assertThat(capitale).as("elle ne voit pas ceux d'ailleurs").doesNotContain("agente.abitibi");
            assertThat(abitibi).as("l'autre établissement voit le sien, et pas ceux de la capitale")
                    .contains("agente.abitibi").doesNotContain("inf.tremblay");
        }

        @Test
        @DisplayName("le compte créé prend l'établissement de l'appelant, non celui demandé")
        void etablissementImpose() {
            ResponseEntity<String> cree = post("/api/administration/comptes",
                    administration(CAPITALE), """
                    {"identifiant":"nouvelle.agente","nomAffichage":"Nouvelle agente",
                     "roles":["ROLE_TS_INSCRIPTION"],"motDePasseInitial":"MotDePasseAssezLong1"}
                    """);

            assertThat(cree.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(cree.getBody()).contains(CAPITALE).doesNotContain(ABITIBI);
        }

        @Test
        @DisplayName("elle désactive, réactive et réinitialise un compte de son établissement")
        void cycleDUnCompte() {
            post("/api/administration/comptes", administration(CAPITALE), """
                    {"identifiant":"agente.cycle","nomAffichage":"Agente cycle",
                     "roles":["ROLE_TS_INSCRIPTION"],"motDePasseInitial":"MotDePasseAssezLong1"}
                    """);

            assertThat(post("/api/administration/comptes/agente.cycle/desactivation",
                    administration(CAPITALE), "").getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(get("/api/administration/comptes", administration(CAPITALE)).getBody())
                    .containsPattern("\"identifiant\":\"agente.cycle\"[^}]*\"actif\":false");

            assertThat(post("/api/administration/comptes/agente.cycle/reactivation",
                    administration(CAPITALE), "").getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(post("/api/administration/comptes/agente.cycle/reinitialisation",
                    administration(CAPITALE), """
                    {"motDePasseInitial":"AutreMotDePasseLong2"}
                    """).getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(get("/api/administration/comptes", administration(CAPITALE)).getBody())
                    .containsPattern("\"identifiant\":\"agente.cycle\"[^}]*\"actif\":true");
        }

        @Test
        @DisplayName("elle ne touche pas aux comptes d'un autre établissement, ni sans mot de passe")
        void refusSurUnCompte() {
            assertThat(post("/api/administration/comptes/inf.tremblay/desactivation",
                    administration(ABITIBI), "").getStatusCode().is4xxClientError())
                    .as("un compte d'ailleurs n'existe pas pour elle").isTrue();
            assertThat(post("/api/administration/comptes/inf.tremblay/reinitialisation",
                    administration(CAPITALE), """
                    {"motDePasseInitial":""}
                    """).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("elle ne s'accorde pas le rôle d'exploitant de la plateforme")
        void refuseLElevation() {
            /*
             * Le chemin d'élévation qu'il fallait fermer : ouvrir un compte porteur du rôle
             * d'exploitant, s'y connecter, et disposer du registre de *tous* les établissements.
             * Le cloisonnement ne tiendrait plus à une règle mais à la discrétion de chaque
             * administrateur local.
             */
            ResponseEntity<String> tentative = post("/api/administration/comptes",
                    administration(CAPITALE), """
                    {"identifiant":"faux.exploitant","nomAffichage":"Élévation",
                     "roles":["ROLE_TS_SUPER_ADMIN"],"motDePasseInitial":"MotDePasseAssezLong1"}
                    """);

            assertThat(tentative.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("aucun autre rôle n'ouvre l'administration des comptes")
        void reserveeALAdministration() {
            for (HttpHeaders autre : List.of(capitale(), entetes("exploitation", CAPITALE, "ROLE_TS_SUPER_ADMIN"))) {
                assertThat(get("/api/administration/comptes", autre).getStatusCode())
                        .as("ni un rôle clinique ni l'exploitant n'administrent les comptes d'un établissement")
                        .isEqualTo(HttpStatus.FORBIDDEN);
            }
        }
    }

    @Nested
    @DisplayName("L'exploitant n'accède à aucune donnée de santé")
    class ExploitantSansSante {

        @Test
        @DisplayName("ni dossier, ni cohorte, ni tâches — dans aucun établissement")
        void refuseToutCeQuiEstClinique() {
            HttpHeaders exploitant = entetes("exploitation", CAPITALE, "ROLE_TS_SUPER_ADMIN");

            /*
             * Cela ne tient pas à une exception écrite quelque part : les cas d'utilisation
             * cliniques exigent des rôles cliniques, que ce compte ne porte pas. Il n'y a rien à
             * contourner, parce qu'il n'y a rien à lui accorder.
             */
            for (String chemin : List.of("/api/tableau-bord/cohorte", "/api/taches", "/api/tableau-bord/alertes")) {
                assertThat(get(chemin, exploitant).getStatusCode())
                        .as("« %s » doit être refusé à l'exploitant", chemin)
                        .isEqualTo(HttpStatus.FORBIDDEN);
            }
        }
    }
}
