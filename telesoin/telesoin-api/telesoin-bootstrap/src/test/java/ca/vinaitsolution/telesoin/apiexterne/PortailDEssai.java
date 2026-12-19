package ca.vinaitsolution.telesoin.apiexterne;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Un établissement d'essai où une demande est orientée vers un partenaire, dont un compte de service est rattaché
 * (ADR-0047) — la situation que l'API d'échange externe sert (ADR-0096).
 *
 * <p>Écrite comme les écrans l'écriraient, par les points d'entrée de la plateforme, sous les en-têtes d'identité du
 * profil {@code test-postgres}; seuls les comptes, l'équipe et le territoire sont écrits en base, propres à
 * l'établissement. Commune à l'essai d'intégration sur Keycloak et aux scénarios BDD.
 */
public final class PortailDEssai {

    public static final String PILOTE = "essai.role_ts_pilotage";
    public static final String INTERVENANTE = "essai.role_ts_intervenant";
    public static final String ADMINISTRATION = "essai.role_ts_administration";

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentifiantEtablissement ici;

    /** Ce que l'établissement d'essai contient, pour les adresses et les assertions. */
    public record Situation(IdentifiantEtablissement etablissement, String compteDeService, String partenaire,
                            String orientation, String demande, String usager) {
    }

    public PortailDEssai(MockMvc mvc, JdbcTemplate jdbc, IdentifiantEtablissement ici) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.ici = ici;
    }

    public Situation preparer() throws Exception {
        String code = ici.code();
        String compte = "svc.externe." + code.toLowerCase();
        compte(compte, "ROLE_TS_PARTENAIRE");
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, INTERVENANTE);
        jdbc.update("insert into territoire (code, etablissement, libelle) values ('GASPE', ?, 'RLS de La Côte-de-Gaspé')",
                code);
        String type = valeur("type-de-partenaire", "EESAD");
        String service = valeur("service-offert", "SOINS_INFIRMIERS");
        String partenaire = partenaire(type, service);
        executer(comme(post(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.ADRESSE.formatted(type)), ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION").content(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.corps(jdbc, code)), 200);
        executer(comme(post("/api/partenaires/" + partenaire + "/comptes"), ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION").content("{\"compte\":\"" + compte + "\"}"), 201);
        // US-624 (ADR-0234) : le compte emprunté par le client externe a son second facteur, sans quoi le jeton
        // n'ouvre rien.
        ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.secondFacteurActif(jdbc, compte);
        String usager = usager();
        UUID demande = UUID.randomUUID();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)", demande,
                code, UUID.fromString(usager), UUID.fromString(service), UUID.fromString(premiere("provenance-de-demande")),
                UUID.fromString(premiere("priorite-de-demande")), LocalDateTime.now(ZoneOffset.UTC).minusDays(3), equipe);
        String orientation = executer(comme(post("/api/demandes/" + demande + "/orientations"), INTERVENANTE,
                "ROLE_TS_INTERVENANT").content("{\"partenaire\":\"" + partenaire
                + "\",\"motif\":\"Soins de plaie par l'EÉSAD\"}"), 201).get("identifiant").asString();
        return new Situation(ici, compte, partenaire, orientation, demande.toString(), usager);
    }

    /** Requête sous les en-têtes d'identité d'essai, dans l'établissement préparé. */
    public MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String compte, String role) {
        return requete.header("X-Telesoin-Utilisateur", compte).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private void compte(String compte, String role) {
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", compte, compte, ici.code(),
                "Système de l'EÉSAD", LocalDateTime.now(ZoneOffset.UTC));
        jdbc.update("insert into compte_role (compte, role) values (?, ?)", compte, role);
    }

    private String partenaire(String type, String service) throws Exception {
        String identifiant = executer(comme(post("/api/partenaires"), PILOTE, "ROLE_TS_PILOTAGE").content(
                "{\"nom\":\"EÉSAD de la Côte\",\"type\":\"" + type + "\",\"telephone\":\"418-555-0101\","
                        + "\"territoires\":[\"GASPE\"],\"services\":[\"" + service + "\"],\"responsables\":"
                        + "[{\"nom\":\"Julie Cyr\",\"telephone\":\"418-555-0102\"}]}"), 201)
                .get("partenaire").get("identifiant").asString();
        executer(comme(post("/api/partenaires/" + identifiant + "/ententes"), PILOTE, "ROLE_TS_PILOTAGE")
                .content("{\"reference\":\"C-2027-01\",\"services\":[\"" + service + "\"],\"debut\":\""
                        + LocalDate.now(TORONTO).minusDays(30) + "\"}"), 201);
        return identifiant;
    }

    private String usager() throws Exception {
        return executer(comme(post("/api/registre-usagers"), "essai.role_ts_inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", "TREL" + nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))), 201)
                .get("identifiant").asString();
    }

    /** Huit chiffres d'un NAM valide après les quatre lettres, au hasard pour ne pas heurter un autre essai. */
    private static String nam() {
        ThreadLocalRandom hasard = ThreadLocalRandom.current();
        String debut = "%02d%02d%02d".formatted(hasard.nextInt(50, 100), hasard.nextInt(1, 13), hasard.nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin)).filter(candidat -> {
            try {
                new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie("TREL" + candidat);
                return true;
            } catch (RuntimeException invalide) {
                return false;
            }
        }).findFirst().orElseThrow();
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : executer(comme(get("/api/referentiels/" + type), PILOTE, "ROLE_TS_PILOTAGE"), 200)) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String premiere(String type) throws Exception {
        return executer(comme(get("/api/referentiels/" + type), PILOTE, "ROLE_TS_PILOTAGE"), 200).get(0).get("id")
                .asString();
    }

    private JsonNode executer(MockHttpServletRequestBuilder requete, int attendu) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isEqualTo(attendu);
        return JSON.readTree(corps);
    }
}
