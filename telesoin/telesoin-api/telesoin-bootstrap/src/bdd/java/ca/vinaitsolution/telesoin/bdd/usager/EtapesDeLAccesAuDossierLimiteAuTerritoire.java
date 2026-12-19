package ca.vinaitsolution.telesoin.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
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
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Accès au dossier limité au territoire, réglable » (US-600, CE-01 à CE-08), dans l'application
 * démarrée sur PostgreSQL : la structure, les usagers et leurs rattachements sont écrits par leurs dépôts; le
 * rôle limité à l'équipe et le réglage, par leurs points d'entrée d'administration.
 */
public class EtapesDeLAccesAuDossierLimiteAuTerritoire {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String MODULE = "usager";
    private static final String CLE = "accesAuDossierLimiteAuTerritoire";
    private static final String PARC = "ROLE_TS_PARC";
    private static final String ADMIN = "ROLE_TS_ADMINISTRATION";

    /** Les dépôts écrits par la mise en place — regroupés pour que le constructeur reste lisible. */
    public record Depots(DepotOrganisation organisation, DepotPortsDAttache ports, DepotUsagers usagers,
                         DepotEpisodesSuivi episodes, DepotRattachementsDesUsagers rattachements,
                         DepotComptes comptes) {
    }

    private final MockMvc mvc;
    private final Depots depots;
    private final EtablissementsDEssai etablissements;
    private final Map<String, IdentifiantUsager> usagers = new HashMap<>();
    private IdentifiantEtablissement ici;
    private String gagnon;
    private MockHttpServletResponse reponse;

