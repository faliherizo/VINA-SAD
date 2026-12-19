package ca.vinaitsolution.telesoin.bdd.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la chronologie et de l'historique du dossier » (US-417, lot B2, CE-01 à
 * CE-10), dans l'application démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil
 * {@code test-postgres}. La note est consignée par son propre point d'entrée; la version de la fiche est
 * écrite par son dépôt, comme le ferait la modification de la fiche.
 */
public class EtapesDesPointsDEntreeDeLaChronologie {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";
    private static final String DOSSIER = "/api/registre-usagers/%s/dossier/%s";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final DepotUsagers usagers;
    private final DepotEpisodesSuivi episodes;
    private final DepotHistoriqueDeLaFiche historique;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID usager;
    private MockHttpServletResponse reponse;

    @SuppressWarnings("java:S107") // Injection de cucumber-spring : un paramètre par dépôt utilisé.
    public EtapesDesPointsDEntreeDeLaChronologie(MockMvc mvc, JdbcTemplate jdbc, DepotUsagers usagers,
                                                 DepotEpisodesSuivi episodes, DepotHistoriqueDeLaFiche historique,
                                                 CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                 DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.usagers = usagers;
        this.episodes = episodes;
        this.historique = historique;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Jean Lavoie est suivi, avec une note d'intervention consignée")
    public void etablissement() throws Exception {
        ici = etablissements.nouveau();
        IdentifiantUsager identifiant = new IdentifiantUsager(UUID.randomUUID());
        usagers.enregistrer(Usager.reconstituer(identifiant, ici, new Usager.Identite(
                new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean", LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "adm", Instant.now()));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(identifiant, ici, "MPOC-STD", 1, null),
                Instant.now().minus(Duration.ofDays(10)), "pilote.bdd"));
        usager = identifiant.valeur();
        executer(comme(post("/api/interventions/usagers/" + usager), intervenante(), INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("type", typeDIntervention("APPEL_TELEPHONIQUE"),
                        "resume", "Appel de suivi : état stable.", "dureeMinutes", 15))));
        repond(201);
    }

    @Etantdonné("la fiche de l'usager modifiée par l'inscription")
    public void ficheModifiee() {
        historique.ajouter(new ModificationDeLaFiche(new IdentifiantUsager(usager), ici, "agent.inscription",
                Instant.now().minus(Duration.ofHours(1)), List.of(new ChangementDeChamp(ChangementDeChamp.TELEPHONE,
                "418 555-0101", "418 555-0199"))));
    }

    @Quand("l'intervenante lit la chronologie de l'usager")
    public void chronologie() throws Exception {
        lire("chronologie", usager, "", INTERVENANT);
    }

    @Quand("l'intervenante lit la chronologie de l'usager avec {string}")
    public void chronologieFiltree(String filtres) throws Exception {
        lire("chronologie", usager, filtres, INTERVENANT);
    }

    @Quand("le parc d'appareils lit la chronologie de l'usager")
    public void chronologieParLeParc() throws Exception {
        lire("chronologie", usager, "", "ROLE_TS_PARC");
    }

    @Quand("l'intervenante lit la chronologie d'un usager inconnu")
    public void chronologieInconnue() throws Exception {
        lire("chronologie", UUID.randomUUID(), "", INTERVENANT);
    }

    @Quand("l'intervenante lit l'historique de l'usager")
    public void historique() throws Exception {
        lire("historique", usager, "", INTERVENANT);
    }

    @Quand("l'intervenante lit l'historique de l'usager avec {string}")
    public void historiqueFiltre(String filtres) throws Exception {
        lire("historique", usager, filtres, INTERVENANT);
    }

    @Quand("le parc d'appareils lit l'historique de l'usager")
    public void historiqueParLeParc() throws Exception {
        lire("historique", usager, "", "ROLE_TS_PARC");
    }

    @Quand("l'intervenante lit l'historique d'un usager inconnu")
    public void historiqueInconnu() throws Exception {
        lire("historique", UUID.randomUUID(), "", INTERVENANT);
    }

    @Alors("la lecture du dossier répond {int}")
    public void repond(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la chronologie rendue contient une {string} et offre la rubrique {string}")
    public void chronologieRendue(String rubrique, String libelle) throws Exception {
        JsonNode corps = corps();
        assertThat(corps.get("page").get("elements").findValuesAsString("rubrique")).contains(rubrique);
        assertThat(corps.get("page").get("total").asLong()).isPositive();
        assertThat(corps.get("rubriques").findValuesAsString("libelle")).contains(libelle);
    }

    @Alors("l'historique rendu contient le changement {string} par l'inscription")
    public void historiqueRendu(String changement) throws Exception {
        JsonNode lignes = corps().get("page").get("elements");
        List<String> changements = new ArrayList<>();
        lignes.forEach(ligne -> ligne.get("changements").forEach(texte -> changements.add(texte.asString())));
        assertThat(changements).contains(changement);
        assertThat(lignes.findValuesAsString("auteur")).contains("agent.inscription");
    }

    @Alors("le journal de l'établissement porte l'acte {string} pour l'usager")
    public void journal(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and usager_id = ?", Long.class, ici.code(), acte, usager)).isPositive();
    }

    private void lire(String vue, UUID qui, String filtres, String roles) throws Exception {
        executer(comme(get(DOSSIER.formatted(qui, vue) + filtres), intervenante(), roles));
    }

    private String intervenante() {
        return "inf-" + ici.code().toLowerCase();
    }

    private String typeDIntervention(String code) throws Exception {
        MockHttpServletResponse lue = mvc.perform(comme(get("/api/referentiels/type-d-intervention"),
                "admin-" + ici.code().toLowerCase(), "ROLE_TS_ADMINISTRATION")).andReturn().getResponse();
        for (JsonNode valeur : JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("Type d'intervention absent : " + code);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", roles).contentType(MediaType.APPLICATION_JSON);
    }
}
