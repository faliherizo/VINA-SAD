package ca.vinaitsolution.telesoin.infrastructure.route;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Optimiseur de routes VROOM (problème de tournées avec fenêtres horaires; critères 6.1, 6.2, 6.7; ADR-0062), sur la
 * matrice fournie : aucune adresse ni donnée de l'usager ne lui parvient — des indices, des durées, des compétences
 * numérotées. Un verrou devient une compétence que seul l'intervenant verrouillé tient. Éprouvé contre VROOM en
 * conteneur (bac à sable).
 */
public class OptimiseurVroom implements PlanDeRoutes.Optimiseur {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Duration DELAI = Duration.ofSeconds(60);
    /** Les compétences de verrou se numérotent au-delà des compétences ordinaires. */
    private static final int VERROU = 1_000_000;

    private final URI adresse;
    private final HttpClient client;

    public OptimiseurVroom(URI adresse, HttpClient client) {
        this.adresse = adresse;
        this.client = client;
    }

    @Override
    public PlanDeRoutes optimiser(ProblemeDeRoutes probleme, MatriceDeDeplacements matrice) {
        if (probleme.arrets().isEmpty() || probleme.ressources().isEmpty()) {
            return new PlanDeRoutes(List.of(), probleme.arrets().stream().map(arret ->
                    new PlanDeRoutes.NonAffectee(arret.occurrence(), probleme.raison(arret))).toList());
        }
        Instant origine = origine(probleme);
        JsonNode reponse = envoyer(requete(probleme, matrice, origine));
        return lire(probleme, reponse, origine);
    }

    private static Instant origine(ProblemeDeRoutes probleme) {
        Instant tot = probleme.ressources().stream().map(ProblemeDeRoutes.Ressource::debut).min(Instant::compareTo)
                .orElseThrow();
        Instant arretTot = probleme.arrets().stream().map(ProblemeDeRoutes.Arret::debut).min(Instant::compareTo)
                .orElseThrow();
        return tot.isBefore(arretTot) ? tot : arretTot;
    }

    private static long secondes(Instant origine, Instant instant) {
        return Math.max(0, Duration.between(origine, instant).toSeconds());
    }

    private static ObjectNode requete(ProblemeDeRoutes probleme, MatriceDeDeplacements matrice, Instant origine) {
        Map<IdentifiantValeur, Integer> numeros = new HashMap<>();
        ObjectNode racine = JSON.createObjectNode();
        ArrayNode vehicules = racine.putArray("vehicles");
        for (int rang = 0; rang < probleme.ressources().size(); rang++) {
            ProblemeDeRoutes.Ressource ressource = probleme.ressources().get(rang);
            ObjectNode vehicule = vehicules.addObject().put("id", rang).put("profile", "car")
                    .put("start_index", probleme.rangDuDepart(rang)).put("end_index", probleme.rangDuDepart(rang) + 1);
            vehicule.putArray("time_window").add(secondes(origine, ressource.debut()))
                    .add(secondes(origine, ressource.fin()));
            ArrayNode competences = vehicule.putArray("skills").add(VERROU + rang);
            ressource.competences().forEach(competence -> competences.add(numero(numeros, competence)));
        }
        ArrayNode travaux = racine.putArray("jobs");
        for (int rang = 0; rang < probleme.arrets().size(); rang++) {
            ProblemeDeRoutes.Arret arret = probleme.arrets().get(rang);
            ObjectNode travail = travaux.addObject().put("id", rang).put("location_index", probleme.rangDeLArret(rang))
                    .put("service", arret.duree().toSeconds()).put("priority", arret.priorite());
            travail.putArray("time_windows").addArray().add(secondes(origine, arret.debut()))
                    .add(secondes(origine, arret.fin()));
            ArrayNode competences = travail.putArray("skills");
            arret.competences().forEach(competence -> competences.add(numero(numeros, competence)));
            arret.verrou().ifPresent(verrou -> competences.add(VERROU + indice(probleme, verrou)));
        }
        ObjectNode voiture = racine.putObject("matrices").putObject("car");
        voiture.set("durations", tableau(matrice::duree, matrice.taille()));
        voiture.set("distances", tableau(matrice::distance, matrice.taille()));
        return racine;
    }

