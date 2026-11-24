package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.ExporterLaMatriceDesRoles;
import ca.vinaitsolution.telesoin.application.identite.ExporterLaMatriceDesRoles.VueMatrice;
import ca.vinaitsolution.telesoin.application.identite.GererLaSeparationDesTaches;
import ca.vinaitsolution.telesoin.application.identite.GererLaSeparationDesTaches.VueIncompatibilite;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

/** Le point d'entrée de la séparation des tâches et de la matrice des rôles (critère 18.8, ADR-0082). */
@DisplayName("Point d'entrée de la séparation des tâches et de la matrice des rôles (critère 18.8, ADR-0082)")
class SeparationDesTachesControllerTest {

    private final GererLaSeparationDesTaches separation = mock(GererLaSeparationDesTaches.class);
    private final ExporterLaMatriceDesRoles matrice = mock(ExporterLaMatriceDesRoles.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("admin.gim",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final SeparationDesTachesController controleur =
            new SeparationDesTachesController(separation, matrice, fournisseur);

    @Test
    @DisplayName("liste, déclare et lève les incompatibilités au nom de qui agit")
    void incompatibilites() {
        VueIncompatibilite vue = new VueIncompatibilite("r-1", "a.b.c", "d.e.f", "Motif", "admin.gim", Instant.EPOCH);
        UUID id = UUID.randomUUID();
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(separation.lister(contexte)).thenReturn(List.of(vue));
        when(separation.declarer(contexte, new Paire("d.e.f", "a.b.c", "Motif"))).thenReturn(vue);

        assertThat(controleur.lister(requete)).containsExactly(vue);
        assertThat(controleur.declarer(requete, new SeparationDesTachesController.DemandeDIncompatibilite("d.e.f",
                "a.b.c", "Motif"))).isSameAs(vue);
        controleur.lever(requete, id);
        verify(separation).lever(contexte, id);
    }

    @Test
    @DisplayName("exporte la matrice en CSV téléchargeable, cellules neutralisées pour le tableur")
    void matriceEnCsv() throws Exception {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(matrice.exporter(contexte)).thenReturn(new VueMatrice(List.of("Module", "Permission", "ADMIN, départ"),
                List.of(List.of("identite", "identite.roles.administrer", "X"), List.of("x", "=formule", ""))));
        MockHttpServletResponse reponse = new MockHttpServletResponse();

        controleur.exporterLaMatrice(requete, reponse);

        assertThat(reponse.getContentType()).startsWith("text/csv");
        assertThat(reponse.getHeader("Content-Disposition")).contains("matrice-des-roles.csv");
        assertThat(reponse.getContentAsString()).isEqualTo("Module,Permission,\"ADMIN, départ\"\r\n"
                + "identite,identite.roles.administrer,X\r\nx,'=formule,\r\n");
    }
}
