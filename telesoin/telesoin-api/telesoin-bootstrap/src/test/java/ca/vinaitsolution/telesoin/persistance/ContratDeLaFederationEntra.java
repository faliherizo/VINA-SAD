package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.CertificatDEssai;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurOidcSimule;
import ca.vinaitsolution.telesoin.infrastructure.securite.HorlogeReglable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-629 de bout en bout, joué sur chaque SGBD par la voie HTTP (ADR-0249, Liquibase 384/385) : deux établissements
 * déclarent le même locataire à la forme d'Entra ID v2.0, le client s'authentifie par certificat
 * ({@code private_key_jwt}), le {@code tid} est vérifié et conservé, et les groupes de la première connexion proposent
 * un rôle que l'administration confirme.
 *
 * <p>Le fournisseur est le double Java à la forme publique d'Entra ID — pas Entra ID —, partagé par les classes de la
 * JVM d'essai et arrêté avec elle. Le certificat du client est produit en mémoire à l'essai; aucune clef n'est
 * versionnée.
 */
public interface ContratDeLaFederationEntra {

    String LOCATAIRE = "5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d";
    String GROUPE = "a1a1a1a1-0000-4000-8000-000000000001";
    String VARIABLE = "OIDC_ENTRA_CERTIFICAT";
    HorlogeReglable HORLOGE = new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    CertificatDEssai CERTIFICAT = new CertificatDEssai(HORLOGE.instant().plus(Duration.ofDays(365)));
    FournisseurOidcSimule FOURNISSEUR = new FournisseurOidcSimule(HORLOGE, LOCATAIRE)
            .exigerLeCertificat(CERTIFICAT.certificat());
    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    AtomicInteger ADRESSES = new AtomicInteger();

    /** L'horloge réglable et le PEM du certificat, tel que le pilote CSI de Key Vault le verserait. */
    @TestConfiguration
    class Doublures {

        @Bean
        @Primary
        Clock horlogeReglable() {
            return HORLOGE;
        }

        @Bean
        @Primary
        CoffreDeSecrets coffreDEssai() {
            return reference -> VARIABLE.equals(reference.nomDeVariable())
                    ? Optional.of(CERTIFICAT.pem()) : Optional.empty();
        }
    }

    MockMvc mvc();

    IdentifiantEtablissement capitale();

    IdentifiantEtablissement abitibi();

    /** Un compte d'intervenant neuf de l'établissement de la Capitale-Nationale. */
    String infirmiere();

    /** Un compte d'intervenant neuf de l'établissement d'Abitibi-Témiscamingue. */
    String infirmier();

    /** Une valeur lue en base, hors cloisonnement : l'essai observe, il n'agit pas. */
    <T> T enBase(String requete, Class<T> type, Object... arguments);

    <T> List<T> listeEnBase(String requete, Class<T> type, Object... arguments);

    /** À appeler avant chaque essai : fournisseur remis à zéro, même locataire déclaré par les deux établissements. */
    default void preparerLaFederation() throws Exception {
        FOURNISSEUR.reinitialiser().groupes().attesterLeLocataire(LOCATAIRE);
        configurer(capitale());
        configurer(abitibi());
    }

