package ca.vinaitsolution.telesoin.bdd.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
 * Étapes de « Points d'entrée des brouillons de notes et des gabarits ciblés » (US-421, lot D4, CE-01 à
 * CE-16), dans l'application démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil
 * {@code test-postgres}.
 */
public class EtapesDesPointsDEntreeDesNotesProgressives {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";
    private static final String PILOTAGE = "ROLE_TS_PILOTAGE";
    private static final String TEXTE_DU_GABARIT = "Constat :\nSuite :";

    private final MockMvc mvc;
    private final DepotUsagers usagers;
    private final DepotEpisodesSuivi episodes;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String infirmiere;
    private String travailleuseSociale;
    private UUID usager;
    private String brouillon;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesNotesProgressives(MockMvc mvc, DepotUsagers usagers, DepotEpisodesSuivi episodes,
                                                      CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                      DepotEtablissements registre) {
        this.mvc = mvc;
        this.usagers = usagers;
        this.episodes = episodes;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf avec une infirmière, une travailleuse sociale et un usager suivi")
    public void etablissement() {
        ici = etablissements.nouveau();
        infirmiere = "inf-" + ici.code().toLowerCase();
        travailleuseSociale = "ts-" + ici.code().toLowerCase();
        IdentifiantUsager identifiant = new IdentifiantUsager(UUID.randomUUID());
        usagers.enregistrer(Usager.reconstituer(identifiant, ici, new Usager.Identite(
                new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean", LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "adm", Instant.now()));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(identifiant, ici, "MPOC-STD", 1, null),
                Instant.now().minus(Duration.ofDays(10)), "pilote.bdd"));
        usager = identifiant.valeur();
    }

    @Quand("l'infirmière ouvre un brouillon de note")
    public void ouvrir() throws Exception {
        executer(comme(post(brouillons()), infirmiere, INTERVENANT).content("{}"));
        if (reponse.getStatus() == 201) {
            brouillon = corps().get("identifiant").asString();
        }
    }

    @Etantdonné("un brouillon ouvert par l'infirmière")
    public void brouillonOuvert() throws Exception {
        ouvrir();
        statut(201);
    }

    @Quand("le pilotage ouvre un brouillon de note")
    public void piloteOuvre() throws Exception {
        executer(comme(post(brouillons()), "pilote-" + ici.code().toLowerCase(), PILOTAGE).content("{}"));
    }

    @Quand("l'infirmière enregistre le texte {string}")
    public void enregistrer(String texte) throws Exception {
        executer(comme(put(brouillons() + "/" + brouillon), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("texte", texte))));
    }

    @Quand("l'infirmière enregistre un texte de {int} caractères")
    public void texteTropLong(int longueur) throws Exception {
        enregistrer("x".repeat(longueur));
    }

    @Etantdonné("l'infirmière complète le brouillon {string} de type {string}, {int} minutes")
    public void completer(String texte, String type, int minutes) throws Exception {
        executer(comme(put(brouillons() + "/" + brouillon), infirmiere, INTERVENANT).content(JSON.writeValueAsString(
                Map.of("texte", texte, "type", valeur("type-d-intervention", type), "dureeMinutes", minutes))));
        statut(200);
    }

    @Quand("l'infirmière liste ses brouillons")
    public void lister() throws Exception {
        executer(comme(get(brouillons()), infirmiere, INTERVENANT));
    }

    @Quand("la travailleuse sociale lit le brouillon")
    public void travailleuseLit() throws Exception {
        executer(comme(get(brouillons() + "/" + brouillon), travailleuseSociale, INTERVENANT));
    }

    @Quand("l'infirmière inscrit le brouillon")
    public void inscrire() throws Exception {
        executer(comme(post(brouillons() + "/" + brouillon + "/inscription"), infirmiere, INTERVENANT));
    }

    @Quand("l'infirmière supprime le brouillon")
    public void supprimer() throws Exception {
        executer(comme(delete(brouillons() + "/" + brouillon), infirmiere, INTERVENANT));
    }

    @Alors("le brouillon relu est {string}")
    public void statutDuBrouillon(String statut) throws Exception {
        assertThat(corps().get("statut").asString()).isEqualTo(statut);
    }

    @Alors("le brouillon relu porte le texte {string}")
    public void texte(String texte) throws Exception {
        assertThat(corps().get("texte").asString()).isEqualTo(texte.replace("\\n", "\n"));
    }

    @Alors("la liste compte {int} brouillon")
    public void compte(int nombre) throws Exception {
        assertThat(corps()).hasSize(nombre);
    }

    @Alors("la réponse nomme {string}")
    public void nomme(String extrait) {
        assertThat(contenu()).contains(extrait);
    }

    @Alors("la note {string} figure au dossier")
    public void noteAuDossier(String texte) throws Exception {
        executer(comme(get("/api/interventions/usagers/" + usager), infirmiere, INTERVENANT));
        statut(200);
        assertThat(corps().get("elements").findValuesAsString("resume")).containsExactly(texte);
    }

    @Alors("l'infirmière n'a plus de brouillon")
    public void plusDeBrouillon() throws Exception {
        lister();
        statut(200);
        assertThat(corps()).isEmpty();
    }

    @Quand("le pilotage définit le gabarit {string} universel")
    public void definirUniversel(String code) throws Exception {
        definir(code, PILOTAGE, gabarit("Gabarit " + code, Map.of()));
    }

    @Quand("l'infirmière définit le gabarit {string}")
    public void infirmiereDefinit(String code) throws Exception {
        executer(comme(put("/api/interventions/gabarits/" + code), infirmiere, INTERVENANT)
                .content(gabarit("Gabarit", Map.of())));
    }

    @Quand("le pilotage définit le gabarit {string} ciblé sur la profession {string}")
    public void definirCibleProfession(String code, String profession) throws Exception {
        definir(code, PILOTAGE, gabarit("Gabarit", Map.of("professions", List.of(profession))));
    }

    @Quand("le pilotage définit le gabarit {string} sans libellé")
    public void sansLibelle(String code) throws Exception {
        definir(code, PILOTAGE, gabarit("", Map.of()));
    }

    @Etantdonné("le gabarit {string} universel et le gabarit {string} ciblé sur le contexte {string}")
    public void deuxGabarits(String universel, String cible, String contexte) throws Exception {
        definirUniversel(universel);
        statut(200);
        definir(cible, PILOTAGE, gabarit("Gabarit " + cible, Map.of("contextes", List.of(contexte))));
        statut(200);
    }

    @Quand("l'infirmière demande les gabarits proposés")
    public void proposes() throws Exception {
        executer(comme(get("/api/interventions/usagers/" + usager + "/gabarits"), infirmiere, INTERVENANT));
        statut(200);
    }

    @Quand("l'infirmière demande les gabarits proposés en contexte {string}")
    public void proposesEnContexte(String contexte) throws Exception {
        executer(comme(get("/api/interventions/usagers/" + usager + "/gabarits").param("contexte", contexte),
                infirmiere, INTERVENANT));
        statut(200);
    }

    @Quand("l'infirmière ouvre un brouillon depuis {string} en contexte {string}")
    public void ouvrirDepuis(String gabarit, String contexte) throws Exception {
        executer(comme(post(brouillons()), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("gabarit", gabarit, "contexte", contexte))));
    }