    @SuppressWarnings("java:S107") // Injection de cucumber-spring : un paramètre par dépôt utilisé.
    public EtapesDeLAccesAuDossierLimiteAuTerritoire(MockMvc mvc, DepotOrganisation organisation,
                                                     DepotPortsDAttache ports, DepotUsagers depotUsagers,
                                                     DepotEpisodesSuivi episodes,
                                                     DepotRattachementsDesUsagers rattachements, DepotComptes comptes,
                                                     CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                     DepotEtablissements registre) {
        this.mvc = mvc;
        this.depots = new Depots(organisation, ports, depotUsagers, episodes, rattachements, comptes);
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où l'équipe de Gaspé suit un usager de chaque territoire et un sans territoire")
    public void etablissement() throws Exception {
        ici = etablissements.nouveau();
        depots.organisation().enregistrerTerritoire(new Territoire("COTE-DE-GASPE", ici, "La Côte-de-Gaspé"));
        depots.organisation().enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ici, "La Haute-Gaspésie"));
        depots.organisation().enregistrerPointDeService(
                new PointDeService("CLSC-GASPE", ici, "COTE-DE-GASPE", "CLSC de Gaspé", "Gaspé"));
        depots.organisation().enregistrerPointDeService(
                new PointDeService("CLSC-SAINTE-ANNE", ici, "HAUTE-GASPESIE", "CLSC de Sainte-Anne-des-Monts",
                        "Sainte-Anne-des-Monts"));
        gagnon = "gagnon." + ici.code().toLowerCase();
        depots.comptes().enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(gagnon, null, ici,
                "Isabelle Gagnon", Set.of(Role.ROLE_TS_PARC), "empreinte", false), Instant.now()));
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        depots.organisation().enregistrerEquipe(Equipe.constituer(equipe, ici, "CLSC-GASPE", "SAD Gaspé",
                Set.of(gagnon)));
        suivi("de Côte-de-Gaspé", "LAVJ50010111", equipe, Optional.of("COTE-DE-GASPE"));
        suivi("de Haute-Gaspésie", "ROYN90101013", equipe, Optional.of("HAUTE-GASPESIE"));
        suivi("sans territoire", "TREL48031212", equipe, Optional.empty());
        roleLimiteALEquipe();
    }

    @Etantdonné("l'accès au dossier limité au territoire")
    public void allume() throws Exception {
        regler("true");
    }

    @Etantdonné("le réglage éteint de nouveau")
    public void eteint() throws Exception {
        regler("false");
    }

    @Etantdonné("le port d'attache de Mme Gagnon au CLSC de Haute-Gaspésie")
    public void portDAttache() {
        depots.ports().enregistrer(new PortDAttache(ici, gagnon, "CLSC-SAINTE-ANNE"));
    }

    @Quand("l'administration lit les paramètres de l'établissement")
    public void parametres() throws Exception {
        reponse = mvc.perform(comme(get("/api/administration/parametres"), administration(), ADMIN))
                .andReturn().getResponse();
    }

    @Quand("Mme Gagnon lit le dossier de l'usager {string}")
    public void lectureParGagnon(String usager) throws Exception {
        lire(usager, gagnon, PARC);
    }

    @Quand("une intervenante au rôle de départ lit le dossier de l'usager {string}")
    public void lectureParLIntervenante(String usager) throws Exception {
        lire(usager, "inf." + ici.code().toLowerCase(), "ROLE_TS_INTERVENANT");
    }

    @Alors("le paramètre {string} du module {string} vaut {string}")
    public void parametre(String cle, String module, String valeur) throws Exception {
        assertThat(reponse.getStatus()).isEqualTo(200);
        for (JsonNode vue : JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8))) {
            if (module.equals(vue.get("module").asString())) {
                assertThat(vue.get("champs").findValuesAsString("cle")).contains(cle);
                assertThat(vue.get("enVigueur").get(cle).asString()).isEqualTo(valeur);
                return;
            }
        }
        throw new AssertionError("Module absent des paramètres : " + module);
    }

    @Alors("le dossier répond {int}")
    public void repond(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("le dossier répond {int} en disant {string}")
    public void repondEnDisant(int attendu, String motif) throws Exception {
        repond(attendu);
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(motif);
    }

    private void suivi(String nom, String nam, IdentifiantEquipe equipe, Optional<String> territoire) {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        depots.usagers().enregistrer(Usager.reconstituer(usager, ici, new Usager.Identite(
                new NumeroAssuranceMaladie(nam), "Usager", nom, LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "adm", Instant.now()));
        depots.episodes().enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, ici, "MPOC-STD", 1, equipe),
                Instant.now().minus(Duration.ofDays(10)), "pilote.bdd"));
        depots.rattachements().enregistrer(new RattachementDeLUsager(usager, ici, territoire, Set.of()));
        usagers.put(nom, usager);
    }

    private void roleLimiteALEquipe() throws Exception {
        String roles = "/api/administration/roles";
        reponse = mvc.perform(comme(post(roles), administration(), ADMIN).content("""
                {"code":"DOSSIER_EQUIPE","libelle":"Dossier de l'équipe","permissions":["dossier-sante.dossier.consulter"]}
                """)).andReturn().getResponse();
        repond(201);
        String role = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("id").asString();
        reponse = mvc.perform(comme(put(roles + "/" + role + "/portee"), administration(), ADMIN)
                .content("{\"portee\":\"EQUIPE\"}")).andReturn().getResponse();
        repond(200);
        reponse = mvc.perform(comme(put(roles + "/" + role + "/comptes/" + gagnon), administration(), ADMIN))
                .andReturn().getResponse();
        repond(200);
    }

    private void regler(String valeur) throws Exception {
        String aujourdHui = LocalDate.now(ZoneId.of("America/Toronto")).toString();
        reponse = mvc.perform(comme(put("/api/administration/parametres/" + MODULE + "/" + CLE), administration(), ADMIN)
                .content(JSON.writeValueAsString(Map.of("valeur", valeur, "effectifDu", aujourdHui))))
                .andReturn().getResponse();
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isBetween(200, 201);
    }

    private void lire(String usager, String qui, String roles) throws Exception {
        reponse = mvc.perform(comme(get("/api/usagers/" + usagers.get(usager).valeur() + "/sante"), qui, roles))
                .andReturn().getResponse();
    }

    private String administration() {
        return "admin-" + ici.code().toLowerCase();
    }

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", roles).contentType(MediaType.APPLICATION_JSON);
    }
}
