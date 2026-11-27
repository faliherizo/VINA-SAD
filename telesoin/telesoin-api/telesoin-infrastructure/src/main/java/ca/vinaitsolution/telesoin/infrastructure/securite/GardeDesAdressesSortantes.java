package ca.vinaitsolution.telesoin.infrastructure.securite;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Garde des appels sortants vers une adresse qu'un utilisateur a choisie (SSRF; OWASP API7:2023; plan TI-SSRF-01 à
 * 03; ADR-0145).
 *
 * <p>L'émetteur d'un fournisseur d'identités est saisi à l'écran d'exploitation, et la plateforme le joint : la
 * découverte, les clefs et l'échange du code partent vers l'adresse saisie, puis vers celles que la découverte
 * désigne. Sans garde, qui saisit l'émetteur fait joindre par le serveur n'importe quelle adresse de son réseau —
 * l'actionneur sur la boucle locale, le service de métadonnées du nuage ({@code 169.254.169.254}), la base, un
 * service interne — et en lit la réponse dans le refus. La règle du domaine (HTTPS, sauf sur la machine elle-même)
 * ne suffit pas : elle admet {@code http://127.0.0.1:<port>} pour les essais, et toute adresse interne en HTTPS.
 *
 * <p>Deux mesures, posées sur le client HTTP lui-même pour qu'aucun appel n'y échappe :
 *
 * <ul>
 *   <li>chaque requête est refusée si l'hôte se résout en une adresse <strong>non publique</strong> (bouclage,
 *       « toute adresse », lien local, privée RFC 1918, partagée RFC 6598, unique locale IPv6, multidiffusion);</li>
 *   <li>les <strong>redirections ne sont pas suivies</strong> : une redirection vers une adresse interne contournerait
 *       la vérification faite sur la première.</li>
 * </ul>
 *
 * <p>Risque résiduel nommé : entre la vérification et la connexion, le nom est résolu une seconde fois (rebinding
 * DNS). Le pare-feu sortant de l'hébergement (seuls les fournisseurs déclarés) reste la seconde ligne.
 */
public final class GardeDesAdressesSortantes implements ClientHttpRequestInterceptor {

    /** Résolution d'un nom d'hôte, injectée pour que les essais ne dépendent d'aucun DNS. */
    @FunctionalInterface
    public interface Resolution {
        InetAddress[] adresses(String hote) throws UnknownHostException;
    }

    /** Une adresse sortante refusée : elle remonte comme un fournisseur injoignable, sans rien en dire de plus. */
    public static final class AdresseSortanteRefusee extends IOException {

        AdresseSortanteRefusee(String motif) {
            super(motif);
        }
    }

    private final boolean reseauxInternesPermis;
    private final Resolution resolution;

    /**
     * @param reseauxInternesPermis vrai seulement en développement et en essai, où les fournisseurs simulés tournent
     *                              sur la machine elle-même
     */
    public GardeDesAdressesSortantes(boolean reseauxInternesPermis, Resolution resolution) {
        this.reseauxInternesPermis = reseauxInternesPermis;
        this.resolution = resolution;
    }

    /**
     * Le client HTTP des appels vers des adresses choisies par un utilisateur : délai borné, aucune redirection
     * suivie, garde à chaque requête.
     */
    public static RestClient client(Duration delai, boolean reseauxInternesPermis) {
        return client(delai, new GardeDesAdressesSortantes(reseauxInternesPermis, InetAddress::getAllByName));
    }

    static RestClient client(Duration delai, GardeDesAdressesSortantes garde) {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory() {
            @Override
            protected void prepareConnection(HttpURLConnection connexion, String methode) throws IOException {
                super.prepareConnection(connexion, methode);
                connexion.setInstanceFollowRedirects(false);
            }
        };
        fabrique.setConnectTimeout((int) delai.toMillis());
        fabrique.setReadTimeout((int) delai.toMillis());
        return RestClient.builder().requestFactory(fabrique).requestInterceptor(garde).build();
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest requete, byte[] corps, ClientHttpRequestExecution execution)
            throws IOException {
        verifier(requete.getURI());
        return execution.execute(requete, corps);
    }

    void verifier(URI adresse) throws AdresseSortanteRefusee {
        if (reseauxInternesPermis) {
            return;
        }
        String hote = adresse.getHost();
        if (hote == null || hote.isBlank()) {
            throw new AdresseSortanteRefusee("Adresse sortante sans hôte.");
        }
        InetAddress[] resolues;
        try {
            resolues = resolution.adresses(hote);
        } catch (UnknownHostException inconnu) {
            throw new AdresseSortanteRefusee("Hôte inconnu.");
        }
        for (InetAddress resolue : resolues) {
            if (nonPublique(resolue)) {
                throw new AdresseSortanteRefusee("Adresse sortante non publique refusée.");
            }
        }
    }

    static boolean nonPublique(InetAddress adresse) {
        byte[] octets = adresse.getAddress();
        boolean partageeRfc6598 = octets.length == 4 && (octets[0] & 0xff) == 100 && (octets[1] & 0xc0) == 64;
        boolean uniqueLocale = octets.length == 16 && (octets[0] & 0xfe) == 0xfc;
        return adresse.isLoopbackAddress() || adresse.isAnyLocalAddress() || adresse.isLinkLocalAddress()
                || adresse.isSiteLocalAddress() || adresse.isMulticastAddress() || partageeRfc6598 || uniqueLocale;
    }
}
