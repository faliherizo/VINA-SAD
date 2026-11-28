package ca.vinaitsolution.telesoin.infrastructure.documents;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Le dialogue S3 d'un seau, simulé en mémoire pour les essais unitaires de l'adaptateur : dépôt conditionnel, lecture,
 * présence, effacement, liste par pages de deux clés au plus, état des versions. Il ne prétend pas être MinIO — le
 * contrat du port est rejoué contre MinIO par {@code EntrepotDeDocumentsSurMinioTest} — mais il éprouve la pagination
 * et chaque refus que le vrai stockage ne produit pas à la demande.
 */
final class SimulateurS3 implements AutoCloseable {

    static final String SEAU = "telesoin-documents";
    private static final int PAGE = 2;

    private final HttpServer serveur;
    private final TreeMap<String, byte[]> objets = new TreeMap<>();
    private final List<String> requetes = new ArrayList<>();
    private final Map<String, Integer> pannes = new ConcurrentHashMap<>();
    private volatile String versionnement = "<VersioningConfiguration xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"/>";

    SimulateurS3() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/", this::traiter);
        serveur.start();
    }

    URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    synchronized List<String> requetes() {
        return List.copyOf(requetes);
    }

    /** Le prochain appel dont la ligne (« GET /seau?… ») commence ainsi reçoit ce statut. */
    void panne(String ligne, int statut) {
        pannes.put(ligne, statut);
    }

    void versionnement(String corps) {
        versionnement = corps;
    }

    @Override
    public void close() {
        serveur.stop(0);
    }

    private synchronized void traiter(HttpExchange echange) throws IOException {
        URI uri = echange.getRequestURI();
        String ligne = echange.getRequestMethod() + " " + uri.getRawPath()
                + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        requetes.add(ligne + " " + echange.getRequestHeaders().getFirst("Authorization"));
        byte[] corps = echange.getRequestBody().readAllBytes();
        for (Map.Entry<String, Integer> panne : pannes.entrySet()) {
            if (ligne.startsWith(panne.getKey())) {
                pannes.remove(panne.getKey());
                repondre(echange, panne.getValue(), panne.getValue() == 200 ? "<illisible" : "");
                return;
            }
        }
        String chemin = uri.getPath();
        if (!chemin.startsWith("/" + SEAU)) {
            repondre(echange, 404, "<Error><Code>NoSuchBucket</Code></Error>");
            return;
        }
        String cle = chemin.substring(SEAU.length() + 1).replaceFirst("^/", "");
        if (cle.isEmpty()) {
            seau(echange, parametres(uri.getRawQuery()));
            return;
        }
        objet(echange, cle, corps);
    }

    private void seau(HttpExchange echange, Map<String, String> parametres) throws IOException {
        if (parametres.containsKey("versioning")) {
            repondre(echange, 200, versionnement);
            return;
        }
        String prefixe = parametres.getOrDefault("prefix", "");
        List<String> cles = objets.keySet().stream().filter(cle -> cle.startsWith(prefixe))
                .filter(cle -> cle.compareTo(parametres.getOrDefault("continuation-token", "")) > 0).toList();
        StringBuilder page = new StringBuilder("<ListBucketResult>");
        cles.stream().limit(PAGE).forEach(cle -> page.append("<Contents><Key>").append(cle).append("</Key></Contents>"));
        boolean tronquee = cles.size() > PAGE;
        page.append("<IsTruncated>").append(tronquee).append("</IsTruncated>");
        if (tronquee) {
            page.append("<NextContinuationToken>").append(cles.get(PAGE - 1)).append("</NextContinuationToken>");
        }
        repondre(echange, 200, page.append("</ListBucketResult>").toString());
    }

    private void objet(HttpExchange echange, String cle, byte[] corps) throws IOException {
        switch (echange.getRequestMethod()) {
            case "PUT" -> {
                if (objets.containsKey(cle) && "*".equals(echange.getRequestHeaders().getFirst("If-None-Match"))) {
                    repondre(echange, 412, "");
                    return;
                }
                objets.put(cle, corps);
                repondre(echange, 200, "");
            }
            case "GET" -> {
                byte[] contenu = objets.get(cle);
                if (contenu == null) {
                    repondre(echange, 404, "<Error><Code>NoSuchKey</Code></Error>");
                    return;
                }
                echange.sendResponseHeaders(200, contenu.length == 0 ? -1 : contenu.length);
                echange.getResponseBody().write(contenu);
                echange.close();
            }
            case "HEAD" -> repondre(echange, objets.containsKey(cle) ? 200 : 404, "");
            case "DELETE" -> {
                objets.remove(cle);
                repondre(echange, 204, "");
            }
            default -> repondre(echange, 405, "");
        }
    }

    private static Map<String, String> parametres(String requete) {
        Map<String, String> parametres = new HashMap<>();
        if (requete == null) {
            return parametres;
        }
        for (String paire : requete.split("&")) {
            String[] morceaux = paire.split("=", 2);
            parametres.put(morceaux[0], morceaux.length > 1 ? URLDecoder.decode(morceaux[1], StandardCharsets.UTF_8) : "");
        }
        return parametres;
    }

    private static void repondre(HttpExchange echange, int statut, String corps) throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        boolean sansCorps = octets.length == 0 || "HEAD".equals(echange.getRequestMethod());
        echange.sendResponseHeaders(statut, sansCorps ? -1 : octets.length);
        if (!sansCorps) {
            echange.getResponseBody().write(octets);
        }
        echange.close();
    }
}
