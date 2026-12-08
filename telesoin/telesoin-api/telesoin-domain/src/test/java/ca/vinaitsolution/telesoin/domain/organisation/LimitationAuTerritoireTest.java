package ca.vinaitsolution.telesoin.domain.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** QR-06, US-600 : l'accès au dossier limité au territoire, en plus de l'équipe, sur réglage. */
@DisplayName("Accès au dossier limité au territoire (US-600, ADR-0197)")
class LimitationAuTerritoireTest {

    private static final LimitationAuTerritoire ALLUMEE = new LimitationAuTerritoire(true);
    private static final Set<String> COTE_ET_ROCHER = Set.of("COTE-DE-GASPE", "ROCHER-PERCE");

    @Test
    @DisplayName("éteinte, le réglage par défaut, elle n'ouvre ni ne ferme rien")
    void eteinte() {
        assertThat(LimitationAuTerritoire.ETEINTE.active()).isFalse();
        assertThat(LimitationAuTerritoire.ETEINTE.admet(Set.of(), Optional.of("HAUTE-GASPESIE"))).isTrue();
        assertThatCode(() -> LimitationAuTerritoire.ETEINTE.exiger(COTE_ET_ROCHER, Optional.of("HAUTE-GASPESIE")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("allumée, l'usager d'un de ses territoires se lit; celui d'un autre territoire est refusé, motif dit")
    void allumee() {
        assertThat(ALLUMEE.admet(COTE_ET_ROCHER, Optional.of("ROCHER-PERCE"))).isTrue();
        assertThatCode(() -> ALLUMEE.exiger(COTE_ET_ROCHER, Optional.of("COTE-DE-GASPE"))).doesNotThrowAnyException();

        assertThat(ALLUMEE.admet(COTE_ET_ROCHER, Optional.of("HAUTE-GASPESIE"))).isFalse();
        assertThatThrownBy(() -> ALLUMEE.exiger(COTE_ET_ROCHER, Optional.of("HAUTE-GASPESIE")))
                .isInstanceOf(AccesRefuse.class)
                .satisfies(refus -> assertThat(((AccesRefuse) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.organisation.usager-reside-hors-de-vos-territoires"));
    }

    @Test
    @DisplayName("allumée, l'usager sans territoire reste lisible par son équipe")
    void usagerSansTerritoire() {
        assertThat(ALLUMEE.admet(COTE_ET_ROCHER, Optional.empty())).isTrue();
        assertThat(ALLUMEE.admet(Set.of(), Optional.empty())).isTrue();
    }

    @Test
    @DisplayName("allumée, l'intervenant que rien ne situe ne lit aucun dossier rattaché, et le refus dit quoi corriger")
    void intervenantSansTerritoire() {
        assertThat(ALLUMEE.admet(Set.of(), Optional.of("COTE-DE-GASPE"))).isFalse();
        assertThatThrownBy(() -> ALLUMEE.exiger(Set.of(), Optional.of("COTE-DE-GASPE")))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("port d'attache")
                .satisfies(refus -> assertThat(((AccesRefuse) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.organisation.aucun-territoire-ne-vous-situe"));
    }
}
