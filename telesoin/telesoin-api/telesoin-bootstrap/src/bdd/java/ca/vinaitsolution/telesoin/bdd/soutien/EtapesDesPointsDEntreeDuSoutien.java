package ca.vinaitsolution.telesoin.bdd.soutien;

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
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de l'accès de soutien » (lot TI 12, CE-01 à CE-36), dans l'application
 * démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres}.
 */
public class EtapesDesPointsDEntreeDuSoutien {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String SOUTIEN = "soutien.bdd";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String acces;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDuSoutien(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                           DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf pour le soutien")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
    }

    @Etantdonné("le soutien a demandé {int} heures de {string}")
    public void aDemande(int heures, String portee) throws Exception {
        demande(heures, portee);
        statut(201);
    }

    @Etantdonné("un accès de soutien en cours de portée {string}")
    public void enCours(String portee) throws Exception {
        aDemande(4, portee);
        approuvePour(4);
        statut(200);
    }

    @Etantdonné("un accès de soutien approuvé il y a {int} heures pour {int} heures")
    public void approuveIlYA(int ilYA, int duree) {
        UUID identifiant = UUID.randomUUID();
        LocalDateTime approuve = LocalDateTime.ofInstant(Instant.now().minus(Duration.ofHours(ilYA)), ZoneOffset.UTC);
        jdbc.update("insert into acces_de_soutien (identifiant, etablissement, demandeur, motif, reference_du_billet, "
                + "heures_demandees, demande_le) values (?, ?, ?, 'Diagnostic', 'BIL-1', ?, ?)", identifiant, ici.code(),
                SOUTIEN, duree, Timestamp.valueOf(approuve.minusMinutes(5)));
        jdbc.update("insert into acces_de_soutien_portee (acces, etablissement, portee) values (?, ?, 'CONFIGURATION')",
                identifiant, ici.code());
        jdbc.update("insert into decision_sur_acces_de_soutien (acces, rang, etablissement, nature, par, decidee_le, "
                + "fin_accordee) values (?, 1, ?, 'APPROBATION', 'admin.bdd', ?, ?)", identifiant, ici.code(),
                Timestamp.valueOf(approuve), Timestamp.valueOf(approuve.plusHours(duree)));
        acces = identifiant.toString();
    }

    @Etantdonné("l'administration de l'établissement a refusé l'accès")
    public void aRefuse() throws Exception {
        refuse("Pas maintenant");
        statut(200);
    }

    @Etantdonné("le soutien a lu la configuration sous l'accès")
    public void aLu() throws Exception {
        litLaConfiguration();
        statut(200);
    }

    @Quand("le soutien demande {int} heures de {string} à l'établissement")
    public void demande(int heures, String portee) throws Exception {
        executer(soutien(post("/api/exploitation/etablissements/" + ici.code() + "/soutien"))
                .content(demandeDe("Diagnostic d'un envoi de notifications", heures, portee)));
        if (reponse.getStatus() == 201) {
            acces = corps().get("identifiant").asString();
        }
    }

    @Quand("le soutien demande un accès sans motif")
    public void sansMotif() throws Exception {
        executer(soutien(post("/api/exploitation/etablissements/" + ici.code() + "/soutien"))
                .content(demandeDe("", 1, "CONFIGURATION")));
    }

    @Quand("l'administration de l'établissement demande un accès de soutien chez elle")
    public void administrationDemande() throws Exception {
        executer(admin(post("/api/exploitation/etablissements/" + ici.code() + "/soutien"), ici)
                .content(demandeDe("Motif", 1, "CONFIGURATION")));
    }

    @Quand("le soutien demande un accès à un établissement inconnu")
    public void inconnu() throws Exception {
        executer(soutien(post("/api/exploitation/etablissements/INCONNU-" + UUID.randomUUID().toString()
                .substring(0, 6) + "/soutien")).content(demandeDe("Motif", 1, "CONFIGURATION")));
    }

    @Quand("le soutien liste les accès de soutien")
    public void soutienListe() throws Exception {
        executer(soutien(get("/api/exploitation/soutien")));
    }

    @Quand("l'administration de l'établissement liste les accès de l'exploitation")
    public void adminListeExploitation() throws Exception {
        executer(admin(get("/api/exploitation/soutien"), ici));
    }

