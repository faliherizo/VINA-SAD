package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée de la fusion transmet le dossier et la page au cas d'utilisation (US-637, ADR-0243). */
@DisplayName("Point d'entrée de la fusion d'un dossier (US-637)")
class FusionDuDossierControllerTest {

    @Test
    @DisplayName("la fusion et la vue regroupée passent telles quelles au cas d'utilisation")
    void lectures() {
        ConsulterLaFusionDuDossier fusion = mock(ConsulterLaFusionDuDossier.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("commis", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        UUID dossier = UUID.randomUUID();
        ConsulterLaFusionDuDossier.VueFusion vue = mock(ConsulterLaFusionDuDossier.VueFusion.class);
        Page<ConsulterLaFusionDuDossier.VueElementRegroupe> page = new Page<>(List.of(), 2, 10, 0);
        when(fusion.fusion(contexte, new IdentifiantUsager(dossier))).thenReturn(vue);
        when(fusion.vueRegroupee(contexte, new IdentifiantUsager(dossier), new Pagination(2, 10))).thenReturn(page);
        FusionDuDossierController controleur = new FusionDuDossierController(fusion, fournisseur);

        assertThat(controleur.fusion(requete, dossier)).isSameAs(vue);
        assertThat(controleur.vueRegroupee(requete, dossier, 2, 10)).isSameAs(page);
    }
}
