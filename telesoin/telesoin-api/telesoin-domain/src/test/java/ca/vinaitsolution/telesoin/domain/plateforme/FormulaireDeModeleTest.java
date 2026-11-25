package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ApplicabiliteDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.SectionDeModele;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Formulaire d'un modèle de paramétrage : relecture d'une capture ancienne, copie figée (DYN-06, US-453)")
class FormulaireDeModeleTest {

    @Test
    @DisplayName("une capture antérieure, relue sans définition enrichie, n'a ni section ni validation ni restriction")
    void captureAnterieure() {
        FormulaireDeModele relu = new FormulaireDeModele("VISITE", "Visite", "USAGER", null, null, null, null, null);
        assertThat(relu).isEqualTo(new FormulaireDeModele("VISITE", "Visite", "USAGER", List.of(), null));
        assertThat(new ApplicabiliteDeModele(null, null, null, null, null, null)).as("rien n'est restreint")
                .isEqualTo(new ApplicabiliteDeModele(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of()));
    }

    @Test
    @DisplayName("le modèle garde sa copie : modifier la source ne change pas ce qui a été capturé")
    void copieFigee() {
        List<SectionDeModele> sections = new ArrayList<>(List.of(new SectionDeModele("S1", "Plaies", true, 3)));
        Set<String> roles = new HashSet<>(Set.of("INFIRMIERE"));
        FormulaireDeModele modele = new FormulaireDeModele("VISITE", "Visite", "USAGER", List.of(), null, sections,
                List.of(), new ApplicabiliteDeModele(Set.of(), roles, Set.of(), Set.of(), Set.of(), Set.of()));
        sections.clear();
        roles.clear();
        assertThat(modele.sections()).hasSize(1);
        assertThat(modele.applicabilite().roles()).containsExactly("INFIRMIERE");
        assertThatThrownBy(() -> modele.sections().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