    @Quand("l'administration de l'établissement liste ses accès de soutien")
    public void adminListe() throws Exception {
        executer(admin(get("/api/administration/soutien/acces"), ici));
    }

    @Quand("une intervenante liste les accès de soutien")
    public void intervenanteListe() throws Exception {
        executer(intervenante(get("/api/administration/soutien/acces")));
    }

    @Quand("l'administration de l'établissement approuve l'accès pour {int} heures")
    public void approuvePour(int heures) throws Exception {
        executer(admin(post(decision("approbation")), ici).content(JSON.writeValueAsString(Map.of("heures", heures))));
    }

    @Quand("une intervenante approuve l'accès de soutien")
    public void intervenanteApprouve() throws Exception {
        executer(intervenante(post(decision("approbation"))).content("{}"));
    }

    @Quand("l'administration d'un autre établissement approuve l'accès")
    public void ailleursApprouve() throws Exception {
        executer(admin(post(decision("approbation")), etablissements.nouveau()).content("{}"));
    }

    @Quand("l'administration de l'établissement refuse l'accès au motif {string}")
    public void refuse(String motif) throws Exception {
        executer(admin(post(decision("refus")), ici).content(JSON.writeValueAsString(Map.of("motif", motif))));
    }

    @Quand("une intervenante refuse l'accès de soutien")
    public void intervenanteRefuse() throws Exception {
        executer(intervenante(post(decision("refus"))).content(JSON.writeValueAsString(Map.of("motif", "Non"))));
    }

    @Quand("l'administration d'un autre établissement refuse l'accès")
    public void ailleursRefuse() throws Exception {
        executer(admin(post(decision("refus")), etablissements.nouveau())
                .content(JSON.writeValueAsString(Map.of("motif", "Non"))));
    }

    @Quand("l'administration de l'établissement révoque l'accès au motif {string}")
    public void revoque(String motif) throws Exception {
        executer(admin(post(decision("revocation")), ici).content(JSON.writeValueAsString(Map.of("motif", motif))));
    }

    @Quand("une intervenante révoque l'accès de soutien")
    public void intervenanteRevoque() throws Exception {
        executer(intervenante(post(decision("revocation"))).content(JSON.writeValueAsString(Map.of("motif", "Non"))));
    }

    @Quand("l'administration d'un autre établissement révoque l'accès")
    public void ailleursRevoque() throws Exception {
        executer(admin(post(decision("revocation")), etablissements.nouveau())
                .content(JSON.writeValueAsString(Map.of("motif", "Non"))));
    }

    @Quand("le soutien lit la configuration sous l'accès")
    public void litLaConfiguration() throws Exception {
        executer(soutien(get(sousLAcces(ici, acces) + "/configuration")));
    }

    @Quand("le soutien lit la configuration sous un accès inconnu")
    public void litSousInconnu() throws Exception {
        executer(soutien(get(sousLAcces(ici, UUID.randomUUID().toString()) + "/configuration")));
    }

    @Quand("le soutien lit la configuration sous l'accès {string}")
    public void litSousMalForme(String identifiant) throws Exception {
        executer(soutien(get(sousLAcces(ici, identifiant) + "/configuration")));
    }

    @Quand("le soutien lit le journal sous l'accès")
    public void litLeJournal() throws Exception {
        // Période explicite, au calendrier de l'établissement : d'hier à aujourd'hui inclus.
        executer(soutien(get(sousLAcces(ici, acces) + "/journal"))
                .param("du", java.time.LocalDate.now().minusDays(1).toString())
                .param("au", java.time.LocalDate.now().toString()));
    }

    @Quand("le soutien lit le journal sous l'accès depuis le {string}")
    public void litLeJournalDepuis(String du) throws Exception {
        executer(soutien(get(sousLAcces(ici, acces) + "/journal").param("du", du)));
    }

    @Quand("le soutien lit le journal d'un autre établissement sous l'accès")
    public void litAilleurs() throws Exception {
        executer(soutien(get(sousLAcces(etablissements.nouveau(), acces) + "/journal")));
    }

    @Quand("l'administration de l'établissement consulte les actes de l'accès")
    public void actes() throws Exception {
        executer(admin(get(decision("actes")), ici));
    }

    @Quand("une intervenante consulte les actes de l'accès")
    public void intervenanteActes() throws Exception {
        executer(intervenante(get(decision("actes"))));
    }

