package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import javax.net.ssl.SSLParameters;

/**
 * Ce que la configuration exige d'un service interne auto-hébergé — coffre de clés, entrepôt de documents (ADR-0161) :
 * chaque réglage nommé présent, une adresse en TLS, et un client HTTP qui ne fait confiance qu'à l'autorité déclarée,
 * nom du serveur vérifié (Devis 16.9, ADR-0131). Un réglage manquant fait refuser le démarrage en nommant la propriété
 * et sa variable d'environnement : c'est ce que l'exploitation doit corriger.
 */
final class ServicesInternesEnTls {

    private static final Duration CONNEXION = Duration.ofSeconds(10);

    private ServicesInternesEnTls() {
    }

    /** Un réglage obligatoire, sans ses blancs; manquant, le démarrage est refusé et la propriété nommée. */
    static String exiger(String valeur, String propriete, String variable, String fournisseur) {
        if (estVide(valeur)) {
            throw manquant(propriete, variable, fournisseur);
        }
        return valeur.strip();
    }

    /** Le refus de démarrer qui nomme le réglage manquant et sa variable d'environnement. */
    static IllegalStateException manquant(String propriete, String variable, String fournisseur) {
        return new IllegalStateException("Démarrage refusé : %s exige %s (variable %s)."
                .formatted(fournisseur, propriete, variable));
    }

    static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    static boolean tousVides(String... valeurs) {
        return Arrays.stream(valeurs).allMatch(ServicesInternesEnTls::estVide);
    }

    /** L'adresse du service, en TLS seulement : un lien interne en clair est refusé (Devis 16.9). */
    static URI adresseEnTls(String adresse, String propriete, String fournisseur) {
        URI uri = URI.create(adresse);
        if (!"https".equals(uri.getScheme())) {
            throw new IllegalStateException("Démarrage refusé : %s se joint en TLS — %s doit commencer par « https:// »."
                    .formatted(fournisseur, propriete));
        }
        return uri;
    }

    /** Un client HTTP/1.1 qui ne fait confiance qu'à l'autorité de ce fichier PEM, TLS 1.2 au plus bas. */
    static HttpClient client(String autorite) {
        SSLParameters parametres = new SSLParameters();
        parametres.setProtocols(AutoriteDesLiensInternes.PROTOCOLES.toArray(String[]::new));
        parametres.setEndpointIdentificationAlgorithm(AutoriteDesLiensInternes.VERIFICATION_DU_NOM);
        return HttpClient.newBuilder().connectTimeout(CONNEXION).followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .sslContext(AutoriteDesLiensInternes.depuis(Path.of(autorite)).contexte())
                .sslParameters(parametres).build();
    }
}
