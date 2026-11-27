package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critères 4.9 et 6.8 du Devis (ADR-0118) : une composition sans module de formulaires n'en emporte ni n'en reçoit. */
@DisplayName("Formulaires de terrain d'une composition sans le module (critères 4.9 et 6.8)")
class FormulairesDeTerrainTest {

    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.terrain",
            new IdentifiantEtablissement("ICI"), Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
            Set.of(SynchroniserLesSaisies.SYNCHRONISER));
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(UUID.randomUUID());

    @Test
    @DisplayName("aucun formulaire ne s'applique à l'usager visité")
    void aucunApplicable() {
        assertThat(FormulairesDeTerrain.AUCUN.applicables(INTERVENANTE, JEANNE)).isEmpty();
    }

    @Test
    @DisplayName("ADR-0143 : aucune valeur du dossier n'est emportée par un branchement qui ne la lit pas")
    void aucunPreremplissage() {
        FormulaireDeTournee emporte = new FormulaireDeTournee("CHUTES", 1, "Chutes", true, List.of());

        assertThat(FormulairesDeTerrain.AUCUN.preremplissages(INTERVENANTE, JEANNE, List.of(emporte),
                Instant.parse("2027-03-01T15:00:00Z"))).isEmpty();
    }

    @Test
    @DisplayName("une fiche remplie hors ligne est refusée, avec le motif lisible par l'intervenante")
    void remplissageRefuse() {
        SaisieDeFormulaire fiche = new SaisieDeFormulaire("CHUTES", 1, Map.of("Q1", "OUI"));

        assertThatThrownBy(() -> FormulairesDeTerrain.AUCUN.remplir(INTERVENANTE, JEANNE, fiche,
                Instant.parse("2027-03-01T15:00:00Z")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Les formulaires ne sont pas offerts dans votre établissement.");
    }
}
