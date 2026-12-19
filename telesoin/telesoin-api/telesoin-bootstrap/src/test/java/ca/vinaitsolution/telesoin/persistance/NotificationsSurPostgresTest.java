package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.OrdonnanceurDesNotifications;
import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.notification.LivrerLesNotifications;
import ca.vinaitsolution.telesoin.application.notification.RelireLesRecus;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.notification.CanalDansLApplication;
import ca.vinaitsolution.telesoin.infrastructure.notification.CanalExpoPush;
import ca.vinaitsolution.telesoin.infrastructure.notification.ContratDeLaBoiteDEnvoi;
import ca.vinaitsolution.telesoin.infrastructure.notification.ContratDesRecusDeLivraison;
import ca.vinaitsolution.telesoin.infrastructure.notification.SimulateurExpoPush;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Notifications poussées sur PostgreSQL (critères 6.5 et 6.7; ADR-0095, Liquibase 136) : la boîte d'envoi tient son
 * contrat, le relais livre par la voie temps réel et par la passerelle Expo simulée, consigne chaque tentative au
 * journal en ajout seul, retire le jeton périmé; l'appareil s'enregistre et les notifications se lisent par l'API,
 * chacun les siennes, dans son seul établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Notifications poussées sur PostgreSQL (critères 6.5 et 6.7; Liquibase 136)")
class NotificationsSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String RENFORT = "essai.notif.renfort";
    private static final String SANS_APPAREIL = "essai.notif.sans-appareil";

    @Autowired private ca.vinaitsolution.telesoin.application.communication.TraceDesNotifications trace;
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private BoiteDEnvoi boite;
    @Autowired private NotificationsRecues recues;
    @Autowired private DepotJetonsDAppareil jetons;
    @Autowired private EmettreDesNotifications emettre;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private SimpMessageSendingOperations messagerie;
    @Autowired private ParametresDEtablissement parametres;
    @Autowired private OrdonnanceurDesNotifications ordonnanceur;
    @Autowired private RecusDeLivraison recusDeLivraison;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String utilisateur, String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletResponse executer(MockHttpServletRequestBuilder requete) throws Exception {
        return mvc.perform(requete).andReturn().getResponse();
    }

    private int enregistrer(IdentifiantEtablissement ici, String qui, String role, String jeton) throws Exception {
        return executer(comme(put("/api/notifications/appareils"), ici, qui, role)
                .content("{\"jeton\":\"" + jeton + "\",\"plateforme\":\"IOS\"}")).getStatus();
    }

    private List<String> etats(IdentifiantEtablissement ici) {
        return jdbc.queryForList("select destinataire || '/' || canal || '/' || etat from envoi_de_notification "
                + "where etablissement = ? order by 1", String.class, ici.code());
    }

    private void relayer(SimulateurExpoPush passerelle) {
        LivrerLesNotifications relais = new LivrerLesNotifications(trace.autourDe(boite), List.of(
                new CanalDansLApplication(messagerie, parametres), new CanalExpoPush(passerelle.adresse(),
                        Optional.empty(), HttpClient.newHttpClient(), jetons)), PolitiqueDeReprise.PAR_DEFAUT,
                Clock.systemUTC());
        cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, () -> relais.livrerCeQuiEstDu(10_000));
    }

    @Test
    @DisplayName("appareil enregistré, dépôt idempotent, relais par les deux canaux, journal, lecture par l'API")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        assertThat(enregistrer(ici, RENFORT, "ROLE_TS_INTERVENANT", "ExponentPushToken[essai-renfort]"))
                .isEqualTo(204);
        assertThat(enregistrer(ici, RENFORT, "ROLE_TS_INTERVENANT", "ExponentPushToken[essai-renfort]"))
                .as("ré-enregistrer est idempotent").isEqualTo(204);
        assertThat(enregistrer(ici, RENFORT, "ROLE_TS_INTERVENANT", "pas-un-jeton")).isEqualTo(422);
        assertThat(enregistrer(ici, "louise", "ROLE_TS_USAGER", "ExponentPushToken[louise]")).isEqualTo(403);
        assertThat(jdbc.queryForObject("select count(*) from jeton_d_appareil where etablissement = ?",
                Integer.class, ici.code())).isEqualTo(1);

        Instant maintenant = Instant.now();
        assertThat(emettre.emettre(ici, SujetDeNotification.TOURNEE_MODIFIEE, List.of(RENFORT, SANS_APPAREIL),
                "essai:1", maintenant)).isEqualTo(4);
        assertThat(emettre.emettre(ici, SujetDeNotification.TOURNEE_MODIFIEE, List.of(RENFORT), "essai:1",
                maintenant)).as("idempotence en base").isZero();

        try (SimulateurExpoPush passerelle = new SimulateurExpoPush()) {
            relayer(passerelle);

            assertThat(passerelle.requetes()).singleElement().satisfies(requete -> assertThat(requete.corps()
                    .toString()).contains("ExponentPushToken[essai-renfort]", "Votre tournée a changé")
                    .doesNotContain(SANS_APPAREIL));
        }
        assertThat(jdbc.queryForList("select auteur || '/' || precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and acte = 'TRANSMETTRE_UNE_NOTIFICATION' order by precision_de_l_acte", String.class, ici.code()))
                .as("US-474 : chaque livraison au journal d'utilisation, une par destinataire et par canal")
                .containsExactly("ordonnanceur/Canal APPLICATION", "ordonnanceur/Canal APPLICATION",
                        "ordonnanceur/Canal MOBILE");
        assertThat(etats(ici)).containsExactly(RENFORT + "/APPLICATION/LIVREE", RENFORT + "/MOBILE/LIVREE",
                SANS_APPAREIL + "/APPLICATION/LIVREE", SANS_APPAREIL + "/MOBILE/ABANDONNEE");
        assertThat(jdbc.queryForList("select l.issue from livraison_de_notification l join envoi_de_notification e "
                + "on e.identifiant = l.envoi_id where e.etablissement = ? order by e.destinataire, e.canal",
                String.class, ici.code())).containsExactly("LIVREE", "LIVREE", "LIVREE", "ECHEC_DEFINITIF");
        assertThatThrownBy(() -> jdbc.update("update livraison_de_notification set detail = 'x' where etablissement "
                + "= ?", ici.code())).hasMessageContaining("ajout seul");

        JsonNode miennes = JSON.readTree(executer(comme(get("/api/notifications"), ici, RENFORT, "ROLE_TS_INTERVENANT"))
                .getContentAsString(StandardCharsets.UTF_8));
        assertThat(miennes).hasSize(1);
        assertThat(miennes.get(0).get("titre").asString()).isEqualTo("Votre tournée a changé");
        assertThat(miennes.get(0).get("lien").asString()).isEqualTo("/agenda");
        assertThat(miennes.get(0).get("sujet").asString()).isEqualTo("TOURNEE_MODIFIEE");
        assertThat(JSON.readTree(executer(comme(get("/api/notifications"), ailleurs, RENFORT, "ROLE_TS_INTERVENANT"))
                .getContentAsString(StandardCharsets.UTF_8))).as("rien d'un autre établissement").isEmpty();
        assertThat(executer(comme(get("/api/notifications"), ici, "louise", "ROLE_TS_USAGER")).getStatus())
                .isEqualTo(403);
        assertThat(cloisonnement.restreindreA(ailleurs, () -> jdbc.queryForObject("select count(*) from "
                + "envoi_de_notification where etablissement = ?", Integer.class, ici.code())))
                .as("sécurité au niveau des lignes").isZero();
    }

    @Test
    @DisplayName("un jeton que la passerelle dit périmé est retiré, et l'envoi abandonné")
    void jetonPerime() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        assertThat(enregistrer(ici, RENFORT, "ROLE_TS_INTERVENANT", "ExponentPushToken[essai-Perime]"))
                .isEqualTo(204);
        emettre.emettre(ici, SujetDeNotification.TOURNEE_MODIFIEE, List.of(RENFORT), "essai:perime", Instant.now());

        try (SimulateurExpoPush passerelle = new SimulateurExpoPush()) {
            relayer(passerelle);
        }

        assertThat(etats(ici)).containsExactly(RENFORT + "/APPLICATION/LIVREE", RENFORT + "/MOBILE/ABANDONNEE");
        assertThat(jdbc.queryForObject("select count(*) from jeton_d_appareil where etablissement = ?",
                Integer.class, ici.code())).isZero();
    }

    @Test
    @DisplayName("le relais planifié : sans passerelle dans l'environnement, le mobile est abandonné en le disant")
    void ordonnanceurSansPasserelle() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        emettre.emettre(ici, SujetDeNotification.TOURNEE_MODIFIEE, List.of(RENFORT), "essai:ordonnanceur",
                Instant.now());

        ordonnanceur.livrerCeQuiEstDu();

        assertThat(etats(ici)).containsExactly(RENFORT + "/APPLICATION/LIVREE", RENFORT + "/MOBILE/ABANDONNEE");
        assertThat(jdbc.queryForList("select l.detail from livraison_de_notification l where l.etablissement = ? "
                + "and l.issue = 'ECHEC_DEFINITIF'", String.class, ici.code()))
                .containsExactly("Canal MOBILE non offert dans cet environnement.");
    }

    private List<String> journalMobile(IdentifiantEtablissement ici) {
        return jdbc.queryForList("select l.numero || '/' || l.issue from livraison_de_notification l join "
                + "envoi_de_notification e on e.identifiant = l.envoi_id where e.etablissement = ? and e.canal = "
                + "'MOBILE' order by l.numero", String.class, ici.code());
    }

    @Test
    @DisplayName("ADR-0109 : les reçus des envois acceptés se relisent, s'ajoutent au journal; l'appareil désinstallé "
            + "perd son jeton; rien ne se relit deux fois, ni hors de son établissement")
    void recusDeLivraison() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        assertThat(enregistrer(ici, RENFORT, "ROLE_TS_INTERVENANT", "ExponentPushToken[essai-recu]")).isEqualTo(204);
        assertThat(enregistrer(ici, RENFORT, "ROLE_TS_INTERVENANT", "ExponentPushToken[essai-Desinstalle]"))
                .isEqualTo(204);
        emettre.emettre(ici, SujetDeNotification.TOURNEE_MODIFIEE, List.of(RENFORT), "essai:recus", Instant.now());

        try (SimulateurExpoPush passerelle = new SimulateurExpoPush()) {
            relayer(passerelle);
            assertThat(jdbc.queryForList("select jeton from recu_a_relire where etablissement = ? and relu_le is null "
                    + "order by jeton", String.class, ici.code())).as("un reçu à relire par appareil accepté")
                    .containsExactly("ExponentPushToken[essai-Desinstalle]", "ExponentPushToken[essai-recu]");
            assertThat(cloisonnement.restreindreA(ailleurs, () -> jdbc.queryForObject("select count(*) from "
                    + "recu_a_relire where etablissement = ?", Integer.class, ici.code())))
                    .as("sécurité au niveau des lignes").isZero();

            RelireLesRecus relire = new RelireLesRecus(recusDeLivraison, new CanalExpoPush(passerelle.adresse(),
                    Optional.empty(), HttpClient.newHttpClient(), jetons), jetons,
                    Clock.fixed(Instant.now().plus(Duration.ofMinutes(20)), ZoneOffset.UTC));
            assertThat(cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, () -> relire.relire(10_000)))
                    .isGreaterThanOrEqualTo(2);
            assertThat(cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, () -> relire.relire(10_000)))
                    .as("rien ne se relit deux fois").isZero();
        }

        List<String> journal = journalMobile(ici);
        assertThat(journal).as("le journal en ajout seul, à la suite de la tentative")
                .extracting(ligne -> ligne.substring(0, ligne.indexOf('/'))).containsExactly("1", "2", "3");
        assertThat(journal).extracting(ligne -> ligne.substring(ligne.indexOf('/') + 1)).first()
                .isEqualTo("LIVREE");
        assertThat(journal).extracting(ligne -> ligne.substring(ligne.indexOf('/') + 1)).containsExactlyInAnyOrder(
                "LIVREE", "RECU_APPAREIL_PERIME", "RECU_REMIS");
        assertThat(jdbc.queryForObject("select count(*) from recu_a_relire where etablissement = ? and relu_le is "
                + "null", Integer.class, ici.code())).isZero();
        assertThat(jdbc.queryForList("select jeton from jeton_d_appareil where etablissement = ?", String.class,
                ici.code())).containsExactly("ExponentPushToken[essai-recu]");
    }

    @Test
    @DisplayName("ADR-0109 : la relecture planifiée, sans passerelle dans l'environnement, ne consigne rien")
    void relectureSansPasserelle() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ordonnanceur.relireLesRecus();
        assertThat(jdbc.queryForObject("select count(*) from livraison_de_notification where etablissement = ?",
                Integer.class, ici.code())).isZero();
    }

    @Nested
    @DisplayName("Contrat des reçus de livraison, sur PostgreSQL")
    class ContratDesRecus extends ContratDesRecusDeLivraison {

        private IdentifiantEtablissement ici;

        @Override
        protected BoiteDEnvoi boite() {
            return boite;
        }

        @Override
        protected RecusDeLivraison recus() {
            return recusDeLivraison;
        }

        @Override
        protected IdentifiantEtablissement ici() {
            if (ici == null) {
                ici = nouvelEtablissement();
            }
            return ici;
        }
    }

    @Nested
    @DisplayName("Contrat de la boîte d'envoi, sur PostgreSQL")
    class Contrat extends ContratDeLaBoiteDEnvoi {

        private IdentifiantEtablissement ici;
        private IdentifiantEtablissement ailleurs;

        @Override
        protected BoiteDEnvoi boite() {
            return boite;
        }

        @Override
        protected NotificationsRecues recues() {
            return recues;
        }

        @Override
        protected IdentifiantEtablissement ici() {
            if (ici == null) {
                ici = nouvelEtablissement();
            }
            return ici;
        }

        @Override
        protected IdentifiantEtablissement ailleurs() {
            if (ailleurs == null) {
                ailleurs = nouvelEtablissement();
            }
            return ailleurs;
        }
    }
}
