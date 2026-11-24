package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPieces;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/** Le point d'entrée des pièces ouvertes aux partenaires transmet chaque geste et sert le contenu sans cache (ADR-0080). */
@DisplayName("Point d'entrée des pièces ouvertes aux partenaires (critères 8.2, 8.4, ADR-0080)")
class PiecesPartageesControllerTest {

    @Test
    @DisplayName("partager, retirer, lire au mandat et au portail; le téléchargement est une pièce jointe non mise en cache")
    void gestes() {
        PartagerLesPieces partager = mock(PartagerLesPieces.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        UUID piece = UUID.randomUUID();
        PartagerLesPieces.VuePartagesDuMandat vue = new PartagerLesPieces.VuePartagesDuMandat("m-1", List.of(),
                List.of());
        List<PartagerLesPieces.VuePartage> auPortail = List.of();
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(partager.duMandat(contexte, "m-1")).thenReturn(vue);
        when(partager.partager(contexte, "m-1", piece)).thenReturn(vue);
        when(partager.retirer(contexte, "m-1", "p-1", "Plus utile")).thenReturn(vue);
        when(partager.auPortail(contexte)).thenReturn(auPortail);
        when(partager.telecharger(contexte, "p-1")).thenReturn(new PiecesPourLesPartenaires.Contenu(
                "ordonnance é.pdf", "application/pdf", "%PDF".getBytes(StandardCharsets.UTF_8)));
        PiecesPartageesController controleur = new PiecesPartageesController(partager, fournisseur);

        assertThat(controleur.duMandat(requete, "m-1")).isSameAs(vue);
        assertThat(controleur.partager(requete, "m-1", new PiecesPartageesController.DemandePartage(piece)))
                .isSameAs(vue);
        assertThat(controleur.retirer(requete, "m-1", "p-1",
                new PiecesPartageesController.DemandeRetraitDuPartage("Plus utile"))).isSameAs(vue);
        assertThat(controleur.auPortail(requete)).isSameAs(auPortail);
        ResponseEntity<byte[]> reponse = controleur.telecharger(requete, "p-1");
        assertThat(reponse.getBody()).isEqualTo("%PDF".getBytes(StandardCharsets.UTF_8));
        assertThat(reponse.getHeaders().getContentType()).hasToString("application/pdf");
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).startsWith("attachment")
                .contains("filename*=UTF-8''ordonnance%20%C3%A9.pdf");
        assertThat(reponse.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(reponse.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    }
}
