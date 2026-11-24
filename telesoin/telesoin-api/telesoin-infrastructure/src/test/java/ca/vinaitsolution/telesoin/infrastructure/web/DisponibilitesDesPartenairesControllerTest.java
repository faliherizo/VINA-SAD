package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.DisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des disponibilités des partenaires transmet la déclaration et les lectures (ADR-0077). */
@DisplayName("Point d'entrée des disponibilités des partenaires (critère 8.4, ADR-0077)")
class DisponibilitesDesPartenairesControllerTest {

    @Test
    @DisplayName("la déclaration part avec sa période, ses places et sa précision; les deux lectures aussi")
    void declarerEtLire() {
        DisponibilitesDesPartenaires disponibilites = mock(DisponibilitesDesPartenaires.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("julie", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        LocalDate lundi = LocalDate.of(2026, 11, 23);
        DisponibilitesDesPartenaires.VueDisponibilites vue = mock(DisponibilitesDesPartenaires.VueDisponibilites.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(disponibilites.declarer(contexte, new DisponibilitesDesPartenaires.CommandeDisponibilite(lundi,
                lundi.plusDays(6), 3, "Jour"))).thenReturn(vue);
        when(disponibilites.mesDisponibilites(contexte)).thenReturn(vue);
        when(disponibilites.duPartenaire(contexte, "p-1")).thenReturn(vue);
        DisponibilitesDesPartenairesController controleur = new DisponibilitesDesPartenairesController(disponibilites,
                fournisseur);

        assertThat(controleur.declarer(requete, new DisponibilitesDesPartenairesController.DemandeDisponibilite(lundi,
                lundi.plusDays(6), 3, "Jour"))).isSameAs(vue);
        assertThat(controleur.mesDisponibilites(requete)).isSameAs(vue);
        assertThat(controleur.duPartenaire(requete, "p-1")).isSameAs(vue);
    }
}
