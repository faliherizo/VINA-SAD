package ca.vinaitsolution.telesoin.bdd.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée du cycle des gabarits de note » (US-615, CE-01 à CE-12), dans l'application
 * démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres}.
 */
public class EtapesDesPointsDEntreeDuCycleDesGabaritsDeNote {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";
    private static final String PILOTAGE = "ROLE_TS_PILOTAGE";
    private static final String TEXTE = "Constat :\nSuite :";
    private static final String GABARITS = "/api/interventions/gabarits/";

    private final MockMvc mvc;
    private final DepotUsagers usagers;
    private final DepotEpisodesSuivi episodes;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String infirmiere;
    private String pilote;
    private UUID usager;
    private String brouillon;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDuCycleDesGabaritsDeNote(MockMvc mvc, DepotUsagers usagers,
                                                          DepotEpisodesSuivi episodes, CatalogueDesModules catalogue,
                                                          DepotModulesDuTenant modules,
                                                          DepotEtablissements registre) {
        this.mvc = mvc;
        this.usagers = usagers;
        this.episodes = episodes;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf dont le pilotage administre les gabarits de notes d'une infirmière qui suit un usager")
    public void etablissement() {
        ici = etablissements.nouveau();
        infirmiere = "inf-" + ici.code().toLowerCase();
        pilote = "pilote-" + ici.code().toLowerCase();
        IdentifiantUsager identifiant = new IdentifiantUsager(UUID.randomUUID());
        usagers.enregistrer(Usager.reconstituer(identifiant, ici, new Usager.Identite(
                new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean", LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "adm", Instant.now()));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(identifiant, ici, "MPOC-STD", 1, null),
                Instant.now().minus(Duration.ofDays(10)), "pilote.bdd"));
        usager = identifiant.valeur();
    }

    @Quand("le pilotage essaie le gabarit {string} ciblé sur le contexte {string}, en situation {string}")
    public void essayer(String code, String contexte, String situation) throws Exception {
        Map<String, Object> demande = Map.of("gabarit", gabarit("Visite", Map.of("contextes", List.of(contexte))),
                "situation", Map.of("contexte", situation));
        executer(comme(post(GABARITS + code + "/essai"), pilote, PILOTAGE).content(JSON.writeValueAsString(demande)));
    }

    @Quand("le pilotage essaie le gabarit {string} sans libellé")
    public void essayerSansLibelle(String code) throws Exception {
        executer(comme(post(GABARITS + code + "/essai"), pilote, PILOTAGE)
                .content(JSON.writeValueAsString(Map.of("gabarit", gabarit("", Map.of())))));
    }

    @Quand("l'infirmière essaie le gabarit {string}")
    public void infirmiereEssaie(String code) throws Exception {
        executer(comme(post(GABARITS + code + "/essai"), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("gabarit", gabarit("Visite", Map.of())))));
    }

    @Etantdonné("le gabarit {string} publié par le pilotage")
    public void publier(String code) throws Exception {
        executer(comme(put(GABARITS + code), pilote, PILOTAGE)
                .content(JSON.writeValueAsString(gabarit("Visite", Map.of()))));
        statut(200);
    }

    @Etantdonné("le pilotage retire la version {int} de {string}, motif {string}")
    public void retirer(int version, String code, String motif) throws Exception {
        retirerComme(pilote, ici, version, code, Map.of("motif", motif));
    }

    @Quand("le pilotage retire la version {int} de {string} sans motif")
    public void retirerSansMotif(int version, String code) throws Exception {
        retirerComme(pilote, ici, version, code, Map.of());
    }

    @Quand("le pilotage retire la version {int} de {string} à compter d'hier, motif {string}")
    public void retirerHier(int version, String code, String motif) throws Exception {
        retirerComme(pilote, ici, version, code, Map.of("motif", motif,
                "effectifA", Instant.now().minus(Duration.ofDays(1)).toString()));
    }

    @Quand("l'infirmière retire la version {int} de {string}")
    public void infirmiereRetire(int version, String code) throws Exception {
        retirerComme(infirmiere, ici, version, code, Map.of("motif", "Motif"));
    }

    @Quand("le pilotage d'un autre établissement retire la version {int} de {string}")
    public void autreEtablissement(int version, String code) throws Exception {
        IdentifiantEtablissement ailleurs = etablissements.nouveau();
        retirerComme("pilote-" + ailleurs.code().toLowerCase(), ailleurs, version, code, Map.of("motif", "Motif"));
    }

    @Quand("le pilotage lit les versions de {string}")
    public void versions(String code) throws Exception {
        executer(comme(get(GABARITS + code + "/versions"), pilote, PILOTAGE));
    }

    @Etantdonné("l'infirmière a ouvert un brouillon depuis {string}")
    public void ouvrir(String code) throws Exception {
        ouvrirDepuis(code);
        statut(201);
        brouillon = corps().get("identifiant").asString();
    }

    @Quand("l'infirmière relit son brouillon")
    public void relire() throws Exception {
        executer(comme(get(brouillons() + "/" + brouillon), infirmiere, INTERVENANT));
    }

    @Alors("le cycle répond {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(contenu()).isEqualTo(attendu);
    }

    @Alors("la réponse du cycle nomme {string}")
    public void nomme(String extrait) {
        assertThat(contenu()).contains(extrait);
    }

    @Alors("l'essai rend la version {int}, proposée, avec le texte du gabarit")
    public void essaiPropose(int version) throws Exception {
        JsonNode essai = corps();
        assertThat(essai.get("version").asInt()).isEqualTo(version);
        assertThat(essai.get("propose").asBoolean()).isTrue();
        assertThat(essai.get("motifs")).isEmpty();
        assertThat(essai.get("texte").asString()).isEqualTo(TEXTE);
    }

    @Alors("le pilotage ne lit aucun gabarit")
    public void aucunGabarit() throws Exception {
        executer(comme(get("/api/interventions/gabarits"), pilote, PILOTAGE));
        statut(200);
        assertThat(corps()).isEmpty();
    }

    @Alors("le retrait relu porte le motif {string}")
    public void motif(String motif) throws Exception {
        assertThat(corps().get("motif").asString()).isEqualTo(motif);
        assertThat(corps().get("auteur").asString()).isEqualTo(pilote);
    }

    @Alors("la liste du pilotage dit {string} dans l'état {string}, motif {string}")
    public void liste(String code, String etat, String motif) throws Exception {
        executer(comme(get("/api/interventions/gabarits"), pilote, PILOTAGE));
        statut(200);
        JsonNode gabarit = corps().get(0);
        assertThat(gabarit.get("code").asString()).isEqualTo(code);
        assertThat(gabarit.get("etat").asString()).isEqualTo(etat);
        assertThat(gabarit.get("retrait").get("motif").asString()).isEqualTo(motif);
    }

    @Alors("l'infirmière ne se voit proposer aucun gabarit")
    public void aucunPropose() throws Exception {
        assertThat(proposes()).isEmpty();
    }

    @Alors("l'infirmière se voit proposer {string}")
    public void propose(String code) throws Exception {
        assertThat(proposes()).containsExactly(code);
    }

    @Alors("l'ouverture par l'infirmière d'un brouillon depuis {string} répond {int}")
    public void ouvertureRefusee(String code, int attendu) throws Exception {
        ouvrirDepuis(code);
        statut(attendu);
    }

    @Alors("les versions lues sont {string}")
    public void versionsLues(String attendues) throws Exception {
        List<String> lues = new ArrayList<>();
        for (JsonNode version : corps()) {
            lues.add(version.get("version").asInt() + ":" + version.get("etat").asString());
        }
        assertThat(String.join(",", lues)).isEqualTo(attendues);
        assertThat(corps().get(1).get("retrait").get("motif").asString()).isNotBlank();
    }

    @Alors("le brouillon relu cite {string} en version {int} avec le texte du gabarit")
    public void brouillonCite(String code, int version) throws Exception {
        JsonNode lu = corps();
        assertThat(lu.get("gabarit").asString()).isEqualTo(code);
        assertThat(lu.get("gabaritVersion").asInt()).isEqualTo(version);
        assertThat(lu.get("texte").asString()).isEqualTo(TEXTE);
    }

    private List<String> proposes() throws Exception {
        executer(comme(get("/api/interventions/usagers/" + usager + "/gabarits"), infirmiere, INTERVENANT));
        statut(200);
        return corps().findValuesAsString("code");
    }

    private void ouvrirDepuis(String code) throws Exception {
        executer(comme(post(brouillons()), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("gabarit", code))));
    }

    private void retirerComme(String qui, IdentifiantEtablissement ou, int version, String code,
                              Map<String, String> demande) throws Exception {
        executer(post(GABARITS + code + "/versions/" + version + "/retrait")
                .header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ou.code())
                .header("X-Telesoin-Roles", qui.equals(infirmiere) ? INTERVENANT : PILOTAGE)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(demande)));
    }

    private static Map<String, Object> gabarit(String libelle, Map<String, List<String>> applicabilite) {
        Map<String, Object> demande = new HashMap<>(Map.of("libelle", libelle, "texte", TEXTE, "actif", true));
        demande.put("applicabilite", applicabilite);
        return demande;
    }

    private String brouillons() {
        return "/api/interventions/usagers/" + usager + "/brouillons";
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(contenu());
    }

    private String contenu() {
        try {
            return reponse.getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", roles).contentType(MediaType.APPLICATION_JSON);
    }
}