    private static MockHttpServletRequestBuilder sous(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "adm.entra").header("X-Telesoin-Etablissement",
                etablissement.code()).header("X-Telesoin-Roles", role);
    }

    private void configurer(IdentifiantEtablissement etablissement) throws Exception {
        String corps = """
                {"libelle":"Entra ID de Santé Québec","emetteur":"%s","identifiantClient":"%s",
                 "referenceDuSecret":"env:%s","revendicationDIdentifiant":"preferred_username",
                 "portees":[],"approbationDesAttributs":"Approbation DSI 2026-21","mfaExigeeDuFournisseur":false,
                 "active":true,"methodeDuClient":"CERTIFICAT","locataire":"%s","lireLesGroupes":true}"""
                .formatted(FOURNISSEUR.emetteur(), FournisseurOidcSimule.CLIENT, VARIABLE, LOCATAIRE);
        MvcResult resultat = mvc().perform(sous(put("/api/exploitation/etablissements/{code}/federation",
                        etablissement.code()), etablissement, "ROLE_TS_SUPER_ADMIN")
                .contentType(MediaType.APPLICATION_JSON).content(corps)).andReturn();
        assertThat(resultat.getResponse().getStatus()).as(resultat.getResponse().getContentAsString()).isEqualTo(200);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MvcResult resultat = mvc().perform(requete).andReturn();
        assertThat(resultat.getResponse().getStatus()).as(resultat.getResponse().getContentAsString()).isEqualTo(200);
        return JSON.readTree(resultat.getResponse().getContentAsString());
    }

    /** Un aller-retour chez le fournisseur pour cet établissement; rend l'adresse où l'application est renvoyée. */
    private String seConnecter(IdentifiantEtablissement etablissement, String identifiant) throws Exception {
        FOURNISSEUR.connecter(identifiant);
        int rang = ADRESSES.incrementAndGet();
        String ip = "10.62.%d.%d".formatted(rang / 256 % 256, rang % 256);
        MvcResult depart = mvc().perform(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()).with(requete -> {
                    requete.setRemoteAddr(ip);
                    return requete;
                })).andReturn();
        assertThat(depart.getResponse().getStatus()).isEqualTo(200);
        MockHttpSession session = (MockHttpSession) depart.getRequest().getSession(false);
        URI retour = FOURNISSEUR.suivre(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString());
        return mvc().perform(get("/api/session/federation/retour?" + retour.getRawQuery()).session(session)
                .with(requete -> {
                    requete.setRemoteAddr(ip);
                    return requete;
                })).andReturn().getResponse().getRedirectedUrl();
    }

    @Test
    @DisplayName("18.12 — réglage Entra ID relu, certificat et son échéance connus, essai de connexion réussi")
    default void reglageEtEssai() throws Exception {
        JsonNode federation = lire(sous(get("/api/exploitation/etablissements/{code}/federation", capitale().code()),
                capitale(), "ROLE_TS_SUPER_ADMIN"));
        assertThat(federation.get("methodeDuClient").asString()).isEqualTo("CERTIFICAT");
        assertThat(federation.get("locataire").asString()).isEqualTo(LOCATAIRE);
        assertThat(federation.get("lireLesGroupes").asBoolean()).isTrue();
        assertThat(federation.get("certificatExpireLe").asString()).isNotBlank();
        assertThat(federation.get("certificatBientotEchu").asBoolean()).isFalse();

        JsonNode essai = lire(sous(get("/api/exploitation/etablissements/{code}/federation/essai", capitale().code()),
                capitale(), "ROLE_TS_SUPER_ADMIN"));
        assertThat(essai.get("reussi").asBoolean()).as(essai.toString()).isTrue();
        assertThat(essai.get("verifications").findValuesAsString("code")).containsExactly("DECOUVERTE",
                "CLEFS_PUBLIEES", "LOCATAIRE", "IDENTIFIANTS_DU_CLIENT", "ECHEANCE_DU_CERTIFICAT");
        assertThat(enBase("select count(*) from federation_etablissement where reference_secret like ?",
                Integer.class, "%PRIVATE KEY%")).as("la clef ne touche jamais la base").isZero();
    }

    @Test
    @DisplayName("18.1, 18.12 — un locataire, deux établissements : chacun lie ses comptes; tid et oid conservés")
    default void unLocataireDeuxEtablissements() throws Exception {
        assertThat(seConnecter(capitale(), infirmiere())).isEqualTo("/connexion?federation=ok");
        assertThat(seConnecter(abitibi(), infirmier())).isEqualTo("/connexion?federation=ok");
        assertThat(FOURNISSEUR.dernierEchange()).containsKey("client_assertion").doesNotContainKey("client_secret");

        assertThat(listeEnBase("select etablissement from liaison_institutionnelle where locataire = ? "
                + "and compte in (?, ?)", String.class, LOCATAIRE, infirmiere(), infirmier()))
                .containsExactlyInAnyOrder(capitale().code(), abitibi().code());
        assertThat(enBase("select objet from liaison_institutionnelle where compte = ?", String.class,
                infirmiere())).hasSize(36);

        assertThat(seConnecter(abitibi(), infirmiere())).as("le locataire est partagé, les comptes ne le sont pas")
                .isEqualTo("/connexion?federation=refus");
    }

    @Test
    @DisplayName("18.12 — un jeton d'un autre locataire est refusé, même signé par le bon émetteur")
    default void autreLocataire() throws Exception {
        FOURNISSEUR.attesterLeLocataire("99999999-9999-4999-8999-999999999999");
        assertThat(seConnecter(capitale(), infirmiere())).isEqualTo("/connexion?federation=refus");
        assertThat(enBase("select count(*) from liaison_institutionnelle where compte = ?", Integer.class,
                infirmiere())).isZero();
    }

    @Test
    @DisplayName("18.8 — les groupes de la première connexion proposent un rôle; l'administration le confirme")
    default void groupesProposentUnRole() throws Exception {
        String code = "SAD_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        JsonNode role = JSON.readTree(mvc().perform(sous(post("/api/administration/roles"), capitale(),
                        "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON).content("""
                        {"code":"%s","libelle":"Infirmières SAD","permissions":["referentiel.referentiels.administrer"]}"""
                        .formatted(code)))
                .andReturn().getResponse().getContentAsString());
        String groupe = GROUPE.substring(0, 30) + code.substring(4).toLowerCase();
        assertThat(mvc().perform(sous(post("/api/administration/roles/groupes-du-fournisseur"), capitale(),
                        "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"groupe\":\"%s\",\"libelleDuGroupe\":\"SAD — Infirmières\",\"role\":\"%s\"}"
                                .formatted(groupe, role.get("id").asString())))
                .andReturn().getResponse().getStatus()).isEqualTo(201);
        assertThat(lire(sous(get("/api/administration/roles/groupes-du-fournisseur"), capitale(),
                "ROLE_TS_ADMINISTRATION")).findValuesAsString("groupe")).contains(groupe);

        FOURNISSEUR.groupes(groupe, "groupe-sans-correspondance");
        assertThat(seConnecter(capitale(), infirmiere())).isEqualTo("/connexion?federation=ok");
        assertThat(seConnecter(capitale(), infirmiere())).isEqualTo("/connexion?federation=ok");

        List<JsonNode> propositions = new java.util.ArrayList<>();
        lire(sous(get("/api/administration/roles/propositions"), capitale(), "ROLE_TS_ADMINISTRATION"))
                .forEach(vue -> {
                    if (vue.get("compte").asString().equals(infirmiere())) {
                        propositions.add(vue);
                    }
                });
        assertThat(propositions).as("une seule proposition : la seconde connexion ne recalcule rien").hasSize(1);
        assertThat(enBase("select count(*) from attribution_role where compte = ?", Integer.class, infirmiere()))
                .as("une proposition n'attribue rien").isZero();

        assertThat(mvc().perform(sous(post("/api/administration/roles/propositions/{id}/confirmation",
                        propositions.get(0).get("id").asString()), capitale(), "ROLE_TS_ADMINISTRATION"))
                .andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(enBase("select count(*) from attribution_role where compte = ?", Integer.class, infirmiere()))
                .isEqualTo(1);
        assertThat(enBase("select decidee_par from proposition_de_role where compte = ?", String.class,
                infirmiere())).isEqualTo("adm.entra");
    }

    /** L'oid que le fournisseur à la forme d'Entra ID attribue à cette personne, tel que le portail le montrerait. */
    private static String oidDe(String personne) {
        return UUID.nameUUIDFromBytes(("oid:" + personne).getBytes()).toString();
    }

    @Test
    @DisplayName("ADR-0261 — une personne de deux établissements : l'UPN lie le premier, la liaison préparée le second")
    default void personneDeDeuxEtablissements() throws Exception {
        String comptes = "/api/administration/comptes/";
        assertThat(seConnecter(capitale(), infirmiere())).isEqualTo("/connexion?federation=ok");
        assertThat(mvc().perform(sous(post(comptes + infirmier() + "/liaison-preparee"), abitibi(),
                        "ROLE_TS_INTERVENANT").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"%s\"}".formatted(oidDe(infirmiere()))))
                .andReturn().getResponse().getStatus()).as("refus par défaut").isEqualTo(403);
        assertThat(mvc().perform(sous(post(comptes + infirmiere() + "/liaison-preparee"), abitibi(),
                        "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"%s\"}".formatted(oidDe(infirmiere()))))
                .andReturn().getResponse().getStatus()).as("compte d'un autre établissement").isEqualTo(404);

        MvcResult preparee = mvc().perform(sous(post(comptes + infirmier() + "/liaison-preparee"), abitibi(),
                "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON)
                .content("{\"objet\":\"%s\"}".formatted(oidDe(infirmiere()).toUpperCase()))).andReturn();
        assertThat(preparee.getResponse().getStatus()).as(preparee.getResponse().getContentAsString()).isEqualTo(201);
        assertThat(lire(sous(get(comptes + "liaisons-preparees"), abitibi(), "ROLE_TS_ADMINISTRATION"))
                .findValuesAsString("objet")).containsExactly(oidDe(infirmiere()));
        assertThat(lire(sous(get(comptes + infirmier() + "/liaison-institutionnelle"), abitibi(),
                "ROLE_TS_ADMINISTRATION")).get("preparee").get("expireLe").asString()).isNotBlank();

        assertThat(seConnecter(abitibi(), infirmiere())).as("même identité, second établissement")
                .isEqualTo("/connexion?federation=ok");
        assertThat(listeEnBase("select compte from liaison_institutionnelle where objet = ? order by compte",
                String.class, oidDe(infirmiere()))).containsExactlyInAnyOrder(infirmiere(), infirmier());
        assertThat(enBase("select issue from liaison_preparee where compte = ?", String.class, infirmier()))
                .isEqualTo("CONSOMMEE");
        JsonNode etat = lire(sous(get(comptes + infirmier() + "/liaison-institutionnelle"), abitibi(),
                "ROLE_TS_ADMINISTRATION"));
        assertThat(etat.get("liee").asBoolean()).isTrue();
        assertThat(etat.path("preparee").isNull() || etat.path("preparee").isMissingNode()).isTrue();
        assertThat(mvc().perform(sous(post(comptes + infirmier() + "/liaison-preparee"), abitibi(),
                        "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"%s\"}".formatted(oidDe("autre"))))
                .andReturn().getResponse().getStatus()).as("jamais par-dessus une liaison").isEqualTo(422);
    }

    @Test
    @DisplayName("ADR-0261 — révoquée, la liaison préparée n'ouvre plus rien")
    default void liaisonRevoquee() throws Exception {
        String comptes = "/api/administration/comptes/";
        assertThat(mvc().perform(sous(post(comptes + infirmier() + "/liaison-preparee"), abitibi(),
                        "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"%s\"}".formatted(oidDe(infirmiere()))))
                .andReturn().getResponse().getStatus()).isEqualTo(201);
        assertThat(mvc().perform(sous(post(comptes + infirmier() + "/liaison-preparee/revocation"), abitibi(),
                "ROLE_TS_ADMINISTRATION")).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(seConnecter(abitibi(), infirmiere())).isEqualTo("/connexion?federation=refus");
        assertThat(enBase("select issue from liaison_preparee where compte = ?", String.class, infirmier()))
                .isEqualTo("REVOQUEE");
    }
}
