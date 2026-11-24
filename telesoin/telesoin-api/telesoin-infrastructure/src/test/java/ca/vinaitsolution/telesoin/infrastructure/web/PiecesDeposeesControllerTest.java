package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires.VueDepot;
import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires.VueDepotsDuMandat;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

/** Le point d'entrée des pièces déposées par les partenaires transmet chaque geste, sans cache (critère 8.4, ADR-0089). */
@DisplayName("Point d'entrée des pièces déposées par les partenaires (critère 8.4, ADR-0089)")
class PiecesDeposeesControllerTest {

    private final PiecesDeposeesParLesPartenaires depots = mock(PiecesDeposeesParLesPartenaires.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("julie",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final PiecesDeposeesController controleur = new PiecesDeposeesController(depots, fournisseur);
    private final byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.UTF_8);

    @Test
    @DisplayName("déposer (nom et type déclarés transmis) et lire au portail; lire, télécharger, accepter, refuser")
    void gestes() {
        List<VueDepot> mesDepots = List.of();
        VueDepotsDuMandat file = new VueDepotsDuMandat("m-1", List.of(), List.of());
        UUID categorie = UUID.randomUUID();
        PiecesDeposeesParLesPartenaires.VueAcceptation acceptation = new PiecesDeposeesParLesPartenaires
                .VueAcceptation("p-1", "NON_ANALYSE", file);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(depots.mesDepots(contexte)).thenReturn(mesDepots);
        when(depots.duMandat(contexte, "m-1")).thenReturn(file);
        when(depots.telecharger(contexte, "m-1", "d-1")).thenReturn(new PiecesPourLesPartenaires.Contenu(
                "rapport é.pdf", "application/pdf", pdf));
        when(depots.accepter(contexte, "m-1", "d-1", categorie)).thenReturn(acceptation);
        when(depots.refuser(contexte, "m-1", "d-1", "Illisible")).thenReturn(file);

        assertThat(controleur.mesDepots(requete)).isSameAs(mesDepots);
        assertThat(controleur.duMandat(requete, "m-1")).isSameAs(file);
        assertThat(controleur.accepter(requete, "m-1", "d-1",
                new PiecesDeposeesController.DemandeAcceptation(categorie))).isSameAs(acceptation);
        assertThat(controleur.refuser(requete, "m-1", "d-1", new PiecesDeposeesController.DemandeRefus("Illisible")))
                .isSameAs(file);
        ResponseEntity<byte[]> reponse = controleur.telecharger(requete, "m-1", "d-1");
        assertThat(reponse.getBody()).isEqualTo(pdf);
        assertThat(reponse.getHeaders().getContentType()).hasToString("application/pdf");
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).startsWith("attachment")
                .contains("filename*=UTF-8''rapport%20%C3%A9.pdf");
        assertThat(reponse.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(reponse.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    @DisplayName("le fichier déposé arrive avec son nom et son type déclarés; vide ou illisible, il est refusé")
    void depot() {
        List<VueDepot> mesDepots = List.of();
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        ArgumentCaptor<PiecesDeposeesParLesPartenaires.CommandeDepot> commande =
                ArgumentCaptor.forClass(PiecesDeposeesParLesPartenaires.CommandeDepot.class);
        when(depots.deposer(eq(contexte), eq("m-1"), commande.capture())).thenReturn(mesDepots);
        assertThat(controleur.deposer(requete, "m-1", "Rapport",
                new MockMultipartFile("fichier", "../rapport.pdf", "application/pdf", pdf))).isSameAs(mesDepots);
        assertThat(commande.getValue().titre()).isEqualTo("Rapport");
        assertThat(commande.getValue().nomDuFichier()).isEqualTo("../rapport.pdf");
        assertThat(commande.getValue().typeDeclare()).isEqualTo("application/pdf");
        assertThat(commande.getValue().contenu()).isEqualTo(pdf);

        assertThatThrownBy(() -> controleur.deposer(requete, "m-1", "Rapport", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> controleur.deposer(requete, "m-1", "Rapport",
                new MockMultipartFile("fichier", new byte[0]))).isInstanceOf(RegleMetierViolee.class);
        MockMultipartFile illisible = new MockMultipartFile("fichier", "rapport.pdf", "application/pdf", pdf) {
            @Override
            public byte[] getBytes() throws IOException {
                throw new IOException("flux interrompu");
            }
        };
        assertThatThrownBy(() -> controleur.deposer(requete, "m-1", "Rapport", illisible))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas pu être lu");
    }
}