    private static int numero(Map<IdentifiantValeur, Integer> numeros, IdentifiantValeur competence) {
        return numeros.computeIfAbsent(competence, inconnue -> numeros.size() + 1);
    }

    /** Le rang de l'intervenant verrouillé : le problème garantit qu'il est l'une de ses ressources. */
    private static int indice(ProblemeDeRoutes probleme, String intervenant) {
        return probleme.ressources().stream().map(ProblemeDeRoutes.Ressource::intervenant).toList()
                .indexOf(intervenant);
    }

    private interface Valeur {
        long a(int de, int vers);
    }

    private static ArrayNode tableau(Valeur valeur, int taille) {
        ArrayNode lignes = JSON.createArrayNode();
        for (int de = 0; de < taille; de++) {
            ArrayNode ligne = lignes.addArray();
            for (int vers = 0; vers < taille; vers++) {
                long lue = valeur.a(de, vers);
                // VROOM attend des entiers sur 32 bits : un trajet impossible devient très long, jamais choisi.
                ligne.add(lue == MatriceDeDeplacements.INACCESSIBLE ? Integer.MAX_VALUE / 4 : lue);
            }
        }
        return lignes;
    }

    private JsonNode envoyer(ObjectNode requete) {
        try {
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(adresse).timeout(DELAI)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(requete))).build(),
                    HttpResponse.BodyHandlers.ofString());
            JsonNode corps = JSON.readTree(reponse.body());
            if (reponse.statusCode() != 200 || corps.path("code").asInt(-1) != 0) {
                // Un refus du moteur n'est pas la faute du répartiteur : l'écran dit que la planification automatique
                // manque et que la main reste ouverte (503); le code du moteur va au journal (US-635).
                throw new MoteurDeRoutesIndisponible("L'optimiseur de routes a refusé le problème : "
                        + corps.path("error").asString(String.valueOf(reponse.statusCode())));
            }
            return corps;
        } catch (IOException | JacksonException echec) {
            throw new MoteurDeRoutesIndisponible("L'optimiseur de routes ne répond pas.", echec);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Optimisation interrompue.", interrompu);
        }
    }

    private static PlanDeRoutes lire(ProblemeDeRoutes probleme, JsonNode reponse, Instant origine) {
        List<PlanDeRoutes.Route> routes = new ArrayList<>();
        for (JsonNode route : reponse.path("routes")) {
            ProblemeDeRoutes.Ressource ressource = probleme.ressources().get(route.get("vehicle").asInt());
            List<PlanDeRoutes.Etape> etapes = new ArrayList<>();
            long dureeCumulee = 0;
            long distanceCumulee = 0;
            long retourSecondes = 0;
            long retourMetres = 0;
            for (JsonNode etape : route.path("steps")) {
                long duree = etape.path("duration").asLong();
                long distance = etape.path("distance").asLong();
                String type = etape.path("type").asString();
                if ("job".equals(type)) {
                    ProblemeDeRoutes.Arret arret = probleme.arrets().get(etape.get("job").asInt());
                    Instant debut = origine.plusSeconds(etape.path("arrival").asLong()
                            + etape.path("waiting_time").asLong());
                    etapes.add(new PlanDeRoutes.Etape(arret.occurrence(), debut, debut.plus(arret.duree()),
                            duree - dureeCumulee, distance - distanceCumulee));
                } else if ("end".equals(type)) {
                    retourSecondes = duree - dureeCumulee;
                    retourMetres = distance - distanceCumulee;
                }
                dureeCumulee = duree;
                distanceCumulee = distance;
            }
            routes.add(new PlanDeRoutes.Route(ressource.intervenant(), etapes, retourSecondes, retourMetres));
        }
        List<PlanDeRoutes.NonAffectee> nonAffectees = new ArrayList<>();
        for (JsonNode laissee : reponse.path("unassigned")) {
            ProblemeDeRoutes.Arret arret = probleme.arrets().get(laissee.get("id").asInt());
            nonAffectees.add(new PlanDeRoutes.NonAffectee(arret.occurrence(), probleme.raison(arret)));
        }
        return new PlanDeRoutes(routes, nonAffectees);
    }
}
