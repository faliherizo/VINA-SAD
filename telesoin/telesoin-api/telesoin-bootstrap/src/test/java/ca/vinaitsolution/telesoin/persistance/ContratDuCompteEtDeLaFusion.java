package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Critère 19.7, US-647 (ADR-0244) — contrat joué sur chaque SGBD, par la voie HTTP : l'usager du dossier versé se
 * connecte et lit le dossier conservé; si les deux dossiers ont un compte, celui du versé est suspendu et l'autre
 * avisé; l'annulation rétablit chacun et coupe la session ouverte sur l'autre dossier; le proche suit le consentement
 * reporté; un autre établissement n'en voit rien.
 */
public interface ContratDuCompteEtDeLaFusion {

    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    String NAISSANCE = "1948-05-31";
    String MOT_DE_PASSE = "Un mot de passe assez long 647";

    MockMvc mvc();

    /** Un établissement de la base essayée, où l'essai inscrit ses fiches. */
    String etablissement();

    /** Un autre établissement de la même base. */
    String autreEtablissement();

    DepotDoublonsDUsagers doublons();

    DepotConsentements consentements();

    CloisonnementDeLaBase cloisonnement();

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String etablissement,
                                                String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", etablissement)
                .header("X-Telesoin-Roles", role).header("Accept-Language", "fr-CA")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletRequestBuilder inscription(MockHttpServletRequestBuilder requete) {
        return comme(requete, etablissement(), "essai.647.inscription", "ROLE_TS_INSCRIPTION");
    }

    private MockHttpServletResponse appeler(MockHttpServletRequestBuilder requete) throws Exception {
        return mvc().perform(requete).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int attendu) throws Exception {
        MockHttpServletResponse reponse = appeler(requete);
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isEqualTo(attendu);
        return corps.isEmpty() ? JSON.nullNode() : JSON.readTree(corps);
    }

    private static String adresse() {
        ThreadLocalRandom alea = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(alea.nextInt(256), alea.nextInt(256), alea.nextInt(1, 255));
    }

