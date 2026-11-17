package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Modèle de paramétrage et rapport d'application (DYN-06)")
class ModeleDeParametrageTest {

    @Test
    @DisplayName("un modèle porte un code lisible, un libellé, son auteur et sa date; ses listes ne sont jamais nulles")
    void invariants() {
        ModeleDeParametrage modele = new ModeleDeParametrage("est-du-quebec", " Est ", null, null, null, "e", Instant.EPOCH);
        assertThat(modele.libelle()).isEqualTo("Est");
        assertThat(modele.valeurs()).isEmpty();
        assertThat(modele.roles()).isEmpty();
        assertThat(modele.parametres()).isEmpty();
        assertThat(new ModeleDeParametrage.ValeurDeModele("t", "C", "L", null, null).attributs()).isEmpty();
        assertThat(new ModeleDeParametrage.RoleDeModele("R", "L", null).permissions()).isEmpty();

        assertThatThrownBy(() -> new ModeleDeParametrage("Est", "L", null, null, null, "e", Instant.EPOCH))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Code de modèle");
        assertThatThrownBy(() -> new ModeleDeParametrage(null, "L", null, null, null, "e", Instant.EPOCH))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ModeleDeParametrage("a".repeat(61), "L", null, null, null, "e", Instant.EPOCH))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ModeleDeParametrage("est", " ", null, null, null, "e", Instant.EPOCH))
                .hasMessageContaining("libellé");
        assertThatThrownBy(() -> new ModeleDeParametrage("est", null, null, null, null, "e", Instant.EPOCH))
                .hasMessageContaining("libellé");
        assertThatThrownBy(() -> new ModeleDeParametrage("est", "L", null, null, null, null, Instant.EPOCH))
                .hasMessageContaining("capturé");
        assertThatThrownBy(() -> new ModeleDeParametrage("est", "L", null, null, null, "e", null))
                .hasMessageContaining("capturé");
    }

    @Test
    @DisplayName("le rapport compte ses lignes par issue")
    void rapport() {
        RapportDApplication rapport = new RapportDApplication(new IdentifiantEtablissement("SQ-GIM"), "est", false,
                "e", Instant.EPOCH, List.of(
                        new RapportDApplication.Ligne("rôle", "A", RapportDApplication.Issue.AJOUTE, ""),
                        new RapportDApplication.Ligne("rôle", "B", RapportDApplication.Issue.REFUSE, "motif")));
        assertThat(rapport.nombre(RapportDApplication.Issue.AJOUTE)).isEqualTo(1);
        assertThat(rapport.nombre(RapportDApplication.Issue.ALIGNE)).isZero();
    }
}
