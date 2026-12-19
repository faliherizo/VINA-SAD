package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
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
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Étapes de « L'exploitation lit le registre des tentatives sur compte inconnu » (US-508, CE-01 à CE-04). */
public class EtapesDuRegistreDesTentativesInconnues {

    private static final String ADRESSE = "/api/exploitation/tentatives-sur-compte-inconnu";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final String lecteur = "exploitant." + UUID.randomUUID().toString().substring(0, 8);
    private IdentifiantEtablissement ici;
    private String identifiant;
    private MockHttpServletResponse reponse;

    public EtapesDuRegistreDesTentativesInconnues(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                  DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("deux tentatives de connexion sur un même identifiant que personne ne porte")
    public void deuxTentatives() throws Exception {
        identifiant = "fantome." + UUID.randomUUID();
        for (int fois = 0; fois < 2; fois++) {
            mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"identifiant\":\"" + identifiant + "\",\"motDePasse\":\"mauvais-mot-de-passe\"}"));
        }
    }

    @Quand("l'exploitation lit le registre des tentatives sur compte inconnu")
    public void exploitation() throws Exception {
        reponse = mvc.perform(en(get(ADRESSE), "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Quand("l'administration d'un établissement lit le registre des tentatives sur compte inconnu")
    public void administration() throws Exception {
        reponse = mvc.perform(en(get(ADRESSE), "ROLE_TS_ADMINISTRATION")).andReturn().getResponse();
    }

    @Quand("l'exploitation lit le registre du {string} au {string}")
    public void periode(String du, String au) throws Exception {
        reponse = mvc.perform(en(get(ADRESSE).param("du", du).param("au", au), "ROLE_TS_SUPER_ADMIN")).andReturn()
                .getResponse();
    }

    @Alors("la réponse du registre est {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).isEqualTo(attendu);
    }

    @Alors("le registre montre ces tentatives par leur empreinte seulement, répétées au moins {int} fois")
    public void montre(int repetitions) throws Exception {
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(corps).doesNotContain(identifiant);
        JsonNode vue = JSON.readTree(corps);
        assertThat(vue.get("total").asLong()).isGreaterThanOrEqualTo(2);
        assertThat(vue.get("fuseau").asString()).isNotBlank();
        assertThat(StreamSupport.stream(vue.get("tentatives").spliterator(), false)
                .filter(tentative -> tentative.get("repetitions").asLong() >= repetitions)
                .map(tentative -> tentative.get("empreinte").asString())).isNotEmpty()
                .allMatch(empreinte -> empreinte.matches("[0-9a-f]{64}"));
    }

    @Alors("la lecture du registre est journalisée, réussie")
    public void journaliseeReussie() {
        assertThat(traces(true)).isOne();
    }

    @Alors("rien du registre n'est rendu")
    public void rienRendu() throws Exception {
        // Le refus est une réponse de problème dont « instance » reprend l'adresse demandée : c'est le contenu du
        // registre qui ne doit pas sortir, pas le mot qui figure dans l'adresse (C-2026-010).
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        JsonNode vue = JSON.readTree(corps);
        assertThat(vue.has("tentatives")).isFalse();
        assertThat(vue.has("total")).isFalse();
        assertThat(corps).doesNotContain("empreinte");
        assertThat(traces(true)).isZero();
    }

    private long traces(boolean reussie) {
        return jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and auteur = ? "
                + "and acte = 'CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU' and reussi = ?", Long.class, ici.code(),
                lecteur, reussie);
    }

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String role) {
        if (ici == null) {
            ici = etablissements.nouveau();
        }
        return requete.header("X-Telesoin-Utilisateur", lecteur).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role);
    }
}
