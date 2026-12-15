package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import java.net.URI;
import java.util.Objects;
import java.util.Set;

/**
 * Où joindre la plateforme VHP, et sous quelle identité (US-639, ADR-0271).
 *
 * @param plateforme l'adresse de {@code plateforme-api}
 * @param emetteur   l'émetteur OIDC des jetons de service : le royaume {@code vhp}
 * @param module     le code du module que ce client déclare : {@code SAD}
 * @param client     le compte de service du module
 */
public record AccesPlateformeVhp(URI plateforme, URI emetteur, String module, ClientDeService client) {

    private static final Set<String> MACHINE_ELLE_MEME = Set.of("localhost", "127.0.0.1", "[::1]");

    /** Le compte de service du module, et le secret que l'exploitation pose dans l'environnement. */
    public record ClientDeService(String identifiant, String secret) {

        public ClientDeService {
            if (identifiant == null || identifiant.isBlank() || secret == null || secret.isBlank()) {
                throw new IllegalArgumentException("Le compte de service VHP exige un identifiant et un secret.");
            }
        }

        /** Le secret n'est jamais écrit : un enregistrement se retrouve tôt ou tard dans un journal. */
        @Override
        public String toString() {
            return identifiant + " (secret masqué)";
        }
    }

    public AccesPlateformeVhp {
        exigerChiffree(plateforme);
        exigerChiffree(emetteur);
        if (module == null || module.isBlank()) {
            throw new IllegalArgumentException("Le code du module VHP est absent.");
        }
        Objects.requireNonNull(client, "client");
    }

    /*
     * Le secret et le jeton voyagent vers ces adresses : HTTPS, sauf sur la machine elle-même, pour les essais. La
     * même règle vaut pour les adresses que la découverte désigne (MetadonneesOidc).
     */
    private static void exigerChiffree(URI adresse) {
        Objects.requireNonNull(adresse, "adresse");
        boolean locale = "http".equals(adresse.getScheme()) && adresse.getHost() != null
                && MACHINE_ELLE_MEME.contains(adresse.getHost());
        boolean chiffree = "https".equals(adresse.getScheme()) && adresse.getHost() != null;
        if (!locale && !chiffree) {
            throw new IllegalArgumentException("Adresse VHP refusée, HTTPS attendu : " + adresse);
        }
    }
}
