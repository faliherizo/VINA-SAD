package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée des notes de version » (lot TI 16, CE-01 à CE-16), dans l'application
 * démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres}.
 *
 * <p>Les notes de version sont communes à la plateforme : chaque scénario prend un numéro de version
 * unique, et ses dates partent du jour de la plateforme (America/Toronto).
 */
public class EtapesDesPointsDEntreeDesNotesDeVersion {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ADRESSE = "/api/exploitation/notes-de-version";

    private final MockMvc mvc;
    private final EtablissementsDEssai etablissements;
    private final LocalDate aujourdHui = LocalDate.now(ZoneId.of("America/Toronto"));
    private final String numero = "bdd-" + UUID.randomUUID().toString().substring(0, 8);
    private IdentifiantEtablissement ici;
    private String note;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesNotesDeVersion(MockMvc mvc, CatalogueDesModules catalogue,
                                                   DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf pour les notes de version")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
    }

    @Etantdonné("un brouillon de note de version rédigé par l'exploitation")
    public void brouillon() throws Exception {
        redigerDansSeptJours();
        assertThat(reponse.getStatus()).as(texte()).isEqualTo(201);
        note = corps().get("identifiant").asString();
    }

    @Etantdonné("une note de version publiée par l'exploitation")
    public void publiee() throws Exception {
        brouillon();
        publier();
        assertThat(reponse.getStatus()).as(texte()).isEqualTo(200);
    }

    @Quand("l'exploitation rédige une note de version qui prend effet dans {int} jours")
    public void rediger(int jours) throws Exception {
        executer(en(post(ADRESSE), "ROLE_TS_SUPER_ADMIN").content(corpsDeNote("Mise à jour", aujourdHui,
                aujourdHui.plusDays(jours), elements())));
    }

    @Quand("l'exploitation rédige une note de version sans titre")
    public void sansTitre() throws Exception {
        executer(en(post(ADRESSE), "ROLE_TS_SUPER_ADMIN").content(corpsDeNote("", aujourdHui,
                aujourdHui.plusDays(7), elements())));
    }

    @Quand("l'administration de l'établissement rédige une note de version")
    public void redigerSansDroit() throws Exception {
        executer(en(post(ADRESSE), "ROLE_TS_ADMINISTRATION").content(corpsDeNote("Mise à jour", aujourdHui,
                aujourdHui.plusDays(7), elements())));
    }

    @Quand("l'exploitation rédige une note de version qui paraît le jour de son effet")
    public void parutionLeJourMeme() throws Exception {
        executer(en(post(ADRESSE), "ROLE_TS_SUPER_ADMIN").content(corpsDeNote("Mise à jour", aujourdHui.plusDays(7),
                aujourdHui.plusDays(7), elements())));
    }

    @Quand("l'exploitation liste les notes de version")
    public void lister() throws Exception {
        executer(en(get(ADRESSE), "ROLE_TS_SUPER_ADMIN"));
    }

    @Quand("une intervenante liste les notes de version")
    public void listerSansDroit() throws Exception {
        executer(en(get(ADRESSE), "ROLE_TS_INTERVENANT"));
    }

    @Quand("l'exploitation retitre la note {string}")
    public void retitrer(String titre) throws Exception {
        executer(en(put(ADRESSE + "/" + note), "ROLE_TS_SUPER_ADMIN").content(corpsDeNote(titre, aujourdHui,
                aujourdHui.plusDays(7), elements())));
    }

    @Quand("l'exploitation retitre une note inconnue")
    public void retitrerInconnue() throws Exception {
        note = UUID.randomUUID().toString();
        retitrer("Inconnue");
    }

    @Quand("l'exploitation modifie la note sans liste d'éléments")
    public void sansElements() throws Exception {
        executer(en(put(ADRESSE + "/" + note), "ROLE_TS_SUPER_ADMIN").content(corpsDeNote("Mise à jour", aujourdHui,
                aujourdHui.plusDays(7), null)));
    }

    @Quand("l'administration de l'établissement retitre la note")
    public void retitrerSansDroit() throws Exception {
        executer(en(put(ADRESSE + "/" + note), "ROLE_TS_ADMINISTRATION").content(corpsDeNote("Autre", aujourdHui,
                aujourdHui.plusDays(7), elements())));
    }

