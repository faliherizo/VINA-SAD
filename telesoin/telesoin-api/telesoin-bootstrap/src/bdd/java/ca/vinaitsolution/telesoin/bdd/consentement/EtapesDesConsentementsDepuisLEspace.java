package ca.vinaitsolution.telesoin.bdd.consentement;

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
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Étapes de « L'usager consigne et révoque lui-même ses consentements » (US-472, CE-01 à CE-07). */
public class EtapesDesConsentementsDepuisLEspace {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID usager;
    private JsonNode finalites;
    private MockHttpServletResponse reponse;

    public EtapesDesConsentementsDepuisLEspace(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                              DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un usager inscrit dans un établissement neuf")
    public void usagerInscrit() {
        ici = etablissements.nouveau();
        usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                        + "creee_par) values (?, ?, ?, 'Gagnon', 'Lise', ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')",
                usager, ici.code(), nam(), Date.valueOf(LocalDate.of(1944, 2, 3)), Timestamp.from(Instant.now()));
    }

    @Quand("l'usager lit ses consentements")
    public void lire() throws Exception {
        executer(enTantQue(get(chemin()), usager.toString(), "ROLE_TS_USAGER"));
        if (reponse.getStatus() == 200) {
            finalites = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
        }
    }

    @Quand("l'usager déclare {string} pour la finalité {string}")
    public void declarer(String nature, String traitement) throws Exception {
        declarerEnTantQue(usager.toString(), nature, finalite(traitement));
    }

    @Quand("un autre usager déclare {string} pour la finalité {string}")
    public void autreDeclare(String nature, String traitement) throws Exception {
        lire();
        declarerEnTantQue(UUID.randomUUID().toString(), nature, finalite(traitement));
    }

    @Quand("l'usager déclare {string} sans finalité")
    public void sansFinalite(String nature) throws Exception {
        declarerEnTantQue(usager.toString(), nature, null);
    }

    @Quand("une intervenante lit les consentements de l'usager par sa voie")
    public void intervenante() throws Exception {
        executer(enTantQue(get(chemin()), "essai.intervenante", "ROLE_TS_INTERVENANT"));
    }

    @Alors("l'espace répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la finalité {string} est {string}")
    public void etat(String traitement, String etat) {
        assertThat(vue(traitement).get("etat").asString()).isEqualTo(etat);
    }

    @Alors("la dernière déclaration est de l'usager, par le moyen {string}")
    public void derniere(String moyen) {
        JsonNode derniere = vue("RECHERCHE").get("historique").get(0);
        assertThat(derniere.get("recueilliPar").asString()).isEqualTo(usager.toString());
        assertThat(derniere.get("moyen").asString()).isEqualTo(moyen);
        assertThat(derniere.get("versionDuTexte").asString()).isNotBlank();
    }

    @Alors("le journal compte {int} déclarations de l'usager sur lui-même")
    public void journal(int nombre) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and auteur = ? "
                + "and usager_id = ? and acte = 'DECLARER_CONSENTEMENT_A_UNE_FINALITE' and reussi", Long.class,
                ici.code(), usager.toString(), usager)).isEqualTo(nombre);
    }

    private void declarerEnTantQue(String qui, String nature, String finalite) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("nature", nature);
        corps.put("finalite", finalite);
        executer(enTantQue(post(chemin()), qui, "ROLE_TS_USAGER").content(JSON.writeValueAsString(corps)));
    }

    private JsonNode vue(String traitement) {
        return StreamSupport.stream(finalites.spliterator(), false)
                .filter(finalite -> traitement.equals(finalite.path("traitement").asString())).findFirst().orElseThrow();
    }

    private String finalite(String traitement) throws Exception {
        if (finalites == null) {
            lire();
        }
        return vue(traitement).get("identifiant").asString();
    }

    private String chemin() {
        return "/api/registre-usagers/" + usager + "/mes-consentements";
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder enTantQue(MockHttpServletRequestBuilder requete, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private static String nam() {
        String debut = "GAGL%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(40, 50),
                ThreadLocalRandom.current().nextInt(51, 63), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
