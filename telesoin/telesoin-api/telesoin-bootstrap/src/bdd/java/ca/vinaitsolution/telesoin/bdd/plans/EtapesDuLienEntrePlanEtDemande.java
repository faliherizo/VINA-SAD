package ca.vinaitsolution.telesoin.bdd.plans;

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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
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
 * Étapes de « Le plan d'intervention lié à sa demande de services » (US-493, CE-01 à CE-07, ADR-0124).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres} : la chaîne de sécurité, les
 * permissions, la sécurité au niveau des lignes et le cloisonnement sont ceux de l'application.
 */
public class EtapesDuLienEntrePlanEtDemande {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private final Map<String, String> usagers = new HashMap<>();
    private final Map<String, String> demandes = new HashMap<>();
    private String plan;
    private MockHttpServletResponse reponse;

    public EtapesDuLienEntrePlanEtDemande(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                          DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Louise et Rita ont chacune une demande de services")
    public void etablissementNeuf() throws Exception {
        ici = etablissements.nouveau();
        UUID equipe = equipe(ici);
        usagers.put("Louise", inscrire(ici, "Tremblay", "Louise"));
        usagers.put("Rita", inscrire(ici, "Morin", "Rita"));
        demandes.put("Louise", recevoir(ici, usagers.get("Louise"), equipe, "Soins de plaie"));
        demandes.put("Rita", recevoir(ici, usagers.get("Rita"), equipe, "Aide à domicile"));
    }

    @Etantdonné("une demande de services reçue dans un autre établissement")
    public void demandeAilleurs() throws Exception {
        IdentifiantEtablissement ailleurs = etablissements.nouveau();
        demandes.put("l'autre établissement", recevoir(ailleurs, inscrire(ailleurs, "Lavoie", "Jeanne"),
                equipe(ailleurs), "Soins de plaie"));
    }

    @Quand("l'intervenante demande les demandes d'où un plan de Louise peut découler")
    public void demandesPossibles() throws Exception {
        executer(intervenante(get(possibles(usagers.get("Louise"))), ici));
    }

    @Quand("un usager demande les demandes d'où un plan de Louise peut découler")
    public void demandesPossiblesParUnUsager() throws Exception {
        executer(comme(get(possibles(usagers.get("Louise"))), ici, usagers.get("Louise"), "ROLE_TS_USAGER"));
    }

    @Quand("l'intervenante demande les demandes d'origine possibles d'un usager inconnu")
    public void demandesPossiblesDUnInconnu() throws Exception {
        executer(intervenante(get(possibles(UUID.randomUUID().toString())), ici));
    }

    @Quand("l'intervenante demande les demandes d'origine possibles de {string}")
    public void demandesPossiblesMalFormees(String usager) throws Exception {
        executer(intervenante(get(possibles(usager)), ici));
    }

    @Quand("l'intervenante ouvre un plan de Louise sur la demande de {word}")
    public void ouvrirSurLaDemandeDe(String qui) throws Exception {
        ouvrir(demandes.get(qui));
    }

    @Quand("l'intervenante ouvre un plan de Louise sur la demande de l'autre établissement")
    public void ouvrirSurLaDemandeDAilleurs() throws Exception {
        ouvrir(demandes.get("l'autre établissement"));
    }

    @Alors("le lien répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("une seule demande est proposée : « {}, à l'état « {word} »")
    public void seuleDemandeProposee(String libelle, String etat) throws Exception {
        JsonNode proposees = corps();
        assertThat(proposees).hasSize(1);
        assertThat(proposees.get(0).get("identifiant").asString()).isEqualTo(demandes.get("Louise"));
        assertThat(proposees.get(0).get("libelle").asString() + " »").isEqualTo(libelle);
        assertThat(proposees.get(0).get("etat").asString()).isEqualTo(etat);
    }

    @Alors("le plan relu nomme sa demande « {}")
    public void planNommeSaDemande(String libelle) throws Exception {
        JsonNode demande = lire(intervenante(get("/api/plans-d-intervention/usagers/" + usagers.get("Louise") + "/"
                + plan), ici)).get("demandeDeService");
        assertThat(demande.get("identifiant").asString()).isEqualTo(demandes.get("Louise"));
        assertThat(demande.get("lisible").asBoolean()).isTrue();
        assertThat(demande.get("libelle").asString() + " »").isEqualTo(libelle);
    }

    @Alors("la demande relue nomme le plan « {}")
    public void demandeNommeLePlan(String titre) throws Exception {
        JsonNode plans = lire(intervenante(get("/api/demandes/" + demandes.get("Louise")), ici)).get("plans");
        assertThat(plans).hasSize(1);
        assertThat(plans.get(0).get("identifiant").asString()).isEqualTo(plan);
        assertThat(plans.get(0).get("usager").asString()).isEqualTo(usagers.get("Louise"));
        assertThat(plans.get(0).get("titre").asString() + " »").isEqualTo(titre);
    }

    @Alors("le refus dit « {}")
    public void refus(String extrait) throws Exception {
        assertThat(corps().get("detail").asString()).contains(extrait.substring(0, extrait.length() - 2));
    }

    @Alors("Louise n'a aucun plan")
    public void aucunPlan() throws Exception {
        assertThat(lire(intervenante(get("/api/plans-d-intervention/usagers/" + usagers.get("Louise")), ici)))
                .isEmpty();
    }

    private void ouvrir(String demande) throws Exception {
        executer(intervenante(post("/api/plans-d-intervention/usagers/" + usagers.get("Louise")), ici).content(
                JSON.writeValueAsString(Map.of("type", valeur("type-de-plan", "PI"), "titre", "PI de Louise",
                        "demandeDeService", demande, "contenu", Map.of("enVigueurLe", LocalDate.now().toString(),
                                "elements", List.of(Map.of("problematique", "Plaie au talon", "objectif",
                                        "Cicatrisation", "moyens", "Pansement aux deux jours", "etat",
                                        "ACTIF")))))));
        if (reponse.getStatus() == 201) {
            plan = corps().get("identifiant").asString();
        }
    }

    private static String possibles(String usager) {
        return "/api/plans-d-intervention/usagers/" + usager + "/demandes-possibles";
    }

    private UUID equipe(IdentifiantEtablissement etablissement) {
        UUID identifiant = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", identifiant, etablissement.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", identifiant,
                INTERVENANTE);
        return identifiant;
    }

    private String inscrire(IdentifiantEtablissement etablissement, String nom, String prenom) throws Exception {
        return lire(comme(post("/api/registre-usagers"), etablissement, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", nom, "prenom", prenom,
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString();
    }

    private String recevoir(IdentifiantEtablissement etablissement, String usager, UUID equipe, String objet)
            throws Exception {
        Map<String, Object> commande = Map.of("usager", usager,
                "service", valeur(etablissement, "service-offert", "SOINS_INFIRMIERS"),
                "provenance", valeur(etablissement, "provenance-de-demande", "CENTRE_HOSPITALIER"),
                "priorite", valeur(etablissement, "priorite-de-demande", "REGULIERE"), "objet", objet,
                "equipe", equipe.toString(), "recueA", Instant.now().minus(Duration.ofDays(1)).toString());
        return lire(comme(post("/api/demandes"), etablissement, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(commande))).get("identifiant").asString();
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse lue = mvc.perform(requete).andReturn().getResponse();
        assertThat(lue.getStatus()).as("lecture préparatoire").isBetween(200, 299);
        return JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8));
    }

    private String valeur(String type, String code) throws Exception {
        return valeur(ici, type, code);
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        for (JsonNode valeur : lire(intervenante(get("/api/referentiels/" + type), etablissement))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private static MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete,
                                                              IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, INTERVENANTE, INTERVENANT);
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    /** Un NAM valide et propre au scénario : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "BDDP%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
