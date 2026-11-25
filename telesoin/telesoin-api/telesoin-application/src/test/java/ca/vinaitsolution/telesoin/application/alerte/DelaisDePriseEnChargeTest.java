package ca.vinaitsolution.telesoin.application.alerte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Délais de prise en charge des niveaux d'alerte, paramètres de l'établissement (critère 1.2, ADR-0108)")
class DelaisDePriseEnChargeTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-GIM");

    /** Historique en mémoire, en ajout seul, comme le port. */
    private static final class Depot implements DepotParametres {
        private final List<Map.Entry<IdentifiantEtablissement, ValeurDeParametre>> valeurs = new ArrayList<>();

        @Override
        public List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
            return valeurs.stream().filter(entree -> entree.getKey().equals(etablissement)
                    && entree.getValue().module().equals(module)).map(Map.Entry::getValue).toList();
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur) {
            valeurs.add(Map.entry(etablissement, valeur));
        }
    }

    private static ParametresDEtablissement parametres(Depot depot) {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
                DescripteurDeModule.declarer("telesurveillance", "1", Set.of("plateforme"), Set.of("alerte"), false)
                        .avecParametres(DelaisDePriseEnCharge.champs().toArray(ChampDeConfiguration[]::new))));
        return new ParametresDEtablissement(catalogue, depot,
                Clock.fixed(Instant.parse("2027-01-15T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    @DisplayName("un paramètre entier par niveau, nommé d'après lui, borné d'une minute à une semaine, défaut livré")
    void champs() {
        assertThat(DelaisDePriseEnCharge.parametre(NiveauAlerte.CRITIQUE)).isEqualTo("delaiPriseEnChargeCritiqueMinutes");
        assertThat(DelaisDePriseEnCharge.parametre(NiveauAlerte.INFORMATION))
                .isEqualTo("delaiPriseEnChargeInformationMinutes");
        assertThat(DelaisDePriseEnCharge.champs()).hasSize(NiveauAlerte.values().length)
                .extracting(ChampDeConfiguration::cle)
                .containsExactly("delaiPriseEnChargeInformationMinutes", "delaiPriseEnChargeVigilanceMinutes",
                        "delaiPriseEnChargeUrgenteMinutes", "delaiPriseEnChargeCritiqueMinutes");
    }

    @Test
    @DisplayName("sans réglage, chaque niveau vaut son délai livré — par les paramètres comme par défaut")
    void defauts() {
        DelaisDePriseEnCharge parDefaut = DelaisDePriseEnCharge.parDefaut();
        DelaisDePriseEnCharge parParametres = DelaisDePriseEnCharge.selon(parametres(new Depot()));

        for (NiveauAlerte niveau : NiveauAlerte.values()) {
            Duration livre = Duration.ofMinutes(niveau.delaiPriseEnChargeMinutes());
            assertThat(parDefaut.delai(ICI, niveau)).isEqualTo(livre);
            assertThat(parParametres.delai(ICI, niveau)).isEqualTo(livre);
        }
        assertThat(parDefaut.parNiveau(ICI)).hasSize(4).containsEntry(NiveauAlerte.CRITIQUE, Duration.ofHours(1));
    }

    @Test
    @DisplayName("le délai fixé par un établissement ne vaut que pour lui")
    void parEtablissement() {
        Depot depot = new Depot();
        depot.ajouter(ICI, new ValeurDeParametre(new CleDeModule("telesurveillance"),
                DelaisDePriseEnCharge.parametre(NiveauAlerte.URGENTE), "120", LocalDate.EPOCH, "admin", Instant.EPOCH));
        DelaisDePriseEnCharge delais = DelaisDePriseEnCharge.selon(parametres(depot));

        assertThat(delais.delai(ICI, NiveauAlerte.URGENTE)).isEqualTo(Duration.ofHours(2));
        assertThat(delais.parNiveau(ICI)).containsEntry(NiveauAlerte.URGENTE, Duration.ofHours(2))
                .containsEntry(NiveauAlerte.CRITIQUE, Duration.ofHours(1));
        assertThat(delais.delai(AILLEURS, NiveauAlerte.URGENTE)).isEqualTo(Duration.ofHours(4));
    }

    @Test
    @DisplayName("un délai hors bornes est refusé par le schéma du module")
    void bornes() {
        ChampDeConfiguration urgente = DelaisDePriseEnCharge.champs().get(2);

        assertThatThrownBy(() -> urgente.valider("0")).isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> urgente.valider(String.valueOf(DelaisDePriseEnCharge.MAXIMUM_MINUTES + 1)))
                .isInstanceOf(ConfigurationInvalide.class);
    }
}