    private static String nam() {
        String debut = "FUSI%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String inscrire() throws Exception {
        return lire(inscription(post("/api/registre-usagers")).content(JSON.writeValueAsString(Map.of("nam", nam(),
                "nom", "Tremblay", "prenom", "Rita", "dateDeNaissance", NAISSANCE))), 201).get("identifiant").asString();
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), etablissement(), "essai.647.pilotage",
                "ROLE_TS_PILOTAGE"), 200)) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    /** Le compte du portail de cette fiche, ouvert comme l'usager l'ouvre : invitation, puis activation. */
    private String ouvrirLeCompte(String usager) throws Exception {
        MockHttpServletRequestBuilder infirmiere = comme(post("/api/registre-usagers/" + usager
                + "/consentements-par-finalite"), etablissement(), "essai.647.infirmiere", "ROLE_TS_INTERVENANT");
        lire(infirmiere.content(JSON.writeValueAsString(Map.of("finalite", valeur("finalite-de-consentement",
                "PORTAIL"), "nature", "ACCORD", "moyen", valeur("moyen-de-recueil-du-consentement",
                "VERBAL_EN_PERSONNE"), "versionDuTexte", "PORTAIL v1"))), 201);
        JsonNode remise = lire(comme(post("/api/registre-usagers/" + usager + "/portail/invitations"),
                etablissement(), "essai.647.infirmiere", "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("nature", "USAGER"))), 201);
        String jeton = remise.get("lienDActivation").asString().substring("/activation#jeton=".length());
        return lire(post("/api/activation").contentType(MediaType.APPLICATION_JSON).header("Accept-Language", "fr-CA")
                .content(JSON.writeValueAsString(Map.of("jeton", jeton, "code", remise.get("codeDeRemise").asString(),
                        "dateDeNaissance", NAISSANCE, "motDePasse", MOT_DE_PASSE)))
                .with(demande -> {
                    demande.setRemoteAddr(adresse());
                    return demande;
                }), 200).get("identifiant").asString();
    }

    private MvcResult connecter(String identifiant) throws Exception {
        return mvc().perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("identifiant", identifiant, "motDePasse", MOT_DE_PASSE)))
                .with(demande -> {
                    demande.setRemoteAddr(adresse());
                    return demande;
                })).andReturn();
    }

    private MockHttpSession sessionDe(String identifiant, String dossierAttendu) throws Exception {
        MvcResult connexion = connecter(identifiant);
        String corps = connexion.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(connexion.getResponse().getStatus()).as(corps).isEqualTo(200);
        assertThat(JSON.readTree(corps).get("identifiant").asString()).isEqualTo(dossierAttendu);
        return (MockHttpSession) connexion.getRequest().getSession(false);
    }

    private String signaler(String conserve, String verse) {
        IdentifiantEtablissement ici = new IdentifiantEtablissement(etablissement());
        DoublonDUsagers doublon = new DoublonDUsagers(UUID.randomUUID(), ici,
                new IdentifiantUsager(UUID.fromString(conserve)), new IdentifiantUsager(UUID.fromString(verse)),
                DoublonDUsagers.Origine.FUSION_A40, Optional.empty(), Instant.now(), List.of());
        cloisonnement().restreindreA(ici, () -> {
            doublons().signaler(doublon);
            return null;
        });
        return doublon.identifiant().toString();
    }

    private JsonNode decider(String doublon, String geste, String etablissement, int attendu) throws Exception {
        return lire(comme(post("/api/registre-usagers/doublons/" + doublon + "/" + geste), etablissement,
                "essai.647.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("motif", "Décision de l'essai US-647"))), attendu);
    }

    private void consentir(String usager, String proche) throws Exception {
        IdentifiantEtablissement ici = new IdentifiantEtablissement(etablissement());
        IdentifiantValeur type = new IdentifiantValeur(UUID.fromString(valeur("type-de-beneficiaire",
                "PROCHE_AIDANT")));
        cloisonnement().restreindreA(ici, () -> {
            consentements().enregistrer(Consentement.accorder(new IdentifiantUsager(UUID.fromString(usager)), ici,
                    new Consentement.Beneficiaire(proche, type, PorteeConsentement.consultationSeule()),
                    Instant.now().minusSeconds(60), "essai.647.infirmiere"));
            return null;
        });
    }

    private int rappelsDuProche(String proche, String usager) throws Exception {
        return appeler(comme(get("/api/communication/usagers/" + usager + "/rappels"), etablissement(), proche,
                "ROLE_TS_PROCHE")).getStatus();
    }

    private List<String> naturesDesAvis(MockHttpSession session) throws Exception {
        return JSON.readerForListOf(JsonNode.class).<List<JsonNode>>readValue(lire(get("/api/mes-avis-de-compte")
                .session(session), 200)).stream().map(avis -> avis.get("nature").asString()).toList();
    }

    @Test
    @DisplayName("seul le versé a un compte : il se connecte au dossier conservé, le lit, et en est avisé une fois")
    default void compteRedirige() throws Exception {
        String conserve = inscrire();
        String verse = inscrire();
        String compte = ouvrirLeCompte(verse);
        String doublon = signaler(conserve, verse);

        JsonNode decision = decider(doublon, "fusion", etablissement(), 200);

        assertThat(decision.get("effet").get("surLesComptes").asString()).isEqualTo("REDIRIGE");
        MockHttpSession session = sessionDe(compte, conserve);
        assertThat(appeler(get("/api/communication/usagers/" + conserve + "/rappels").session(session)).getStatus())
                .isEqualTo(200);
        assertThat(appeler(get("/api/communication/usagers/" + verse + "/rappels").session(session)).getStatus())
                .isEqualTo(403);
        JsonNode avis = lire(get("/api/mes-avis-de-compte").session(session), 200);
        assertThat(avis).singleElement().satisfies(un ->
                assertThat(un.get("nature").asString()).isEqualTo("DOSSIER_REGROUPE"));
        lire(post("/api/mes-avis-de-compte/" + avis.get(0).get("identifiant").asString() + "/lu").session(session), 204);
        assertThat(naturesDesAvis(session)).isEmpty();
    }

    @Test
    @DisplayName("l'annulation coupe la session ouverte au dossier conservé; la suivante s'ouvre au dossier versé")
    default void annulationCoupeLaSession() throws Exception {
        String conserve = inscrire();
        String verse = inscrire();
        String compte = ouvrirLeCompte(verse);
        String doublon = signaler(conserve, verse);
        decider(doublon, "fusion", etablissement(), 200);
        MockHttpSession auConserve = sessionDe(compte, conserve);

        assertThat(decider(doublon, "annulation", etablissement(), 200).get("effet").get("surLesComptes").asString())
                .isEqualTo("RETABLI");

        assertThat(appeler(get("/api/mes-avis-de-compte").session(auConserve)).getStatus()).isEqualTo(401);
        MockHttpSession auVerse = sessionDe(compte, verse);
        assertThat(naturesDesAvis(auVerse)).containsExactlyInAnyOrder("DOSSIER_REGROUPE", "FUSION_ANNULEE");
    }

    @Test
    @DisplayName("les deux ont un compte : celui du versé est suspendu, l'autre avisé; l'annulation le rétablit")
    default void deuxComptes() throws Exception {
        String conserve = inscrire();
        String verse = inscrire();
        String compteConserve = ouvrirLeCompte(conserve);
        String compteVerse = ouvrirLeCompte(verse);
        String doublon = signaler(conserve, verse);

        assertThat(decider(doublon, "fusion", etablissement(), 200).get("effet").get("surLesComptes").asString())
                .isEqualTo("SUSPENDU");

        assertThat(connecter(compteVerse).getResponse().getStatus()).isEqualTo(401);
        assertThat(naturesDesAvis(sessionDe(compteConserve, conserve))).containsExactly("AUTRE_COMPTE_SUSPENDU");

        decider(doublon, "annulation", etablissement(), 200);
        assertThat(naturesDesAvis(sessionDe(compteVerse, verse))).containsExactly("FUSION_ANNULEE");
    }

    @Test
    @DisplayName("le proche suit son consentement reporté au dossier conservé, et le retrouve au versé à l'annulation")
    default void procheApresLaFusion() throws Exception {
        String conserve = inscrire();
        String verse = inscrire();
        String proche = "proche.647." + UUID.randomUUID().toString().substring(0, 8);
        consentir(verse, proche);
        String doublon = signaler(conserve, verse);
        assertThat(rappelsDuProche(proche, conserve)).isEqualTo(403);

        assertThat(decider(doublon, "fusion", etablissement(), 200).get("effet").get("consentementsReportes").asInt())
                .isEqualTo(1);
        assertThat(rappelsDuProche(proche, conserve)).isEqualTo(200);
        assertThat(rappelsDuProche(proche, verse)).isEqualTo(403);

        decider(doublon, "annulation", etablissement(), 200);
        assertThat(rappelsDuProche(proche, verse)).isEqualTo(200);
        assertThat(rappelsDuProche(proche, conserve)).isEqualTo(403);
    }

    @Test
    @DisplayName("un autre établissement ne voit ni ne décide la fusion, et ses usagers n'en sont pas touchés")
    default void isolementParEtablissement() throws Exception {
        String conserve = inscrire();
        String verse = inscrire();
        String compte = ouvrirLeCompte(verse);
        String doublon = signaler(conserve, verse);

        decider(doublon, "fusion", autreEtablissement(), 404);
        assertThat(lire(comme(get("/api/registre-usagers/doublons?aDecider=false"), autreEtablissement(),
                "essai.647.inscription", "ROLE_TS_INSCRIPTION"), 200).toString()).doesNotContain(doublon);

        sessionDe(compte, verse);
    }
}
