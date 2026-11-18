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
        ModeleDeParametrage modele = new ModeleDeParametrage("est-du-quebec", " Est ", null, null, null, null, null, "e", Instant.EPOCH);
        assertThat(modele.libelle()).isEqualTo("Est");
        assertThat(modele.valeurs()).isEmpty();
        assertThat(modele.roles()).isEmpty();
        assertThat(modele.parametres()).isEmpty();
        assertThat(new ModeleDeParametrage.ValeurDeModele("t", "C", "L", null, null).attributs()).isEmpty();
        assertThat(new ModeleDeParametrage.RoleDeModele("R", "L", null).permissions()).isEmpty();

        assertThatThrownBy(() -> new ModeleDeParametrage("Est", "L", null, null, null, null, null, "e", Instant.EPOCH))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Code de modèle");
        assertThatThrownBy(() -> new ModeleDeParametrage(null, "L", null, null, null, null, null, "e", Instant.EPOCH))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ModeleDeParametrage("a".repeat(61), "L", null, null, null, null, null, "e", Instant.EPOCH))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ModeleDeParametrage("est", " ", null, null, null, null, null, "e", Instant.EPOCH))
                .hasMessageContaining("libellé");
        assertThatThrownBy(() -> new ModeleDeParametrage("est", null, null, null, null, null, null, "e", Instant.EPOCH))
                .hasMessageContaining("libellé");
        assertThatThrownBy(() -> new ModeleDeParametrage("est", "L", null, null, null, null, null, null, Instant.EPOCH))
                .hasMessageContaining("capturé");
        assertThatThrownBy(() -> new ModeleDeParametrage("est", "L", null, null, null, null, null, "e", null))
                .hasMessageContaining("capturé");
    }

    @Test
    @DisplayName("un modèle capturé avant les formulaires et les cycles se relit sans eux; leurs listes ne sont jamais nulles")
    void formulairesEtCycles() {
        ModeleDeParametrage ancien = new ModeleDeParametrage("est", "Est", null, null, null, null, null, "e", Instant.EPOCH);
        assertThat(ancien.formulaires()).isEmpty();
        assertThat(ancien.cycles()).isEmpty();

        FormulaireDeModele.QuestionDeModele question = new FormulaireDeModele.QuestionDeModele("Q1", "Douleur?", null,
                "OUI_NON", null, true, new FormulaireDeModele.ConditionDeModele("Q0", null));
        FormulaireDeModele formulaire = new FormulaireDeModele("SUIVI", "Suivi", "USAGER", List.of(question), null);
        assertThat(question.options()).isEmpty();
        assertThat(question.condition().valeurs()).isEmpty();
        assertThat(new FormulaireDeModele("VIDE", "Vide", "USAGER", null, null).questions()).isEmpty();
        assertThat(new FormulaireDeModele.ConditionDeModele("Q0", List.of("OUI")).valeurs()).containsExactly("OUI");
        assertThat(new FormulaireDeModele.QuestionDeModele("Q2", "Choix", null, "CHOIX_UNIQUE",
                List.of(new FormulaireDeModele.OptionDeModele("A", "a")), false, null).options()).hasSize(1);

        ModeleDeParametrage complet = new ModeleDeParametrage("est", "Est", null, null, null, List.of(formulaire),
                List.of(new CycleDeModele("tache", null)), "e", Instant.EPOCH);
        assertThat(complet.formulaires()).containsExactly(formulaire);
        assertThat(complet.cycles()).extracting(CycleDeModele::objet).containsExactly("tache");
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
