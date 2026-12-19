package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simulateur de la plateforme VHP et de son émetteur de jetons, aux formes JSON de {@code plateforme-contrat} (module
 * {@code ActivationsDto}, {@code ManifesteDto}, résultat de l'enregistrement). Il n'accepte l'API qu'avec un jeton qu'il
 * a émis, pour la portée que l'adresse exige : un adaptateur qui demanderait une portée trop large ou trop étroite
 * échoue ici comme en production.
 */
public final class SimulateurPlateformeVhp implements AutoCloseable {

    public enum Panne { AUCUNE, SERVEUR_EN_PANNE, LENTE, ILLISIBLE, AUTRE_MODULE, SANS_ETAT, CORPS_VIDE, REDIRECTION,
        DECOUVERTE_ILLISIBLE, JETON_REFUSE, JETON_VIDE, JETONS_REVOQUES, RESULTAT_INCONNU }

    public static final String CLIENT = "vhp-sad-api";
    public static final String SECRET = "secret-d-essai";

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ROYAUME = "/realms/vhp";
    private static final String SERVICE = "/api/v1/service/";

    private final HttpServer serveur;
    private final Set<LocataireVhp> actifs = ConcurrentHashMap.newKeySet();
    private final Map<String, String> porteesParJeton = new ConcurrentHashMap<>();
    private final AtomicInteger jetonsEmis = new AtomicInteger();
    private final AtomicInteger lectures = new AtomicInteger();
    private volatile Panne panne = Panne.AUCUNE;
    private volatile JsonNode manifeste;

    public SimulateurPlateformeVhp() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException portIndisponible) {
            throw new UncheckedIOException(portIndisponible);
        }
        serveur.setExecutor(Executors.newCachedThreadPool(tache -> {
            Thread fil = new Thread(tache, "simulateur-vhp");
            fil.setDaemon(true);
            return fil;
        }));
        serveur.createContext(ROYAUME + "/.well-known/openid-configuration", this::decouverte);
        serveur.createContext(ROYAUME + "/protocol/openid-connect/token", this::jeton);
        serveur.createContext(SERVICE, this::service);
        serveur.start();
    }

    public URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    public URI emetteur() {
        return adresse().resolve(ROYAUME);
    }

    public AccesPlateformeVhp acces() {
        return new AccesPlateformeVhp(adresse(), emetteur(), "SAD",
                new AccesPlateformeVhp.ClientDeService(CLIENT, SECRET));
    }

    public void activer(LocataireVhp locataire) {
        actifs.add(locataire);
    }

    public void desactiver(LocataireVhp locataire) {
        actifs.remove(locataire);
    }

    public void panne(Panne laquelle) {
        panne = laquelle;
    }

    /** Les jetons déjà émis ne valent plus rien, comme après un redémarrage de l'émetteur; les prochains valent. */
    public void revoquerLesJetonsEmis() {
        porteesParJeton.clear();
    }

    public int jetonsEmis() {
        return jetonsEmis.get();
    }

    public int lectures() {
        return lectures.get();
    }

    /** Le manifeste au catalogue, tel qu'il a été reçu; {@code null} s'il n'y en a aucun. */
    public JsonNode manifeste() {
        return manifeste;
    }

    private void decouverte(HttpExchange echange) throws IOException {
        if (panne == Panne.DECOUVERTE_ILLISIBLE) {
            repondre(echange, 200, Map.of("issuer", "https://ailleurs.exemple"));
            return;
        }
        repondre(echange, 200, Map.of("issuer", emetteur().toString(),
                "authorization_endpoint", emetteur() + "/protocol/openid-connect/auth",
                "token_endpoint", emetteur() + "/protocol/openid-connect/token",
                "jwks_uri", emetteur() + "/protocol/openid-connect/certs"));
    }

    private void jeton(HttpExchange echange) throws IOException {
        String formulaire = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String attendu = "Basic " + Base64.getEncoder()
                .encodeToString((CLIENT + ":" + SECRET).getBytes(StandardCharsets.UTF_8));
        if (panne == Panne.JETON_REFUSE || !attendu.equals(echange.getRequestHeaders().getFirst("Authorization"))
                || !"client_credentials".equals(champ(formulaire, "grant_type"))) {
            repondre(echange, 401, Map.of("error", "invalid_client"));
            return;
        }
        if (panne == Panne.JETON_VIDE) {
            repondre(echange, 200, Map.of("token_type", "Bearer"));
            return;
        }
        String valeur = "jeton-" + jetonsEmis.incrementAndGet();
        porteesParJeton.put(valeur, champ(formulaire, "scope"));
        repondre(echange, 200, Map.of("access_token", valeur, "token_type", "Bearer", "expires_in", 300));
    }

    private static String champ(String formulaire, String nom) {
        return Arrays.stream(formulaire.split("&")).filter(paire -> paire.startsWith(nom + "="))
                .map(paire -> URLDecoder.decode(paire.substring(nom.length() + 1), StandardCharsets.UTF_8))
                .findFirst().orElse("");
    }

    private void service(HttpExchange echange) throws IOException {
        boolean publication = "PUT".equals(echange.getRequestMethod());
        String autorisation = echange.getRequestHeaders().getFirst("Authorization");
        String portee = autorisation == null ? null
                : porteesParJeton.get(autorisation.replaceFirst("^Bearer ", ""));
        if (panne == Panne.JETONS_REVOQUES || portee == null) {
            repondre(echange, 401, Map.of("status", 401));
            return;
        }
        if (!portee.equals(publication ? "vhp.plateforme.manifeste" : "vhp.plateforme.activations")) {
            repondre(echange, 403, Map.of("status", 403));
            return;
        }
        if (!enPanne(echange)) {
            if (publication) {
                enregistrer(echange);
            } else {
                etat(echange);
            }
        }
    }

    /** Rend la panne en cours, s'il y en a une; vrai si la réponse est partie. */
    private boolean enPanne(HttpExchange echange) throws IOException {
        switch (panne) {
            case SERVEUR_EN_PANNE -> repondre(echange, 503, Map.of("status", 503));
            case LENTE -> {
                attendre();
                repondre(echange, 200, Map.of("module", "SAD", "moduleActif", true));
            }
            case ILLISIBLE -> {
                echange.getResponseHeaders().add("Content-Type", "text/html");
                echange.sendResponseHeaders(200, 0);
                echange.getResponseBody().write("<html>entretien</html>".getBytes(StandardCharsets.UTF_8));
                echange.close();
            }
            case AUTRE_MODULE -> repondre(echange, 200, Map.of("module", "GMF", "moduleActif", true));
            case SANS_ETAT -> repondre(echange, 200, Map.of("module", "SAD", "moduleActif", "true"));
            case RESULTAT_INCONNU -> repondre(echange, 200, Map.of("resultat", "PEUT_ETRE"));
            case CORPS_VIDE -> {
                echange.sendResponseHeaders(200, -1);
                echange.close();
            }
            case REDIRECTION -> {
                echange.getResponseHeaders().add("Location", adresse() + "/ailleurs");
                echange.sendResponseHeaders(302, -1);
                echange.close();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void attendre() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException arret) {
            Thread.currentThread().interrupt();
        }
    }

    /** {@code GET /api/v1/service/locataires/{id}/modules/{module}}. */
    private void etat(HttpExchange echange) throws IOException {
        lectures.incrementAndGet();
        String[] segments = echange.getRequestURI().getPath().substring(SERVICE.length()).split("/");
        boolean actif = "SAD".equals(segments[3]) && actifs.stream().anyMatch(tenant ->
                tenant.toString().equals(segments[1]));
        repondre(echange, 200, Map.of("module", segments[3], "moduleActif", actif,
                "fonctionnalites", actif ? List.of("SAD.RAPPORTS") : List.of()));
    }

    /** {@code PUT /api/v1/service/modules/{module}/manifeste}. */
    private void enregistrer(HttpExchange echange) throws IOException {
        JsonNode recu = JSON.readTree(echange.getRequestBody());
        String module = echange.getRequestURI().getPath().substring(SERVICE.length()).split("/")[1];
        if (!module.equals(recu.path("code").asString()) || !recu.path("parametres").isArray()) {
            repondre(echange, 422, Map.of("status", 422));
            return;
        }
        boolean anterieur = manifeste != null && Arrays.compare(version(recu), version(manifeste)) < 0;
        if (!anterieur) {
            manifeste = recu;
        }
        repondre(echange, 200, Map.of("resultat", anterieur ? "IGNORE_ANTERIEUR" : "ENREGISTRE"));
    }

    private static int[] version(JsonNode declare) {
        return Arrays.stream(declare.path("version").asString().split("\\.")).mapToInt(Integer::parseInt).toArray();
    }

    private static void repondre(HttpExchange echange, int statut, Object corps) throws IOException {
        byte[] octets = JSON.writeValueAsBytes(corps);
        echange.getResponseHeaders().add("Content-Type", "application/json");
        echange.sendResponseHeaders(statut, octets.length);
        echange.getResponseBody().write(octets);
        echange.close();
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
