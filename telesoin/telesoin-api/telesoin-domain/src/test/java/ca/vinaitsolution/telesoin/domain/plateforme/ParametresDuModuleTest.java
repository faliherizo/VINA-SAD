package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Paramètres datés d'un module (DYN-05)")
class ParametresDuModuleTest {

    private static final CleDeModule MODULE = new CleDeModule("sad");
    private static final SchemaDeConfiguration SCHEMA = new SchemaDeConfiguration(List.of(
            ChampDeConfiguration.entier("delaiJours", 1, 30, 7)));
    private static final LocalDate MARS = LocalDate.parse("2027-03-01");
    private static final LocalDate AVRIL = LocalDate.parse("2027-04-01");

    private static ValeurDeParametre valeur(String cle, String valeur, LocalDate du, Instant saisie) {
        return new ValeurDeParametre(MODULE, cle, valeur, du, "admin", saisie);
    }

    @Test
    @DisplayName("la valeur en vigueur est la dernière dont la date d'effet est passée; un paramètre retiré est ignoré")
    void enVigueur() {
        ParametresDuModule parametres = new ParametresDuModule(MODULE, SCHEMA, List.of(
                valeur("delaiJours", "14", AVRIL, Instant.parse("2027-02-01T00:00:00Z")),
                valeur("delaiJours", "10", MARS, Instant.parse("2027-02-01T00:00:00Z")),
                valeur("delaiJours", "12", MARS, Instant.parse("2027-02-15T00:00:00Z")),
                valeur("ancien", "1", MARS, Instant.EPOCH)));

        assertThat(parametres.enVigueurLe(MARS.minusDays(1)).entier("delaiJours")).as("défaut").isEqualTo(7);
        assertThat(parametres.enVigueurLe(MARS).entier("delaiJours")).as("la saisie la plus récente").isEqualTo(12);
        assertThat(parametres.enVigueurLe(AVRIL).entier("delaiJours")).isEqualTo(14);
        assertThat(parametres.aVenir(MARS)).extracting(ValeurDeParametre::valeur).containsExactly("14");
        assertThat(parametres.historique()).hasSize(4);
        assertThat(parametres.schema()).isEqualTo(SCHEMA);
    }

    @Test
    @DisplayName("fixe une valeur validée, aujourd'hui par défaut; refuse le passé et l'inconnu")
    void fixer() {
        ParametresDuModule parametres = new ParametresDuModule(MODULE, SCHEMA, List.of());

        ValeurDeParametre fixee = parametres.fixer("delaiJours", " 21 ", null, MARS, "admin", Instant.EPOCH);
        assertThat(fixee.valeur()).isEqualTo("21");
        assertThat(fixee.effectifDu()).isEqualTo(MARS);
        assertThat(parametres.fixer("delaiJours", "21", AVRIL, MARS, "admin", Instant.EPOCH).effectifDu()).isEqualTo(AVRIL);
        assertThatThrownBy(() -> parametres.fixer("delaiJours", "21", MARS.minusDays(1), MARS, "admin", Instant.EPOCH))
                .hasMessageContaining("rétroactivement");
        assertThatThrownBy(() -> parametres.fixer("delaiJours", "99", null, MARS, "admin", Instant.EPOCH))
                .isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> parametres.fixer("inconnu", "1", null, MARS, "admin", Instant.EPOCH))
                .hasMessageContaining("pas de paramètre « inconnu »");
    }

    @Test
    @DisplayName("une valeur porte son module, sa clé, sa valeur, sa date, son auteur et son instant")
    void invariants() {
        assertThatThrownBy(() -> new ValeurDeParametre(null, "c", "v", MARS, "a", Instant.EPOCH)).isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new ValeurDeParametre(MODULE, null, "v", MARS, "a", Instant.EPOCH)).isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new ValeurDeParametre(MODULE, "c", null, MARS, "a", Instant.EPOCH)).isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new ValeurDeParametre(MODULE, "c", "v", null, "a", Instant.EPOCH)).isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new ValeurDeParametre(MODULE, "c", "v", MARS, null, Instant.EPOCH)).isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new ValeurDeParametre(MODULE, "c", "v", MARS, "a", null)).isInstanceOf(ConfigurationInvalide.class);
        DescripteurDeModule module = DescripteurDeModule.declarer("sad", "1", java.util.Set.of(), java.util.Set.of("sad"), false)
                .avecParametres(ChampDeConfiguration.booleen("actif", true));
        assertThat(module.parametres().champs()).hasSize(1);
        assertThat(module.avecPermissions("x.y").avecReferentiels("r").avecConfiguration().parametres().champs()).hasSize(1);
    }
}