    @Quand("l'exploitation publie la note de version")
    public void publier() throws Exception {
        executer(en(post(ADRESSE + "/" + note + "/publication"), "ROLE_TS_SUPER_ADMIN"));
    }

    @Quand("l'exploitation publie une note de version inconnue")
    public void publierInconnue() throws Exception {
        note = UUID.randomUUID().toString();
        publier();
    }

    @Quand("l'administration de l'établissement publie la note de version")
    public void publierSansDroit() throws Exception {
        executer(en(post(ADRESSE + "/" + note + "/publication"), "ROLE_TS_ADMINISTRATION"));
    }

    @Quand("un usager lit ses nouveautés")
    public void lireLesNouveautes() throws Exception {
        executer(en(get("/api/nouveautes"), "ROLE_TS_USAGER"));
    }

    @Alors("l'adresse répond {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(texte()).isEqualTo(attendu);
    }

    @Alors("la note rendue est {string} avec {int} éléments")
    public void noteRendue(String etat, int elements) throws Exception {
        JsonNode rendue = corps();
        assertThat(rendue.get("etat").asString()).isEqualTo(etat);
        assertThat(rendue.get("numeroDeVersion").asString()).isEqualTo(numero);
        assertThat(rendue.get("elements")).hasSize(elements);
    }

    @Alors("la note rendue a pour titre {string}")
    public void titre(String titre) throws Exception {
        assertThat(corps().get("titre").asString()).isEqualTo(titre);
    }

    @Alors("la liste des notes de version contient le brouillon")
    public void listeContient() throws Exception {
        assertThat(StreamSupport.stream(corps().spliterator(), false)
                .filter(lue -> lue.get("identifiant").asString().equals(note)))
                .singleElement().satisfies(lue -> assertThat(lue.get("etat").asString()).isEqualTo("BROUILLON"));
    }

    @Alors("un usager lit la note dans ses nouveautés, à venir, avec ses {int} éléments")
    public void lueDansLesNouveautes(int elements) throws Exception {
        lireLesNouveautes();
        statut(200);
        JsonNode lue = annonce().orElseThrow();
        assertThat(lue.get("enVigueur").asBoolean()).isFalse();
        assertThat(lue.get("dateDEffet").asString()).isEqualTo(aujourdHui.plusDays(7).toString());
        assertThat(lue.get("elements")).hasSize(elements);
        assertThat(lue.get("elements").get(1).get("rubrique").asString()).isEqualTo("ACTION_ATTENDUE");
        assertThat(lue.get("elements").get(1).get("publicVise").asString()).isEqualTo("ADMINISTRATEURS");
    }

    @Alors("le brouillon n'est pas dans les nouveautés")
    public void brouillonAbsent() throws Exception {
        assertThat(annonce()).isEmpty();
    }

    private java.util.Optional<JsonNode> annonce() throws Exception {
        return StreamSupport.stream(corps().get("notesDeVersion").spliterator(), false)
                .filter(lue -> lue.get("numeroDeVersion").asString().equals(numero)).findFirst();
    }

    private void redigerDansSeptJours() throws Exception {
        rediger(7);
    }

    private static List<Map<String, String>> elements() {
        return List.of(Map.of("rubrique", "NOUVEAUTE", "publicVise", "UTILISATEURS",
                        "texte", "Export des données en JSON Lines"),
                Map.of("rubrique", "ACTION_ATTENDUE", "publicVise", "ADMINISTRATEURS",
                        "texte", "Relire le dictionnaire de données"));
    }

    private String corpsDeNote(String titre, LocalDate parution, LocalDate effet, List<Map<String, String>> elements)
            throws Exception {
        Map<String, Object> corps = new HashMap<>(Map.of("numeroDeVersion", numero, "titre", titre,
                "publicationPrevueLe", parution.toString(), "dateDEffet", effet.toString()));
        corps.put("elements", elements);
        return JSON.writeValueAsString(corps);
    }

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private String texte() {
        try {
            return reponse.getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException illisible) {
            return "";
        }
    }
}
