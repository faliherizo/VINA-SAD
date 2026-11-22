package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** Le point d'entrée refuse, avant tout, un fichier absent, vide ou illisible (critère 3.7, ADR-0061). */
@DisplayName("Point d'entrée des pièces jointes — fichier reçu (ADR-0061)")
class PiecesJointesControllerTest {

    private final PiecesJointesController controleur = new PiecesJointesController(mock(JoindreAuDossier.class),
            mock(FournisseurContexte.class));
    private final HttpServletRequest requete = mock(HttpServletRequest.class);

    @Test
    @DisplayName("aucun fichier, ou un fichier vide : refusé en disant qu'aucun fichier n'est reçu")
    void absentOuVide() {
        assertThatThrownBy(() -> controleur.deposer(requete, UUID.randomUUID(), UUID.randomUUID(), "Titre", null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Aucun fichier");
        assertThatThrownBy(() -> controleur.deposer(requete, UUID.randomUUID(), UUID.randomUUID(), "Titre",
                new MockMultipartFile("fichier", new byte[0]))).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un fichier illisible : refusé en invitant à réessayer")
    void illisible() {
        MockMultipartFile illisible = new MockMultipartFile("fichier", "resume.pdf", "application/pdf", new byte[] {1}) {
            @Override
            public byte[] getBytes() throws IOException {
                throw new IOException("flux interrompu");
            }
        };
        assertThatThrownBy(() -> controleur.deposer(requete, UUID.randomUUID(), UUID.randomUUID(), "Titre", illisible))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Réessayez");
    }
}
