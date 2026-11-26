package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

/**
 * Critère 19.13 (ADR-0128) — ce que les essais HTTP sur la vraie base ne savent pas provoquer : un fichier vide, trop
 * lourd ou illisible au moment de le lire est refusé avant tout appel au cas d'utilisation.
 */
@DisplayName("Import de démarrage — frontière HTTP (critère 19.13, ADR-0128)")
class ImportDeDemarrageControllerTest {

    private static MultipartFile fichier(boolean vide, long taille, boolean illisible) {
        return (MultipartFile) Proxy.newProxyInstance(MultipartFile.class.getClassLoader(),
                new Class<?>[] {MultipartFile.class}, (proxy, methode, arguments) -> switch (methode.getName()) {
                    case "isEmpty" -> vide;
                    case "getSize" -> taille;
                    case "getBytes" -> {
                        if (illisible) {
                            throw new IOException("flux interrompu");
                        }
                        yield new byte[0];
                    }
                    default -> throw new UnsupportedOperationException(methode.getName());
                });
    }

    @Test
    @DisplayName("vide, trop lourd ou illisible : refusé avec ce qu'il faut faire, sans rien simuler ni exécuter")
    void refusALaFrontiere() {
        // Aucun cas d'utilisation : le refus survient avant tout appel.
        ImportDeDemarrageController controleur = new ImportDeDemarrageController(null, new FournisseurContexte(null) {
            @Override
            public ContexteAutorisation depuis(HttpServletRequest requete) {
                return new ContexteAutorisation("admin", IdentifiantEtablissement.capitaleNationale(), Set.of(),
                        Set.of(Role.ROLE_TS_ADMINISTRATION));
            }
        });

        assertThatThrownBy(() -> controleur.simuler(null, fichier(true, 0, false)))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Le fichier reçu est vide.");
        assertThatThrownBy(() -> controleur.executer(null, fichier(false, 4L * 1024 * 1024 + 1, false)))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Le fichier dépasse 4 Mo : découpez la reprise en lots.");
        assertThatThrownBy(() -> controleur.simuler(null, fichier(false, 128, true)))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Le fichier n'a pas pu être lu. Réessayez.");
    }

    @Test
    @DisplayName("l'empreinte est le SHA-256 hexadécimal du contenu reçu")
    void empreinte() {
        assertThat(ImportDeDemarrageController.empreinte(new byte[0]))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        assertThat(ImportDeDemarrageController.empreinte("abc".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
