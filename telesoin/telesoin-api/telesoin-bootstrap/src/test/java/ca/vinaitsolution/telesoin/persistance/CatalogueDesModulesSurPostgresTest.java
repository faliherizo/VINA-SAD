package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.plateforme.SynchroniserLeCatalogue;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-103 — le catalogue est écrit au démarrage, sur la vraie base, et y reste cohérent.
 */
@AutoConfigureMockMvc
@DisplayName("Catalogue des modules sur PostgreSQL (US-103)")
class CatalogueDesModulesSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;
    @Autowired private DepotCatalogueDesModules depot;
    @Autowired private SynchroniserLeCatalogue synchroniser;

    private static ModuleAuCatalogue present(List<ModuleAuCatalogue> lignes, String cle) {
        return lignes.stream().filter(ligne -> ligne.cle().valeur().equals(cle)).findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("le démarrage a écrit chaque module déclaré, avec ses dépendances")
    void ecritAuDemarrage() {
        List<ModuleAuCatalogue> lignes = depot.tous();

        assertThat(lignes).extracting(ligne -> ligne.cle().valeur())
                .contains("plateforme", "identite", "usager", "telesurveillance", "ia-assistance");
        assertThat(present(lignes, "telesurveillance").dependances())
                .containsExactly(new CleDeModule("questionnaires"), new CleDeModule("usager"));
        assertThat(present(lignes, "plateforme").socle()).isTrue();
        assertThat(present(lignes, "usager").estRetire()).isFalse();
    }

    @Test
    @DisplayName("un second démarrage est idempotent")
    void idempotent() {
        List<ModuleAuCatalogue> avant = depot.tous().stream()
                .filter(ligne -> !ligne.cle().valeur().startsWith("ancien-")).toList();

        synchroniser.executer();

        assertThat(depot.tous().stream()
                .filter(ligne -> !ligne.cle().valeur().startsWith("ancien-")).toList())
                .isEqualTo(avant);
    }

    @Test
    @DisplayName("un module que le code ne déclare plus est daté de son retrait, non effacé")
    void retrait() {
        String cle = "ancien-" + UUID.randomUUID().toString().substring(0, 8);
        Instant hier = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
        depot.enregistrer(List.of(new ModuleAuCatalogue(new CleDeModule(cle), "0.9",
                "module." + cle + ".libelle", new TreeSet<>(List.of(new CleDeModule("usager"))),
                false, hier, null)));

        List<ModuleAuCatalogue> retires = synchroniser.executer();

        assertThat(retires).extracting(ligne -> ligne.cle().valeur()).contains(cle);
        ModuleAuCatalogue ligne = present(depot.tous(), cle);
        assertThat(ligne.estRetire()).isTrue();
        assertThat(ligne.declareA()).isEqualTo(hier);
        assertThat(ligne.dependances()).containsExactly(new CleDeModule("usager"));
    }

    @Test
    @DisplayName("l'exploitant lit le catalogue traduit; une administration d'établissement non")
    void parHttp() throws Exception {
        mvc.perform(get("/api/exploitation/modules")
                        .header("X-Telesoin-Utilisateur", "exploitation")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.cle == 'telesurveillance')].libelle")
                        .value("Télésurveillance : mesures, protocoles, alertes et suivi"));

        mvc.perform(get("/api/exploitation/modules")
                        .header("X-Telesoin-Utilisateur", "admin.capitale")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
    }
}
