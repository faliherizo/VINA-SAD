package ca.vinaitsolution.telesoin.domain.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.tenant.PreparationDeLEtablissement.Constats;
import ca.vinaitsolution.telesoin.domain.tenant.PreparationDeLEtablissement.PointDePreparation;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** US-550 (DYN-SA-01 à DYN-SA-05, ADR-0148) — la liste de préparation d'un établissement. */
class PreparationDeLEtablissementTest {

    @Test
    @DisplayName("cinq points dans l'ordre : contrat, administrateur, contacts requis; modules, fédération recommandés")
    void points() {
        PreparationDeLEtablissement preparation = PreparationDeLEtablissement.evaluer(EtatDuTenant.EN_PREPARATION,
                new Constats(false, false, false, false, false));

        assertThat(preparation.points()).extracting(PointDePreparation::cle).containsExactly(
                "contrat", "administrateur", "contacts", "modules", "federation");
        assertThat(preparation.points()).extracting(PointDePreparation::requis)
                .containsExactly(true, true, true, false, false);
        assertThat(preparation.estPrete()).isFalse();
        assertThat(preparation.manquants()).containsExactly("contrat", "administrateur", "contacts");
        assertThat(preparation.attendLaMiseEnService()).isTrue();
    }

    @Test
    @DisplayName("prête dès que les points requis sont faits, même sans les recommandés")
    void preteSansLesRecommandes() {
        PreparationDeLEtablissement preparation = PreparationDeLEtablissement.evaluer(EtatDuTenant.EN_PREPARATION,
                new Constats(true, true, true, false, false));

        assertThat(preparation.estPrete()).isTrue();
        assertThat(preparation.manquants()).isEmpty();
        assertThat(preparation.points()).filteredOn(point -> !point.fait()).extracting(PointDePreparation::cle)
                .containsExactly("modules", "federation");
    }

    @Test
    @DisplayName("chaque constat se reporte à son point")
    void constatsReportes() {
        PreparationDeLEtablissement preparation = PreparationDeLEtablissement.evaluer(EtatDuTenant.ACTIF,
                new Constats(true, false, true, true, true));

        assertThat(preparation.points()).extracting(PointDePreparation::fait)
                .containsExactly(true, false, true, true, true);
        assertThat(preparation.manquants()).containsExactly("administrateur");
        assertThat(preparation.estPrete()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = EtatDuTenant.class, names = "EN_PREPARATION", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("seul un établissement en préparation attend sa mise en service")
    void horsPreparation(EtatDuTenant etat) {
        assertThat(PreparationDeLEtablissement.evaluer(etat, new Constats(true, true, true, true, true))
                .attendLaMiseEnService()).isFalse();
    }

    @Test
    @DisplayName("porte un état, et sa liste ne se modifie plus")
    void invariantes() {
        assertThatThrownBy(() -> new PreparationDeLEtablissement(null, List.of())).isInstanceOf(NullPointerException.class);
        PreparationDeLEtablissement preparation = PreparationDeLEtablissement.evaluer(EtatDuTenant.ACTIF,
                new Constats(true, true, true, true, true));
        assertThatThrownBy(() -> preparation.points().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
