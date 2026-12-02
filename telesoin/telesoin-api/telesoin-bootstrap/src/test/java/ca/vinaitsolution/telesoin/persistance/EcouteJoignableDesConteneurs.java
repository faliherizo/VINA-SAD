package ca.vinaitsolution.telesoin.persistance;

import java.util.Locale;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * Adresse d'écoute du serveur d'essai quand un conteneur doit le joindre par {@code host.docker.internal}
 * ({@code host-gateway}).
 *
 * <p>Les essais écoutent d'ordinaire sur la seule boucle locale ({@code config/application.properties}) : sous
 * macOS, une écoute sur toutes les adresses laisse un autre programme se lier au même port sur 127.0.0.1 et
 * détourner le client d'essai. Docker Desktop (macOS, Windows) achemine {@code host-gateway} vers la boucle locale
 * de l'hôte : l'écoute restreinte y suffit. Le moteur Docker de Linux, lui — celui de la chaîne de livraison —,
 * fait arriver le conteneur par l'interface du pont ({@code docker0}, 172.17.0.1) : un serveur lié à 127.0.0.1 y
 * refuse la connexion, et l'essai attend en vain. Sous Linux, l'écoute se fait donc sur toutes les adresses; la
 * collision que la boucle locale prévient n'y existe pas, Linux refusant de lier 127.0.0.1 à un port déjà écouté
 * sur toutes les adresses, même avec {@code SO_REUSEADDR}.
 */
public final class EcouteJoignableDesConteneurs {

    private EcouteJoignableDesConteneurs() {
    }

    /** Inscrit {@code server.address} pour la classe d'essai qui l'appelle depuis son {@code @DynamicPropertySource}. */
    public static void inscrire(DynamicPropertyRegistry registre) {
        registre.add("server.address", () -> adresse(System.getProperty("os.name", "")));
    }

    static String adresse(String systeme) {
        return systeme.toLowerCase(Locale.ROOT).startsWith("linux") ? "0.0.0.0" : "127.0.0.1";
    }
}
