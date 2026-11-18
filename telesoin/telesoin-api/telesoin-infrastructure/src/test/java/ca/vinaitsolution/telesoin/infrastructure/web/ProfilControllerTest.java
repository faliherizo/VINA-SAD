package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.io.IOException;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

/**
 * Ce que les essais HTTP ne savent pas provoquer : un envoi reçu en entier, mais illisible au
 * moment de le lire (flux coupé, fichier temporaire disparu).
 */
@DisplayName("Profils — envoi de photo illisible")
class ProfilControllerTest {

    @Test
    @DisplayName("un fichier illisible est refusé avec un message qui invite à réessayer, sans rien enregistrer")
    void fichierIllisible() {
        MultipartFile illisible = (MultipartFile) Proxy.newProxyInstance(MultipartFile.class.getClassLoader(),
                new Class<?>[] {MultipartFile.class}, (proxy, methode, arguments) -> switch (methode.getName()) {
                    case "isEmpty" -> false;
                    case "getBytes" -> throw new IOException("flux interrompu");
                    default -> throw new UnsupportedOperationException(methode.getName());
                });
        // Aucune dépendance : le refus doit survenir avant tout appel au cas d'utilisation.
        ProfilController controleur = new ProfilController(null, null, null);

        assertThatThrownBy(() -> controleur.deposerLaPhoto(null, illisible))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Réessayez");
    }
}
