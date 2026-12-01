package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des heures autorisées transmet la lecture et l'inscription, pour l'usager du chemin (ADR-0174). */
@DisplayName("Point d'entrée des heures autorisées CES/AAD (addenda 1, Q27; ADR-0174)")
class HeuresAutoriseesControllerTest {

    private final GererLesHeuresAutorisees heures = mock(GererLesHeuresAutorisees.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final HeuresAutoriseesController controleur = new HeuresAutoriseesController(heures, fournisseur);

    @Test
    @DisplayName("lire et inscrire, pour l'usager nommé au chemin")
    void gestes() {
        UUID usager = UUID.randomUUID();
        GererLesHeuresAutorisees.VueHeuresAutorisees vue = new GererLesHeuresAutorisees.VueHeuresAutorisees(
                usager.toString(), List.of(), List.of());
        GererLesHeuresAutorisees.CommandeAutorisation commande = new GererLesHeuresAutorisees.CommandeAutorisation(
                new BigDecimal("12"), Periodicite.SEMAINE, UUID.randomUUID(), null, LocalDate.of(2026, 11, 2), null,
                LocalDate.of(2026, 10, 28), null, null);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(heures.consulter(contexte, new IdentifiantUsager(usager))).thenReturn(vue);
        when(heures.autoriser(contexte, new IdentifiantUsager(usager), commande)).thenReturn(vue);

        assertThat(controleur.consulter(requete, usager)).isSameAs(vue);
        assertThat(controleur.autoriser(requete, usager, commande)).isSameAs(vue);
    }
}
