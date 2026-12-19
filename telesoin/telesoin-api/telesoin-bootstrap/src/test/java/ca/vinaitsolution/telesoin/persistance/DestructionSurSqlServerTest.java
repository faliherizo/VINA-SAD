package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-S06, FONC-S07 (Contrat 10.23.06), US-609-g — la destruction sur SQL Server 2022 réel, l'API entière sous le
 * compte de l'application soumis à la Security Policy : pendant de {@code DestructionSurPostgresTest}.
 *
 * <p>L'usager visé disparaît, tables filles, compte et secret compris, verrous en ajout seul (304) ouverts pour ses
 * seules lignes; un autre usager et un établissement voisin restent entiers; le journal d'utilisation est conservé.
 * Au terme du contrat, tout l'établissement clôturé disparaît, journal compris, et le cycle du paquet d'export et de
 * la demande qu'il remet s'ouvre par le lien déclaré (ADR-0230). Chaque table effacée porte une empreinte SHA-256, et
 * le recomptage ne trouve plus rien.
 */
@SpringBootTest(properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@AutoConfigureMockMvc
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Destruction des renseignements sur SQL Server (FONC-S06, FONC-S07; US-609-g)")
class DestructionSurSqlServerTest extends SurSqlServerReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Set<String> CONSERVEES_A_LA_FIN = Set.of("etablissement", "contrat_etablissement",
            "instruction_destruction", "journal_effacement", "journal_effacement_table", "piece_visee_par_destruction");
    private static final String EMPREINTE_DU_VIDE = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private DepotEtablissements etablissements;
    @Autowired private DepotModulesDuTenant modulesDuTenant;
    @Autowired private CatalogueDesModules catalogue;
    @Autowired private DepotEpisodesSuivi episodes;

    @DynamicPropertySource
    static void brancher(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    private <T> T exploitant(Supplier<T> geste) {
        return cloisonnement.contourner(MotifDeContournement.EXPLOITATION, geste);
    }

    private IdentifiantEtablissement nouvelEtablissement() {
        IdentifiantEtablissement code = new IdentifiantEtablissement("D-" + UUID.randomUUID().toString().substring(0, 8));
        Map<CleDeModule, ActivationDeModule> tous = new TreeMap<>();
        catalogue.modules().stream().filter(module -> !module.socle()).forEach(module -> tous.put(module.cle(),
                new ActivationDeModule(module.cle(), LocalDate.of(2000, 1, 1), null)));
        return exploitant(() -> {
            etablissements.enregistrer(Etablissement.inscrire(code, "Établissement " + code, "essai", Instant.now()));
            modulesDuTenant.enregistrer(new ModulesDuTenant(code, tous));
            return code;
        });
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String etablissement,
                                                      String utilisateur, String roles) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur).header("X-Telesoin-Etablissement", etablissement)
                .header("X-Telesoin-Roles", roles).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode envoyer(MockHttpServletRequestBuilder requete, int statut) throws Exception {
        String corps = mvc.perform(requete).andExpect(status().is(statut)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(corps);
    }

    /** Un usager inscrit par HTTP, son suivi, sa tâche (ouverture à l'historique en ajout seul), son compte et son secret. */
    private UUID peupler(IdentifiantEtablissement ici, String marque) throws Exception {
        UUID usager = UUID.fromString(envoyer(comme(post("/api/registre-usagers"), ici.code(), "inscription",
                "ROLE_TS_INSCRIPTION,ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of(
                "nam", SurPostgresReel.numeroDAssuranceMaladie().valeur(), "nom", "Nom-" + marque, "prenom", "Rose",
                "dateDeNaissance", "1948-03-12"))), 201).get("identifiant").asString());
        cloisonnement.restreindreA(ici, () -> {
            episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(new IdentifiantUsager(usager), ici, "MPOC",
                    1, null), Instant.now(), "essai"));
            return null;
        });
        envoyer(comme(post("/api/taches"), ici.code(), "inscription", "ROLE_TS_INSCRIPTION,ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("usager", usager.toString(), "libelle", "Rappeler " + marque,
                        "echeance", Instant.now().plus(Duration.ofDays(2)).toString()))), 201);
        String compte = "compte-" + marque;
        cloisonnement.restreindreA(ici, () -> {
            jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                            + "empreinte_mot_de_passe, actif, echecs_consecutifs, mot_de_passe_a_changer, creee_a) "
                            + "values (?, ?, ?, N'Compte', N'empreinte', ?, 0, ?, ?)", compte, usager.toString(), ici.code(),
                    true, false, Timestamp.from(Instant.now()));
            jdbc.update("insert into compte_role (compte, role) values (?, 'ROLE_TS_USAGER')", compte);
            jdbc.update("insert into journal_utilisation (id, etablissement, auteur, acte, usager_id, survenu_a, "
                    + "duree_ms, reussi) values (?, ?, N'essai', N'CONSULTER_DOSSIER', ?, ?, 1, ?)",
                    UUID.randomUUID().toString(), ici.code(), usager.toString(), Timestamp.from(Instant.now()), true);
            return jdbc.update("insert into second_facteur (compte, secret, etat, echecs_consecutifs) "
                    + "values (?, ?, 'ACTIF', 0)", compte, "secret-" + marque);
        });
        return usager;
    }

    /** Un paquet d'export et la demande de transmission qu'il remet, qui se désignent l'un l'autre. */
    private void paquetRemis(IdentifiantEtablissement ici) {
        String demande = UUID.randomUUID().toString();
        String paquet = UUID.randomUUID().toString();
        Timestamp maintenant = Timestamp.from(Instant.now());
        cloisonnement.restreindreA(ici, () -> {
            jdbc.update("insert into demande_de_transmission (id, etablissement, objet, recue_le, echeance, "
                    + "consignee_par, consignee_a) values (?, ?, N'Export', ?, ?, N'essai', ?)", demande, ici.code(),
                    java.sql.Date.valueOf(LocalDate.now()), java.sql.Date.valueOf(LocalDate.now()), maintenant);
            jdbc.update("insert into paquet_de_donnees (id, etablissement, produit_a, produit_par, version_du_schema, "
                    + "empreinte, octets, demande) values (?, ?, ?, N'essai', N'309', ?, 10, ?)", paquet, ici.code(),
                    maintenant, "a".repeat(64), demande);
            return jdbc.update("update demande_de_transmission set paquet_remis = ?, remise_a = ?, empreinte_remise = ? "
                    + "where id = ?", paquet, maintenant, "a".repeat(64), demande);
        });
    }

    private long lignes(String table, String colonne, Object valeur) {
        return exploitant(() -> jdbc.queryForObject("select count(*) from " + table + " where " + colonne + " = ?",
                Long.class, valeur));
    }

    /** Nombre de lignes de l'établissement dans chaque table qui porte la colonne d'établissement. */
    private Map<String, Long> volumes(IdentifiantEtablissement etablissement) {
        Map<String, Long> volumes = new TreeMap<>();
        exploitant(() -> jdbc.queryForList("select c.TABLE_NAME from INFORMATION_SCHEMA.COLUMNS c join "
                + "INFORMATION_SCHEMA.TABLES t on t.TABLE_SCHEMA = c.TABLE_SCHEMA and t.TABLE_NAME = c.TABLE_NAME "
                + "and t.TABLE_TYPE = 'BASE TABLE' where c.TABLE_SCHEMA = schema_name() and c.COLUMN_NAME = 'etablissement'",
                String.class)).forEach(table -> volumes.put(table, lignes(table, "etablissement", etablissement.code())));
        volumes.put("etablissement", lignes("etablissement", "code", etablissement.code()));
        return volumes;
    }

    private String consigner(IdentifiantEtablissement etablissement, String corps) throws Exception {
        return envoyer(comme(post("/api/exploitation/etablissements/{code}/destructions", etablissement.code()),
                "SQ-CN", "exploitation", "ROLE_TS_SUPER_ADMIN").content(corps), 201).get("identifiant").asString();
    }

    private JsonNode executer(IdentifiantEtablissement etablissement, String instruction) throws Exception {
        return envoyer(comme(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                etablissement.code(), instruction), "SQ-CN", "exploitation", "ROLE_TS_SUPER_ADMIN"), 200);
    }

    private static void exigerDesEmpreintesEtUnRecomptageNul(JsonNode execution) {
        assertThat(execution.path("execution").path("operations")).isNotEmpty().allSatisfy(operation -> {
            assertThat(operation.path("empreinte").asString()).as(operation.path("table").asString()).matches("[0-9a-f]{64}");
            assertThat(operation.path("restantes").asLong()).as(operation.path("table").asString()).isZero();
            if (operation.path("lignes").asLong() == 0) {
                assertThat(operation.path("empreinte").asString()).as("aucune ligne : l'empreinte du vide, comme PostgreSQL")
                        .isEqualTo(EMPREINTE_DU_VIDE);
            }
        });
    }

    @Test
    @DisplayName("FONC-S06 — l'usager visé disparaît, tâche, compte et secret compris; ni un autre usager ni un voisin")
    void destructionCiblee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        UUID vise = peupler(ici, "vise-" + ici.code());
        UUID garde = peupler(ici, "garde-" + ici.code());
        peupler(voisin, "voisin-" + voisin.code());
        Map<String, Long> voisinAvant = volumes(voisin);
        String recue = LocalDate.now(ZoneId.of("America/Toronto")).toString();

        String instruction = consigner(ici, """
                {"portee":"USAGER","usager":"%s","donneePar":"Marie Côté, responsable PRP","recueLe":"%s","echeance":"%s"}
                """.formatted(vise, recue, recue));
        JsonNode execution = executer(ici, instruction);

        assertThat(execution.path("situation").asString()).isEqualTo("EXECUTEE_DANS_LE_DELAI");
        exigerDesEmpreintesEtUnRecomptageNul(execution);
        assertThat(execution.path("execution").path("operations")).anySatisfy(operation -> {
            assertThat(operation.path("table").asString()).isEqualTo("second_facteur");
            assertThat(operation.path("lignes").asLong()).isOne();
        });
        assertThat(execution.path("execution").path("conservations").toString()).contains("journal_utilisation");
        assertThat(lignes("usager", "identifiant", vise.toString())).isZero();
        assertThat(lignes("tache", "usager_id", vise.toString())).isZero();
        assertThat(lignes("tache_transition", "usager_id", vise.toString())).as("historique en ajout seul ouvert").isZero();
        assertThat(lignes("compte_utilisateur", "identifiant", "compte-vise-" + ici.code())).isZero();
        assertThat(lignes("second_facteur", "compte", "compte-vise-" + ici.code())).isZero();
        assertThat(lignes("journal_utilisation", "usager_id", vise.toString())).as("journal scellé conservé").isPositive();
        assertThat(lignes("usager", "identifiant", garde.toString())).isOne();
        assertThat(lignes("tache_transition", "usager_id", garde.toString())).isPositive();
        assertThat(lignes("second_facteur", "compte", "compte-garde-" + ici.code())).isOne();
        assertThat(volumes(voisin)).isEqualTo(voisinAvant);
        assertThat(exploitant(() -> jdbc.queryForObject("select count(*) from journal_effacement_table where "
                + "instruction = ? and sort = 'EFFACEE' and restantes = 0", Long.class, instruction))).isPositive();
    }

    @Test
    @DisplayName("FONC-S07 — au terme du contrat, tout l'établissement clôturé disparaît, journal et paquet remis compris")
    void destructionDeFinDeContrat() throws Exception {
        IdentifiantEtablissement fin = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        peupler(fin, "fin-" + fin.code());
        paquetRemis(fin);
        peupler(voisin, "voisin-" + voisin.code());
        paquetRemis(voisin);
        Map<String, Long> voisinAvant = volumes(voisin);
        assertThat(volumes(fin).get("journal_utilisation")).isPositive();
        assertThat(volumes(fin).get("paquet_de_donnees")).isOne();
        exploitant(() -> {
            etablissements.enregistrer(etablissements.parIdentifiant(fin).orElseThrow().engagerLaCloture().cloturer());
            return null;
        });
        LocalDate aujourdHui = LocalDate.now(ZoneId.of("America/Toronto"));

        String instruction = consigner(fin, """
                {"portee":"ETABLISSEMENT","donneePar":"Jean Roy, directeur des ressources informationnelles","recueLe":"%s","finDuContrat":"%s"}
                """.formatted(aujourdHui, aujourdHui.minusDays(5)));
        JsonNode execution = executer(fin, instruction);

        exigerDesEmpreintesEtUnRecomptageNul(execution);
        assertThat(execution.path("execution").path("operations").toString())
                .contains("\"journal_utilisation\"", "\"paquet_de_donnees\"", "\"demande_de_transmission\"");
        volumes(fin).forEach((table, nombre) -> {
            if (!CONSERVEES_A_LA_FIN.contains(table)) {
                assertThat(nombre).as(table).isZero();
            }
        });
        assertThat(lignes("second_facteur", "secret", "secret-fin-" + fin.code())).isZero();
        assertThat(volumes(voisin)).isEqualTo(voisinAvant);
        assertThat(lignes("journal_effacement", "instruction", instruction)).isOne();
    }
}
