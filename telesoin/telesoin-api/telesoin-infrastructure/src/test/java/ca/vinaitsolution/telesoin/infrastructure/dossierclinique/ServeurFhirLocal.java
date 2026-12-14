package ca.vinaitsolution.telesoin.infrastructure.dossierclinique;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Un serveur FHIR R4 local, en doublure de l'annuaire du DCI (US-651) : il tient quelques patients fictifs et répond à
 * {@code GET /Patient?name=} (sans égard à la casse ni aux accents, comme HAPI FHIR) et à
 * {@code GET /Patient?identifier=} (numéro exact) par un {@code Bundle} {@code searchset}.
 */
final class ServeurFhirLocal implements AutoCloseable {

    /** Un patient fictif : identifiant JHN, nom de famille, prénom, naissance. */
    record Patient(String nam, String nom, String prenom, String naissance) {

        String enJson() {
            return """
                    {"resource":{"resourceType":"Patient",
                      "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"%s"}],
                      "name":[{"use":"official","family":"%s","given":["%s"]}],
                      "birthDate":"%s"}}""".formatted(nam, nom, prenom, naissance);
        }
    }

    private final HttpServer serveur;
    private final List<Patient> patients;

    ServeurFhirLocal(List<Patient> patients) {
        this.patients = List.copyOf(patients);
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        serveur.createContext("/Patient", this::repondre);
        serveur.start();
    }

    String adresse() {
        return "http://127.0.0.1:" + serveur.getAddress().getPort();
    }

    private void repondre(HttpExchange echange) throws IOException {
        String requete = echange.getRequestURI().getRawQuery();
        String[] parametre = requete == null ? new String[] {"", ""} : requete.split("=", 2);
        String valeur = URLDecoder.decode(parametre.length > 1 ? parametre[1] : "", StandardCharsets.UTF_8);
        List<Patient> trouves = patients.stream().filter(patient -> switch (parametre[0]) {
            case "identifier" -> patient.nam().equals(valeur);
            case "name" -> Arrays.asList(patient.nom(), patient.prenom()).stream()
                    .anyMatch(nom -> simplifie(nom).contains(simplifie(valeur)));
            default -> false;
        }).toList();
        byte[] corps = ("{\"resourceType\":\"Bundle\",\"type\":\"searchset\",\"entry\":["
                + trouves.stream().map(Patient::enJson).collect(Collectors.joining(",")) + "]}")
                .getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/fhir+json");
        echange.sendResponseHeaders(200, corps.length);
        echange.getResponseBody().write(corps);
        echange.close();
    }

    private static String simplifie(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