    @Quand("l'administration d'un autre établissement consulte les actes de l'accès")
    public void ailleursActes() throws Exception {
        executer(admin(get(decision("actes")), etablissements.nouveau()));
    }

    @Quand("l'administration de l'établissement lit les accès en cours")
    public void enCoursLus() throws Exception {
        executer(admin(get("/api/administration/soutien/acces/en-cours"), ici));
    }

    @Quand("une intervenante lit les accès de soutien en cours")
    public void intervenanteEnCours() throws Exception {
        executer(intervenante(get("/api/administration/soutien/acces/en-cours")));
    }

    @Alors("le soutien reçoit la réponse {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("l'accès est « En attente »")
    public void enAttente() throws Exception {
        assertThat(corps().get("situationEnClair").asString()).isEqualTo("En attente");
    }

    @Alors("l'accès est « En cours » avec une échéance")
    public void enCoursAvecEcheance() throws Exception {
        assertThat(corps().get("situationEnClair").asString()).isEqualTo("En cours");
        assertThat(corps().get("echeanceLocale").isNull()).isFalse();
    }

    @Alors("l'accès est « Refusé »")
    public void refuse() throws Exception {
        assertThat(corps().get("situationEnClair").asString()).isEqualTo("Refusé");
    }

    @Alors("l'accès est « Révoqué »")
    public void revoque() throws Exception {
        assertThat(corps().get("situationEnClair").asString()).isEqualTo("Révoqué");
    }

    @Alors("la liste contient l'accès")
    public void listeContient() throws Exception {
        assertThat(corps().findValuesAsString("identifiant")).contains(acces);
    }

    @Alors("la liste contient l'accès « En attente »")
    public void listeContientEnAttente() throws Exception {
        assertThat(corps()).hasSize(1);
        assertThat(corps().get(0).get("identifiant").asString()).isEqualTo(acces);
        assertThat(corps().get(0).get("situationEnClair").asString()).isEqualTo("En attente");
    }

    @Alors("la configuration lue comprend le module {string}")
    public void configurationLue(String module) throws Exception {
        assertThat(corps().findValuesAsString("module")).contains(module);
    }

    @Alors("l'accès compte {int} acte(s) au registre")
    public void actesAuRegistre(int nombre) {
        assertThat(jdbc.queryForObject("select count(*) from acte_sous_acces_de_soutien where acces = ?::uuid",
                Long.class, acces)).isEqualTo(nombre);
    }

    @Alors("le journal de l'établissement compte l'acte {string} par la plateforme")
    public void journalDeLEtablissement(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and provenance is not null and reussi", Long.class, ici.code(), acte)).isOne();
    }

    @Alors("aucune entrée lue ne nomme d'usager")
    public void sansUsager() throws Exception {
        JsonNode elements = corps().get("elements");
        assertThat(elements.isArray()).isTrue();
        assertThat(elements.findValues("usager")).isEmpty();
    }

    @Alors("la réponse compte {int} acte de portée {string}")
    public void actesLus(int nombre, String portee) throws Exception {
        assertThat(corps()).hasSize(nombre);
        assertThat(corps().findValuesAsString("portee")).containsOnly(portee);
    }

    @Alors("la réponse compte {int} accès en cours")
    public void accesEnCours(int nombre) throws Exception {
        assertThat(corps()).hasSize(nombre);
        assertThat(corps().get(0).get("situation").asString()).isEqualTo("EN_COURS");
    }

    private String decision(String suite) {
        return "/api/administration/soutien/acces/" + acces + "/" + suite;
    }

    private static String sousLAcces(IdentifiantEtablissement etablissement, String identifiant) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/soutien/" + identifiant;
    }

    private static String demandeDe(String motif, int heures, String portee) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("motif", motif);
        corps.put("referenceDuBillet", "BIL-2026-42");
        corps.put("portees", List.of(portee));
        corps.put("heures", heures);
        return JSON.writeValueAsString(corps);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private static MockHttpServletRequestBuilder soutien(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", SOUTIEN)
                .header("X-Telesoin-Etablissement", IdentifiantEtablissement.capitaleNationale().code())
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN").contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement) {
        return requete.header("X-Telesoin-Utilisateur", "admin.bdd")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION").contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "essai.role_ts_intervenant")
                .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")
                .contentType(MediaType.APPLICATION_JSON);
    }
}
