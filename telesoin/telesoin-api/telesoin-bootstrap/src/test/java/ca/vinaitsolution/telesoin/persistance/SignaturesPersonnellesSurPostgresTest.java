package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.signature.ReglageDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.application.signature.SignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.EvenementsVinaSign;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Critère 4.8 sur la vraie base (Liquibase 167, ADR-0126) : la signature personnelle de bout en bout par les points
 * d'entrée — ouverture, webhook signé HMAC (idempotent, hors cloisonnement le temps de retrouver l'enveloppe),
 * conclusion, vérification au panneau, annulation —, la preuve en ajout seul, le journal des événements en ajout seul.
 * Le fournisseur est un double fidèle au contrat du port (éprouvé contre le vrai VinaSign dans l'infrastructure); les
 * établissements « SP-… » exigent la signature personnelle.
 */
@AutoConfigureMockMvc
@Import(SignaturesPersonnellesSurPostgresTest.Doublures.class)
@TestPropertySource(properties = "telesoin.signature-electronique.vinasign.secrets-webhook=secret-des-essais")
@DisplayName("Signatures personnelles sur PostgreSQL : points d'entrée, webhook, preuves (critère 4.8, ADR-0126)")
class SignaturesPersonnellesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String AUTRICE = "inf.sp";
    private static final String SECRET = "secret-des-essais";
    static final FournisseurDEssai FOURNISSEUR = new FournisseurDEssai();

    /** Un fournisseur de signature personnelle en mémoire : le signataire signe quand l'essai le dit. */
    static final class FournisseurDEssai implements ServiceDeSignaturePersonnelle {

        private final Map<String, DemandeDeSignaturePersonnelle> demandes = new ConcurrentHashMap<>();
        private final Map<String, IssueDeSignaturePersonnelle.Statut> statuts = new ConcurrentHashMap<>();
        private final SignatureAuthentifieeInterne cachet = new SignatureAuthentifieeInterne(Clock.systemUTC());

        @Override
        public String fournisseur() {
            return "vinasign";
        }

        @Override
        public SessionDeSignaturePersonnelle ouvrir(DemandeDeSignaturePersonnelle demande) {
            String id = UUID.randomUUID().toString();
            demandes.put(id, demande);
            statuts.put(id, IssueDeSignaturePersonnelle.Statut.EN_COURS);
            return new SessionDeSignaturePersonnelle(new EnveloppeDeSignature(id),
                    URI.create("https://signer.vinasign.essai/integre/" + id), Instant.now().plusSeconds(300));
        }

        @Override
        public IssueDeSignaturePersonnelle issue(EnveloppeDeSignature enveloppe, EmpreinteDuContenu empreinte) {
            if (!empreinte.equals(demandes.get(enveloppe.identifiant()).empreinte())) {
                throw new ActeDeSignatureEnConflit("Autre empreinte.");
            }
            IssueDeSignaturePersonnelle.Statut statut = statuts.get(enveloppe.identifiant());
            return statut == IssueDeSignaturePersonnelle.Statut.SIGNEE
                    ? IssueDeSignaturePersonnelle.signee(new IssueDeSignaturePersonnelle.SignatureRecueillie(
                    "signataire-" + enveloppe.identifiant(), Instant.now(), cachet.sceller(empreinte)))
                    : IssueDeSignaturePersonnelle.sans(statut);
        }

        @Override
        public void annuler(EnveloppeDeSignature enveloppe) {
            statuts.put(enveloppe.identifiant(), IssueDeSignaturePersonnelle.Statut.ANNULEE);
        }

        void signer(String enveloppe) {
            statuts.put(enveloppe, IssueDeSignaturePersonnelle.Statut.SIGNEE);
        }
    }

    @TestConfiguration
    static class Doublures {

        @Bean
        @Primary
        SignaturesPersonnelles signaturesPersonnellesDEssai() {
            return new SignaturesPersonnelles(List.of(FOURNISSEUR), etablissement -> etablissement.code().startsWith("SP-")
                    ? Optional.of(new ReglageDeSignaturePersonnelle("vinasign", NiveauDeSignature.SIMPLE,
                    "https://signer.vinasign.essai")) : Optional.empty());
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private record Document(IdentifiantEtablissement ici, UUID usager, String version) {

        String adresse() {
            return "/api/signatures/usagers/" + usager + "/documents/version-de-plan/" + version;
        }
    }

    private Document document(String prefixe) {
        IdentifiantEtablissement ici = nouvelEtablissement(prefixe + UUID.randomUUID().toString().substring(0, 8));
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                        + "creee_par) values (?, ?, ?, 'Gagnon', 'Paul', ?, 'DOSSIER_CLINIQUE', ?, 'essai')", usager,
                ici.code(), nam(), java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)), Timestamp.from(Instant.now()));
        UUID type = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'type-de-plan', 'PTI-SP', null, 99, true)", type, ici.code());
        UUID plan = UUID.randomUUID();
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre) "
                + "values (?, ?, ?, ?, 'PTI')", plan, ici.code(), usager, type);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                + "en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, ?, ?, ?)", version, plan, ici.code(),
                usager, LocalDate.now(ZoneId.of("America/Toronto")), AUTRICE, Timestamp.from(Instant.now()));
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                + "problematique, objectif, moyens, etat) values (?, ?, ?, 1, ?, 'Plaie', 'Plaie refermée', "
                + "'Pansement', 'ACTIF')", version, ici.code(), usager, UUID.randomUUID());
        return new Document(ici, usager, plan + "-v1");
    }

    private static String nam() {
        String debut = "GAGP%02d%02d%02d".formatted(java.util.concurrent.ThreadLocalRandom.current().nextInt(50, 100),
                java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 13),
                java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 29));
        return java.util.stream.IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide).findFirst()
                .orElseThrow();
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, Document document) {
        return requete.header("X-Telesoin-Utilisateur", AUTRICE).header("X-Telesoin-Etablissement",
                document.ici().code()).header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String ouvrir(Document document) throws Exception {
        String corps = mvc.perform(comme(post(document.adresse() + "/signature-personnelle"), document)
                        .content("{\"etape\":\"SIGNATURE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(corps).path("enveloppe").asString();
    }

    private int webhook(String identifiant, String type, String enveloppe, String secret) throws Exception {
        byte[] corps = ("{\"id\":\"" + identifiant + "\",\"type\":\"" + type + "\",\"createdAt\":\"" + Instant.now()
                + "\",\"data\":{\"envelopeId\":\"" + enveloppe + "\"}}").getBytes(StandardCharsets.UTF_8);
        return mvc.perform(post("/api/integrations/vinasign/evenements").contentType(MediaType.APPLICATION_JSON)
                        .header("VinaSign-Signature", EvenementsVinaSign.signer(secret, Instant.now().getEpochSecond(), corps))
                        .content(corps))
                .andReturn().getResponse().getStatus();
    }

    private String etat(String enveloppe) {
        return jdbc.queryForObject("select etat from signature_personnelle where enveloppe = ?", String.class, enveloppe);
    }

    @Test
    @DisplayName("ouvrir, webhook signé (idempotent), conclure, vérifier : l'acte, son sceau et sa preuve sont en base")
    void deBoutEnBout() throws Exception {
        Document document = document("SP-");
        mvc.perform(comme(get(document.adresse()), document)).andExpect(status().isOk())
                .andExpect(jsonPath("$.signaturePersonnelle.exigee").value(true))
                .andExpect(jsonPath("$.signaturePersonnelle.origine").value("https://signer.vinasign.essai"));
        String enveloppe = ouvrir(document);
        assertThat(etat(enveloppe)).isEqualTo("EN_COURS");

        mvc.perform(comme(post(document.adresse() + "/signature-personnelle/" + enveloppe + "/conclusion"), document))
                .andExpect(status().isConflict());
        FOURNISSEUR.signer(enveloppe);
        String evenement = UUID.randomUUID().toString();
        assertThat(webhook(evenement, "signer.signed", enveloppe, SECRET)).isEqualTo(204);
        assertThat(webhook(evenement, "signer.signed", enveloppe, SECRET)).isEqualTo(204);
        assertThat(etat(enveloppe)).isEqualTo("SIGNEE");
        assertThat(jdbc.queryForObject("select count(*) from evenement_de_signature_recu where enveloppe = ? "
                + "and etablissement = ?", Integer.class, enveloppe, document.ici().code())).isOne();

        mvc.perform(comme(post(document.adresse() + "/signature-personnelle/" + enveloppe + "/conclusion"), document))
                .andExpect(status().isOk()).andExpect(jsonPath("$.etat").value("SIGNE"));
        assertThat(etat(enveloppe)).isEqualTo("CONCLUE");
        assertThat(jdbc.queryForObject("select niveau from preuve_de_signature_personnelle where enveloppe = ?",
                String.class, enveloppe)).isEqualTo("simple");
        JsonNode verification = JSON.readTree(mvc.perform(comme(get(document.adresse() + "/verification"), document))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(verification.path("sceaux").path(0).path("valide").asBoolean()).isTrue();
        assertThat(verification.path("sceaux").path(0).path("personnelle").path("enveloppe").asString()).isEqualTo(enveloppe);
        mvc.perform(comme(get(document.adresse()), document))
                .andExpect(jsonPath("$.signaturePersonnelle.derniere.etat").value("CONCLUE"));
    }

    @Test
    @DisplayName("l'acte direct est refusé là où la signature personnelle est exigée; ailleurs, elle n'est pas offerte")
    void exigence() throws Exception {
        Document exigee = document("SP-");
        mvc.perform(comme(post(exigee.adresse() + "/signature"), exigee)).andExpect(status().isConflict());
        Document ailleurs = document("T-");
        mvc.perform(comme(get(ailleurs.adresse()), ailleurs))
                .andExpect(jsonPath("$.signaturePersonnelle").doesNotExist());
        mvc.perform(comme(post(ailleurs.adresse() + "/signature-personnelle"), ailleurs).content("{\"etape\":\"SIGNATURE\"}"))
                .andExpect(status().isConflict());
        mvc.perform(comme(post(ailleurs.adresse() + "/signature-personnelle"), ailleurs).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("annuler clôt la signature; un refus annoncé par webhook la clôt aussi")
    void annulerEtRefus() throws Exception {
        Document document = document("SP-");
        String annulee = ouvrir(document);
        mvc.perform(comme(post(document.adresse() + "/signature-personnelle/" + annulee + "/annulation"), document))
                .andExpect(status().isNoContent());
        assertThat(etat(annulee)).isEqualTo("ANNULEE");
        String refusee = ouvrir(document);
        assertThat(webhook(UUID.randomUUID().toString(), "signer.declined", refusee, SECRET)).isEqualTo(204);
        assertThat(etat(refusee)).isEqualTo("REFUSEE");
        assertThat(jdbc.queryForObject("select close_le is not null from signature_personnelle where enveloppe = ?",
                Boolean.class, refusee)).isTrue();
    }

    @Test
    @DisplayName("webhook mal signé : 401, rien n'est consigné; enveloppe inconnue : 204, consigné sans établissement")
    void webhooks() throws Exception {
        String inconnue = UUID.randomUUID().toString();
        String evenement = UUID.randomUUID().toString();

        assertThat(webhook(evenement, "signer.signed", inconnue, "mauvais-secret")).isEqualTo(401);
        assertThat(jdbc.queryForObject("select count(*) from evenement_de_signature_recu where identifiant = ?",
                Integer.class, evenement)).isZero();
        assertThat(webhook(evenement, "envelope.sent", inconnue, SECRET)).isEqualTo(204);
        assertThat(jdbc.queryForObject("select etablissement from evenement_de_signature_recu where identifiant = ?",
                String.class, evenement)).isNull();
    }

    @Test
    @DisplayName("ajout seul : la preuve et le journal des événements refusent modification et suppression")
    void ajoutSeul() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        SignaturesDEssai.peupler(jdbc, ici, UUID.randomUUID(), "sp");
        for (String table : new String[] {"preuve_de_signature_personnelle", "evenement_de_signature_recu"}) {
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ici.code()))
                    .as(table).hasMessageContaining("ajout seul");
            assertThatThrownBy(() -> jdbc.update("update " + table + " set etablissement = etablissement "
                    + "where etablissement = ?", ici.code())).as(table).hasMessageContaining("ajout seul");
        }
        assertThatThrownBy(() -> jdbc.update("update signature_personnelle set etat = 'CONCLUE', close_le = null "
                + "where etablissement = ?", ici.code())).hasMessageContaining("ck_signature_personnelle_close");
    }
}