    @Quand("le pilotage liste les gabarits")
    public void piloteListe() throws Exception {
        executer(comme(get("/api/interventions/gabarits"), "pilote-" + ici.code().toLowerCase(), PILOTAGE));
    }

    @Alors("les gabarits proposés sont {string}")
    public void gabaritsProposes(String codes) throws Exception {
        assertThat(corps().findValuesAsString("code")).containsExactlyInAnyOrder(codes.split(","));
    }

    @Alors("les gabarits listés comprennent {string}")
    public void gabaritsListes(String code) throws Exception {
        assertThat(corps().findValuesAsString("code")).contains(code);
    }

    @Alors("le gabarit relu est en version {int}")
    public void version(int version) throws Exception {
        assertThat(corps().get("version").asInt()).isEqualTo(version);
    }

    @Alors("la rédaction répond {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(contenu()).isEqualTo(attendu);
    }

    private void definir(String code, String role, String corps) throws Exception {
        executer(comme(put("/api/interventions/gabarits/" + code), "pilote-" + ici.code().toLowerCase(), role)
                .content(corps));
    }

    private static String gabarit(String libelle, Map<String, List<String>> applicabilite) throws Exception {
        Map<String, Object> demande = new HashMap<>(Map.of("libelle", libelle, "texte", TEXTE_DU_GABARIT,
                "actif", true));
        demande.put("applicabilite", applicabilite);
        return JSON.writeValueAsString(demande);
    }

    private String brouillons() {
        return "/api/interventions/usagers/" + usager + "/brouillons";
    }

    private String valeur(String referentiel, String code) throws Exception {
        MockHttpServletResponse lue = mvc.perform(comme(get("/api/referentiels/" + referentiel),
                "admin-" + ici.code().toLowerCase(), "ROLE_TS_ADMINISTRATION")).andReturn().getResponse();
        List<String> trouves = new ArrayList<>();
        for (JsonNode valeur : JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8))) {
            if (valeur.get("code").asString().equals(code)) {
                trouves.add(valeur.get("id").asString());
            }
        }
        assertThat(trouves).as("valeur %s de %s", code, referentiel).hasSize(1);
        return trouves.getFirst();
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
