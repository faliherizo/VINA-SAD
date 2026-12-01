package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée du milieu de vie transmet la lecture et la déclaration, pour l'usager du chemin (ADR-0172). */
@DisplayName("Point d'entrée du milieu de vie (addenda 1, Q15; ADR-0172)")
class MilieuDeVieControllerTest {

    private final GererLeMilieuDeVie milieux = mock(GererLeMilieuDeVie.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final MilieuDeVieController controleur = new MilieuDeVieController(milieux, fournisseur);

    @Test
    @DisplayName("lire et déclarer, pour l'usager nommé au chemin")
    void gestes() {
        UUID usager = UUID.randomUUID();
        GererLeMilieuDeVie.VueMilieuxDeVie vue = new GererLeMilieuDeVie.VueMilieuxDeVie(usager.toString(), null,
                List.of(), List.of());
        GererLeMilieuDeVie.CommandeMilieu commande = new GererLeMilieuDeVie.CommandeMilieu(UUID.randomUUID(), null,
                null, "12, rue des Érables", LocalDate.of(2026, 11, 2));
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(milieux.consulter(contexte, new IdentifiantUsager(usager))).thenReturn(vue);
        when(milieux.declarer(contexte, new IdentifiantUsager(usager), commande)).thenReturn(vue);

        assertThat(controleur.consulter(requete, usager)).isSameAs(vue);
        assertThat(controleur.declarer(requete, usager, commande)).isSameAs(vue);
    }
}
