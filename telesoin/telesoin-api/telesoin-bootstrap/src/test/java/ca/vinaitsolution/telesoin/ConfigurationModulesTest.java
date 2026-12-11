package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.plateforme.SynchroniserLeCatalogue;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * RG-103-5 — l'exploitation est avertie, au démarrage, d'un module que la version ne déclare plus.
 */
@DisplayName("Démarrage : avertissement des modules retirés (US-103)")
class ConfigurationModulesTest {

    private static final Instant T0 = Instant.parse("2026-11-17T12:00:00Z");

    @Test
    @DisplayName("un module persisté mais absent du code est signalé au journal technique")
    void signaleLeRetrait() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(
                List.of(configuration.modulePlateforme()));
        List<ModuleAuCatalogue> lignes = new ArrayList<>(List.of(new ModuleAuCatalogue(
                new CleDeModule("ancien"), "0.9", "module.ancien.libelle", null, false, T0, null)));
        DepotCatalogueDesModules depot = new DepotCatalogueDesModules() {
            @Override
            public List<ModuleAuCatalogue> tous() {
                return List.copyOf(lignes);
            }

            @Override
            public void enregistrer(List<ModuleAuCatalogue> nouvelles) {
                lignes.clear();
                lignes.addAll(nouvelles);
            }
        };
        SynchroniserLeCatalogue synchroniser = new SynchroniserLeCatalogue(catalogue, depot,
                cle -> Optional.of("libellé"), Clock.fixed(T0, ZoneOffset.UTC));

        Logger journal = (Logger) LoggerFactory.getLogger(ConfigurationModules.class);
        ListAppender<ILoggingEvent> capture = new ListAppender<>();
        capture.start();
        journal.addAppender(capture);
        try {
            configuration.synchronisationDuCatalogue(synchroniser).run(null);
        } finally {
            journal.detachAppender(capture);
        }

        assertThat(capture.list).singleElement().satisfies(evenement -> {
            assertThat(evenement.getLevel()).isEqualTo(Level.WARN);
            assertThat(evenement.getFormattedMessage()).contains("« ancien »").contains("retiré");
        });
    }

    @Test
    @DisplayName("US-613 — les paramètres SAD lus par lieu sont déclarés localisables par leur module, pas les autres")
    void localisables() {
        ConfigurationModules configuration = new ConfigurationModules();

        assertThat(configuration.modulePlanification().parametresLocalisables()).contains("conflitChevauchement",
                "conflitCompetence", "conflitCompetenceEchue", "conflitDeuxIntervenants", "conflitIndisponibilite",
                "conflitPermission", "conflitRegleDeTravail", "routeToleranceDEcartMinutes",
                "regleReposMinimalHeures").doesNotContain("veilleHorizonJours");
        assertThat(configuration.moduleTerrain().parametresLocalisables())
                .containsExactly("tourneeConservationHeures");
        assertThat(configuration.moduleDossierSante().parametresLocalisables())
                .containsExactly("noteTardiveApresMinutes");
        assertThat(configuration.moduleTelesurveillance().parametresLocalisables()).containsExactlyInAnyOrder(
                "delaiPriseEnChargeCritiqueMinutes", "delaiPriseEnChargeUrgenteMinutes",
                "delaiPriseEnChargeVigilanceMinutes", "delaiPriseEnChargeInformationMinutes");
        assertThat(configuration.moduleUsager().parametresLocalisables())
                .containsExactly("chargeDeCasCibleParIntervenant");
    }
}
