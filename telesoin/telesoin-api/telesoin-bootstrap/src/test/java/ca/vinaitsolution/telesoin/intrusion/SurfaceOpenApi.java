package ca.vinaitsolution.telesoin.intrusion;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpMethod;

/**
 * La surface d'attaque de l'API, lue dans la description OpenAPI que l'API sert elle-même (US-540, ADR-0145).
 *
 * <p>L'inventaire suit le code : une adresse ajoutée demain entre dans le balayage sans que personne n'ait à l'y
 * inscrire, et une adresse qui manquerait à la description manquerait aussi aux intégrateurs — ce que
 * {@code verifier-ui.sh} (adresses orphelines) relève déjà de l'autre côté.
 */
final class SurfaceOpenApi {

    /** Où vit un paramètre de l'opération. */
    enum Emplacement { CHEMIN, REQUETE, ENTETE }

    record Parametre(String nom, Emplacement emplacement, JsonNode schema, boolean requis) {
    }

    /**
     * Une opération : verbe, gabarit d'adresse, paramètres, et schéma du corps (résolu) s'il y en a un.
     *
     * @param typeDuCorps {@code application/json}, {@code multipart/form-data}, autre, ou {@code null} sans corps
     */
    record Operation(HttpMethod methode, String chemin, List<Parametre> parametres, JsonNode corps,
                     String typeDuCorps) {

        boolean ecrit() {
            return !HttpMethod.GET.equals(methode) && !HttpMethod.HEAD.equals(methode);
        }

        List<Parametre> du(Emplacement emplacement) {
            return parametres.stream().filter(parametre -> parametre.emplacement() == emplacement).toList();
        }

        @Override
        public String toString() {
            return methode + " " + chemin;
        }
    }

    private static final int PROFONDEUR_MAXIMALE = 8;
    private static final List<String> ORDRE_DES_VERBES = List.of("get", "post", "put", "patch", "delete");

    private final JsonNode description;
    private final List<Operation> operations;

    SurfaceOpenApi(JsonNode description) {
        this.description = description;
        this.operations = lire();
    }

    /** Les lectures d'abord, les suppressions en dernier : une suppression ne prive pas les essais suivants. */
    List<Operation> operations() {
        return operations;
    }

    private List<Operation> lire() {
        List<Operation> lues = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> chemins = description.path("paths").properties().iterator();
        while (chemins.hasNext()) {
            Map.Entry<String, JsonNode> chemin = chemins.next();
            for (String verbe : ORDRE_DES_VERBES) {
                JsonNode operation = chemin.getValue().get(verbe);
                if (operation != null) {
                    lues.add(operation(chemin.getKey(), verbe, operation, chemin.getValue().path("parameters")));
                }
            }
        }
        lues.sort(Comparator.comparingInt((Operation op) -> ORDRE_DES_VERBES.indexOf(
                op.methode().name().toLowerCase(Locale.ROOT))).thenComparing(Operation::chemin));
        return List.copyOf(lues);
    }

    private Operation operation(String chemin, String verbe, JsonNode operation, JsonNode communs) {
        List<Parametre> parametres = new ArrayList<>();
        for (JsonNode source : List.of(communs, operation.path("parameters"))) {
            for (JsonNode parametre : source) {
                JsonNode resolu = resoudre(parametre, 0);
                Emplacement emplacement = switch (resolu.path("in").asString()) {
                    case "path" -> Emplacement.CHEMIN;
                    case "header" -> Emplacement.ENTETE;
                    case "query" -> Emplacement.REQUETE;
                    default -> null;
                };
                if (emplacement != null) {
                    parametres.add(new Parametre(resolu.path("name").asString(), emplacement,
                            resoudre(resolu.path("schema"), 0), resolu.path("required").asBoolean(false)));
                }
            }
        }
        JsonNode contenus = operation.path("requestBody").path("content");
        String type = null;
        JsonNode corps = null;
        for (String prefere : List.of("application/json", "multipart/form-data")) {
            if (contenus.has(prefere)) {
                type = prefere;
                corps = resoudre(contenus.path(prefere).path("schema"), 0);
                break;
            }
        }
        if (type == null && !contenus.propertyNames().isEmpty()) {
            type = contenus.propertyNames().iterator().next();
            corps = resoudre(contenus.path(type).path("schema"), 0);
        }
        return new Operation(HttpMethod.valueOf(verbe.toUpperCase(Locale.ROOT)), chemin, List.copyOf(parametres),
                corps, type);
    }

    /** Remplace les références par leur définition, fusionne {@code allOf}, retient la première variante. */
    JsonNode resoudre(JsonNode noeud, int profondeur) {
        if (noeud == null || noeud.isMissingNode() || profondeur > PROFONDEUR_MAXIMALE) {
            return JsonNodeFactory.instance.objectNode();
        }
        if (noeud.has("$ref")) {
            return resoudre(description.at(noeud.get("$ref").asString().substring(1)), profondeur + 1);
        }
        if (noeud.has("allOf")) {
            ObjectNode fusion = JsonNodeFactory.instance.objectNode();
            ObjectNode proprietes = fusion.putObject("properties");
            fusion.put("type", "object");
            for (JsonNode partie : noeud.get("allOf")) {
                JsonNode resolue = resoudre(partie, profondeur + 1);
                resolue.path("properties").properties().forEach(champ ->
                        proprietes.set(champ.getKey(), champ.getValue()));
            }
            return fusion;
        }
        for (String variante : List.of("oneOf", "anyOf")) {
            if (noeud.has(variante) && !noeud.get(variante).isEmpty()) {
                return resoudre(noeud.get(variante).get(0), profondeur + 1);
            }
        }
        return noeud;
    }
}
