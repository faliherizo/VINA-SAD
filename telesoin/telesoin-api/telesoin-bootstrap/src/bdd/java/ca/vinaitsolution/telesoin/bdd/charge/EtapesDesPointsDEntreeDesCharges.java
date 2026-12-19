package ca.vinaitsolution.telesoin.bdd.charge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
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
 * Étapes de « Points d'entrée des charges de travail et de cas » (US-413, CE-01 à CE-17).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres}. Louise est inscrite par
 * l'API du registre; l'équipe est écrite en base. Les adresses citent des repères — {@code {equipe}},
 * {@code {usager}}, {@code {pivot}}, {@code {attribution}}… — que ces étapes remplacent; les acteurs sont ceux du
 * type de paramètre {@code {acteur}} des étapes de la planification.
 */
public class EtapesDesPointsDEntreeDesCharges {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String PILOTE = "essai.role_ts_pilotage";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesCharges(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                            DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Louise peut être confiée à l'intervenante de l'équipe")
    public void etablissementNeuf() throws Exception {
        ici = etablissements.nouveau();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        executer(comme(post("/api/registre-usagers"), ici, new String[]{"essai.inscription", "ROLE_TS_INSCRIPTION"})
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))));
        reperes.put("{usager}", JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("identifiant")
                .asString());
        reperes.put("{equipe}", equipe.toString());
        reperes.put("{inconnu}", UUID.randomUUID().toString());
        reperes.put("{pivot}", valeur("role-aupres-de-l-usager", "INTERVENANT_PIVOT"));
    }

    @Etantdonné("Louise attribuée à l'intervenante comme pivot")
    public void attribuee() throws Exception {
        executer(comme(post("/api/charges/cas/attributions"), ici, new String[]{PILOTE, "ROLE_TS_PILOTAGE"})
                .content(remplacer("{\"usager\":\"{usager}\",\"intervenant\":\"" + INTERVENANTE
                        + "\",\"role\":\"{pivot}\"}")));
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
        reperes.put("{attribution}", JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8))
                .get("attributions").get(0).get("identifiant").asString());
    }

    @Quand("{acteur} appelle les charges en {word} {string}")
    public void appelle(String[] acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur));
    }

    @Quand("{acteur} appelle les charges en {word} {string} avec {string}")
    public void appelleAvec(String[] acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur).content(remplacer(corps)));
    }

    @Quand("le pilotage d'un autre établissement appelle les charges en {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveau(),
                new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
    }

    @Alors("les charges répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse des charges contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(remplacer(texte));
    }

    private static String nam() {
        String debut = "CHAB%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String valeur(String type, String code) throws Exception {
        executer(comme(get("/api/referentiels/" + type), ici, new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
        for (JsonNode valeur : JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        return resultat;
    }

    private static MockHttpServletRequestBuilder requete(String verbe, String adresse) {
        return switch (verbe) {
            case "GET" -> get(adresse);
            case "POST" -> post(adresse);
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }
}
