package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueLibelle;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueSurcharge;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/** Le point d'entrée des libellés transmet chaque geste au cas d'utilisation, sous le contexte de la requête. */
@DisplayName("Point d'entrée des libellés de l'interface (critère 1.2, ADR-0087)")
class LibellesDeLInterfaceControllerTest {

    private static final String MENU = "navigation.administration.libelle";

    @Test
    @DisplayName("lister, lire l'historique, surcharger, revenir au livré, lire les libellés effectifs")
    void gestes() {
        GererLesLibellesDeLInterface gerer = mock(GererLesLibellesDeLInterface.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("admin", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        List<VueLibelle> liste = List.of(new VueLibelle(MENU, List.of()));
        VueSurcharge gestion = new VueSurcharge(MENU, "fr", "Gestion", "admin", Instant.EPOCH);
        VueSurcharge retour = new VueSurcharge(MENU, "fr", null, "admin", Instant.EPOCH);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(gerer.lister(contexte, "admin")).thenReturn(liste);
        when(gerer.historique(contexte, MENU)).thenReturn(List.of(gestion));
        when(gerer.surcharger(contexte, MENU, "fr", "Gestion")).thenReturn(gestion);
        when(gerer.surcharger(contexte, MENU, "fr", null)).thenReturn(retour);
        when(gerer.retablir(contexte, MENU, "fr")).thenReturn(retour);
        when(gerer.effectifs(contexte, "en-US")).thenReturn(Map.of(MENU, "Administration"));
        LibellesDeLInterfaceController controleur = new LibellesDeLInterfaceController(gerer, fournisseur);

        assertThat(controleur.lister(requete, "admin")).isSameAs(liste);
        assertThat(controleur.historique(requete, MENU)).containsExactly(gestion);
        assertThat(controleur.surcharger(requete, MENU, "fr",
                new LibellesDeLInterfaceController.DemandeDeLibelle("Gestion"))).isSameAs(gestion);
        assertThat(controleur.surcharger(requete, MENU, "fr", null)).isSameAs(retour);
        assertThat(controleur.retablir(requete, MENU, "fr")).isSameAs(retour);
        ResponseEntity<Map<String, String>> effectifs = controleur.effectifs(requete, "en-US");
        assertThat(effectifs.getBody()).containsEntry(MENU, "Administration");
        assertThat(effectifs.getHeaders().getCacheControl()).contains("no-cache", "private");
        assertThat(effectifs.getHeaders().getVary()).contains("Accept-Language");
        String empreinte = effectifs.getHeaders().getETag();
        assertThat(empreinte).startsWith("W/\"");
        assertThat(controleur.effectifs(requete, "en-US").getHeaders().getETag()).isEqualTo(empreinte);
        when(gerer.effectifs(contexte, "en-US")).thenReturn(Map.of(MENU, "Settings"));
        assertThat(controleur.effectifs(requete, "en-US").getHeaders().getETag()).isNotEqualTo(empreinte);
    }

    @Test
    @DisplayName("avant la connexion : les libellés de l'écran, revalidés par empreinte, selon la seule langue")
    void avantConnexion() {
        GererLesLibellesDeLInterface gerer = mock(GererLesLibellesDeLInterface.class);
        when(gerer.avantConnexion("en")).thenReturn(Map.of("ecran.connexion.identifiant", "Username"));
        LibellesDeLInterfaceController controleur = new LibellesDeLInterfaceController(gerer,
                mock(FournisseurContexte.class));

        ResponseEntity<Map<String, String>> livres = controleur.avantConnexion("en");

        assertThat(livres.getBody()).containsEntry("ecran.connexion.identifiant", "Username");
        assertThat(livres.getHeaders().getCacheControl()).contains("no-cache").doesNotContain("private");
        assertThat(livres.getHeaders().getVary()).containsExactly("Accept-Language");
        assertThat(livres.getHeaders().getETag()).startsWith("W/\"");
    }

    @Test
    @DisplayName("sans l'algorithme exigé de la plateforme, l'empreinte le dit plutôt que d'en rendre une fausse")
    void algorithmeAbsent() {
        assertThatThrownBy(() -> LibellesDeLInterfaceController.condense("INCONNU", "x"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("SHA-256");
    }
}
