package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Empreinte d'environnement d'une base (Devis 16.12, ADR-0086)")
class EmpreinteDEnvironnementTest {

    private static final UUID IDENTIFIANT = UUID.fromString("8d3c1c43-6a43-4c8e-9a51-2b7e0f1c0a01");
    private static final Instant LE = Instant.parse("2027-03-02T17:00:00Z");

    private static EmpreinteDEnvironnement base(NatureDEnvironnement nature) {
        return EmpreinteDEnvironnement.auPremierDemarrage(nature, IDENTIFIANT, LE);
    }

    @Test
    @DisplayName("au premier démarrage, la base prend la nature déclarée, son identifiant et l'instant")
    void premierDemarrage() {
        EmpreinteDEnvironnement empreinte = base(NatureDEnvironnement.FORMATION);

        assertThat(empreinte.nature()).isEqualTo(NatureDEnvironnement.FORMATION);
        assertThat(empreinte.identifiant()).isEqualTo(IDENTIFIANT);
        assertThat(empreinte.estampilleeLe()).isEqualTo(LE);
        assertThat(empreinte.origine()).isEqualTo(EmpreinteDEnvironnement.PREMIER_DEMARRAGE);
    }

    @Test
    @DisplayName("une empreinte est complète : aucun de ses éléments ne manque")
    void complete() {
        assertThatThrownBy(() -> new EmpreinteDEnvironnement(null, IDENTIFIANT, LE, "x"))
                .hasMessage("nature");
        assertThatThrownBy(() -> new EmpreinteDEnvironnement(NatureDEnvironnement.TEST, null, LE, "x"))
                .hasMessage("identifiant");
        assertThatThrownBy(() -> new EmpreinteDEnvironnement(NatureDEnvironnement.TEST, IDENTIFIANT, null, "x"))
                .hasMessage("estampilleeLe");
        assertThatThrownBy(() -> new EmpreinteDEnvironnement(NatureDEnvironnement.TEST, IDENTIFIANT, LE, null))
                .hasMessage("origine");
    }

    @ParameterizedTest(name = "base {0}, instance {1}")
    @CsvSource({"PRODUCTION, PRODUCTION", "TEST, TEST", "FORMATION, TEST", "TEST, FORMATION",
        "DEVELOPPEMENT, FORMATION", "FORMATION, DEVELOPPEMENT"})
    @DisplayName("une instance démarre sur une base du même côté de la production")
    void admise(NatureDEnvironnement baseDe, NatureDEnvironnement instance) {
        assertThatCode(() -> base(baseDe).admettre(instance)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "instance {0}")
    @EnumSource(value = NatureDEnvironnement.class, names = "PRODUCTION", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("une base de production restaurée hors de la production refuse l'instance, et dit quoi faire")
    void productionHorsDeLaProduction(NatureDEnvironnement instance) {
        assertThatThrownBy(() -> base(NatureDEnvironnement.PRODUCTION).admettre(instance))
                .isInstanceOf(BaseDeProductionHorsDeLaProduction.class)
                .isInstanceOf(EnvironnementIncompatible.class)
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("« " + instance.libelle() + " »")
                .hasMessageContaining("empreinte d'une base de production (" + IDENTIFIANT)
                .hasMessageContaining("anonymiser")
                .hasMessageContaining("19_environnements_de_test_et_de_formation.md");
    }

    @ParameterizedTest(name = "base {0}")
    @EnumSource(value = NatureDEnvironnement.class, names = "PRODUCTION", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("une instance de production refuse une base qui n'est pas de production, et dit quoi faire")
    void horsProductionEnProduction(NatureDEnvironnement baseDe) {
        assertThatThrownBy(() -> base(baseDe).admettre(NatureDEnvironnement.PRODUCTION))
                .isInstanceOf(BaseHorsProductionEnProduction.class)
                .hasMessageContaining("empreinte d'une base de " + baseDe.libelle() + " (" + IDENTIFIANT)
                .hasMessageContaining("TELESOIN_BD_URL");
    }

    @Test
    @DisplayName("une base qui a perdu son empreinte est refusée, avec la procédure à suivre")
    void disparue() {
        assertThat(new EmpreinteDisparue())
                .isInstanceOf(EnvironnementIncompatible.class)
                .hasMessageContaining("n'a plus d'empreinte")
                .hasMessageContaining("19_environnements_de_test_et_de_formation.md");
    }

    @ParameterizedTest(name = "« {0} » → {1}")
    @CsvSource({"production, PRODUCTION", "PRODUCTION, PRODUCTION", "test, TEST", "recette, TEST",
        "' Formation ', FORMATION", "developpement, DEVELOPPEMENT", "Développement, DEVELOPPEMENT"})
    @DisplayName("la nature déclarée se lit sans égard à la casse ni aux accents; « recette » est le test")
    void declaree(String valeur, NatureDEnvironnement attendue) {
        assertThat(NatureDEnvironnement.declaree(valeur)).isEqualTo(attendue);
    }

    @ParameterizedTest(name = "« {0} »")
    @NullAndEmptySource
    @ValueSource(strings = {"prod", "preproduction", "   "})
    @DisplayName("une nature inconnue est refusée, jamais devinée")
    void inconnue(String valeur) {
        assertThatThrownBy(() -> NatureDEnvironnement.declaree(valeur))
                .isInstanceOf(NatureDEnvironnementInconnue.class)
                .hasMessageContaining("« " + valeur + " »")
                .hasMessageContaining("production, recette (ou test), formation, developpement");
    }

    @Test
    @DisplayName("seule la production est la production")
    void production() {
        assertThat(NatureDEnvironnement.PRODUCTION.estProduction()).isTrue();
        assertThat(NatureDEnvironnement.TEST.estProduction()).isFalse();
        assertThat(NatureDEnvironnement.DEVELOPPEMENT.libelle()).isEqualTo("développement");
    }
}
