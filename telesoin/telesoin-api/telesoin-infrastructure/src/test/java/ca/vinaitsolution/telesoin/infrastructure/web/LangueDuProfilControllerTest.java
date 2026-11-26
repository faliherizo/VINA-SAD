package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil;
import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil.VueLangueDuProfil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée de la langue du profil transmet chaque geste au cas d'utilisation, sous le contexte de la session. */
@DisplayName("Point d'entrée de la langue du profil (critère 1.2, ADR-0120)")
class LangueDuProfilControllerTest {

    @Test
    @DisplayName("lire sa langue, la choisir; une demande vide passe au cas d'utilisation, qui la refuse")
    void gestes() {
        ChoisirLaLangueDuProfil choisir = mock(ChoisirLaLangueDuProfil.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("julie", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        VueLangueDuProfil aucune = new VueLangueDuProfil(null, List.of("en", "fr"));
        VueLangueDuProfil anglais = new VueLangueDuProfil("en", List.of("en", "fr"));
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(choisir.lire(contexte)).thenReturn(aucune);
        when(choisir.choisir(contexte, "en")).thenReturn(anglais);
        when(choisir.choisir(contexte, null)).thenReturn(aucune);
        LangueDuProfilController controleur = new LangueDuProfilController(choisir, fournisseur);

        assertThat(controleur.lire(requete)).isSameAs(aucune);
        assertThat(controleur.choisir(requete, new LangueDuProfilController.DemandeDeLangue("en"))).isSameAs(anglais);
        assertThat(controleur.choisir(requete, null)).isSameAs(aucune);
    }
}
