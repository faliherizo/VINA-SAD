package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.io.IOException;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

/**
 * Ce que les essais HTTP ne savent pas provoquer : un fichier d'usagers reçu en entier, mais
 * illisible au moment de le lire (flux coupé, fichier temporaire du conteneur disparu).
 */
@DisplayName("Registre des usagers — import d'un fichier illisible")
class RegistreUsagersControllerTest {

    @Test
    @DisplayName("un fichier illisible est refusé avec un message qui invite à réessayer, sans rien importer")
    void fichierIllisible() {
        MultipartFile illisible = (MultipartFile) Proxy.newProxyInstance(MultipartFile.class.getClassLoader(),
                new Class<?>[] {MultipartFile.class}, (proxy, methode, arguments) -> switch (methode.getName()) {
                    case "isEmpty" -> false;
                    case "getSize" -> 128L;
                    case "getBytes" -> throw new IOException("flux interrompu");
                    default -> throw new UnsupportedOperationException(methode.getName());
                });
        // Aucune dépendance : le refus doit survenir avant tout appel au cas d'utilisation. Et il
        // doit dire quoi faire — une erreur technique brute laisserait croire le fichier en cause.
        RegistreUsagersController controleur = new RegistreUsagersController(null, null);

        assertThatThrownBy(() -> controleur.importer(null, illisible))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Le fichier n'a pas pu être lu. Réessayez.");
    }
}
