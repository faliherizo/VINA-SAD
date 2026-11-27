package ca.vinaitsolution.telesoin.intrusion;

import ca.vinaitsolution.telesoin.intrusion.SurfaceOpenApi.Emplacement;
import ca.vinaitsolution.telesoin.intrusion.SurfaceOpenApi.Operation;
import ca.vinaitsolution.telesoin.intrusion.SurfaceOpenApi.Parametre;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriUtils;

/**
 * Compose la requête d'une opération selon une stratégie de remplissage : charge d'attaque dans chaque chaîne, ou
 * valeurs bénignes et identifiants réels pour la matrice d'autorisation.
 */
final class ComposeurDeRequetes {

    /** Ce que la stratégie met dans chaque valeur. */
    interface Remplissage {

        /** Une chaîne libre (nom du paramètre ou du champ). */
        String texte(String nom);

        /** Un identifiant (UUID) pour ce paramètre de cette opération. */
        String identifiant(Operation operation, String nom);

        /** Faux : même les champs typés (nombres, dates, identifiants) reçoivent {@link #texte}. */
        boolean typesRespectes();

        /** Champs ajoutés au corps : établissement, rôles, auteur (assignation de masse, TI-AC-08). */
        Map<String, JsonNode> champsSupplementaires();
    }

    /** La requête prête à partir : adresse encodée, en-têtes propres à l'opération, corps. */
    record Requete(URI adresse, HttpHeaders entetes, Object corps) {
    }

    /** Polyglotte GIF/HTML : un format reconnu au contenu, qui serait un script s'il était servi en HTML (TI-UP-02). */
    static final byte[] POLYGLOTTE = ("GIF89a/*<script>window.__xss=1</script>*/=1;").getBytes(StandardCharsets.UTF_8);

    private static final int PROFONDEUR_MAXIMALE = 6;
    private static final JsonNodeFactory JSON = JsonNodeFactory.instance;

    private final SurfaceOpenApi surface;

    ComposeurDeRequetes(SurfaceOpenApi surface) {
        this.surface = surface;
    }

    Requete composer(Operation operation, Remplissage remplissage) {
        String chemin = operation.chemin();
        for (Parametre parametre : operation.du(Emplacement.CHEMIN)) {
            chemin = chemin.replace("{" + parametre.nom() + "}", UriUtils.encodePathSegment(
                    scalaire(operation, parametre.nom(), parametre.schema(), remplissage), StandardCharsets.UTF_8));
        }
        List<String> requete = new ArrayList<>();
        for (Parametre parametre : operation.du(Emplacement.REQUETE)) {
            requete.add(UriUtils.encodeQueryParam(parametre.nom(), StandardCharsets.UTF_8) + "="
                    + UriUtils.encodeQueryParam(scalaire(operation, parametre.nom(), parametre.schema(), remplissage),
                    StandardCharsets.UTF_8));
        }
        HttpHeaders entetes = new HttpHeaders();
        for (Parametre parametre : operation.du(Emplacement.ENTETE)) {
            // Un client HTTP refuse à juste titre CR, LF et NUL dans un en-tête : la scission d'en-tête s'éprouve
            // dans les corps et les noms de fichier, pas ici.
            entetes.set(parametre.nom(), entete(operation, parametre, remplissage));
        }
        URI adresse = URI.create(requete.isEmpty() ? chemin : chemin + "?" + String.join("&", requete));
        return new Requete(adresse, entetes, corps(operation, remplissage, entetes));
    }

    private String entete(Operation operation, Parametre parametre, Remplissage remplissage) {
        String valeur = scalaire(operation, parametre.nom(), parametre.schema(), remplissage);
        String nette = valeur.replaceAll("[\\r\\n\\x00]", " ");
        return nette.length() > 2000 ? nette.substring(0, 2000) : nette;
    }

    private Object corps(Operation operation, Remplissage remplissage, HttpHeaders entetes) {
        if (operation.typeDuCorps() == null) {
            return null;
        }
        if ("multipart/form-data".equals(operation.typeDuCorps())) {
            entetes.setContentType(MediaType.MULTIPART_FORM_DATA);
            return multipart(operation, remplissage);
        }
        entetes.setContentType("application/json".equals(operation.typeDuCorps()) ? MediaType.APPLICATION_JSON
                : MediaType.parseMediaType(operation.typeDuCorps()));
        JsonNode valeur = valeur(operation, "corps", operation.corps(), remplissage, 0);
        if (valeur instanceof ObjectNode objet) {
            remplissage.champsSupplementaires().forEach((nom, ajout) -> {
                if (!objet.has(nom)) {
                    objet.set(nom, ajout);
                }
            });
        }
        return valeur.isTextual() && !"application/json".equals(operation.typeDuCorps()) ? valeur.asText()
                : valeur.toString();
    }

    private MultiValueMap<String, Object> multipart(Operation operation, Remplissage remplissage) {
        MultiValueMap<String, Object> parties = new LinkedMultiValueMap<>();
        operation.corps().path("properties").fields().forEachRemaining(champ -> {
            JsonNode schema = surface.resoudre(champ.getValue(), 0);
            boolean fichier = "binary".equals(schema.path("format").asText())
                    || "binary".equals(schema.path("items").path("format").asText());
            if (fichier) {
                String nom = remplissage.texte(champ.getKey()).replaceAll("[\\r\\n]", " ");
                parties.add(champ.getKey(), new ByteArrayResource(POLYGLOTTE) {
                    @Override
                    public String getFilename() {
                        return nom.length() > 255 ? nom.substring(0, 255) : nom;
                    }
                });
            } else {
                parties.add(champ.getKey(), scalaire(operation, champ.getKey(), schema, remplissage));
            }
        });
        return parties;
    }

    private String scalaire(Operation operation, String nom, JsonNode schema, Remplissage remplissage) {
        JsonNode valeur = valeur(operation, nom, schema, remplissage, PROFONDEUR_MAXIMALE);
        return valeur.isValueNode() ? valeur.asText() : remplissage.texte(nom);
    }

    private JsonNode valeur(Operation operation, String nom, JsonNode brut, Remplissage remplissage, int profondeur) {
        JsonNode schema = surface.resoudre(brut, 0);
        boolean types = remplissage.typesRespectes();
        if (types && schema.has("enum") && !schema.get("enum").isEmpty()) {
            return schema.get("enum").get(0);
        }
        String type = schema.path("type").asText(schema.has("properties") ? "object"
                : schema.has("items") ? "array" : "string");
        return switch (type) {
            case "integer" -> types ? JSON.numberNode(1) : JSON.textNode(remplissage.texte(nom));
            case "number" -> types ? JSON.numberNode(1.5) : JSON.textNode(remplissage.texte(nom));
            case "boolean" -> types ? JSON.booleanNode(true) : JSON.textNode(remplissage.texte(nom));
            case "array" -> {
                ArrayNode liste = JSON.arrayNode();
                liste.add(profondeur >= PROFONDEUR_MAXIMALE ? JSON.textNode(remplissage.texte(nom))
                        : valeur(operation, nom, schema.path("items"), remplissage, profondeur + 1));
                yield liste;
            }
            case "object" -> objet(operation, nom, schema, remplissage, profondeur);
            default -> chaine(operation, nom, schema, remplissage);
        };
    }

    private JsonNode objet(Operation operation, String nom, JsonNode schema, Remplissage remplissage, int profondeur) {
        if (profondeur >= PROFONDEUR_MAXIMALE) {
            return JSON.textNode(remplissage.texte(nom));
        }
        ObjectNode objet = JSON.objectNode();
        schema.path("properties").fields().forEachRemaining(champ -> objet.set(champ.getKey(),
                valeur(operation, champ.getKey(), champ.getValue(), remplissage, profondeur + 1)));
        JsonNode autres = schema.path("additionalProperties");
        if (autres.isObject()) {
            objet.set(remplissage.texte("cle"), valeur(operation, nom, autres, remplissage, profondeur + 1));
        }
        return objet;
    }

    private JsonNode chaine(Operation operation, String nom, JsonNode schema, Remplissage remplissage) {
        if (!remplissage.typesRespectes()) {
            return JSON.textNode(remplissage.texte(nom));
        }
        return switch (schema.path("format").asText()) {
            case "uuid" -> JSON.textNode(remplissage.identifiant(operation, nom));
            case "date" -> JSON.textNode("2026-03-02");
            case "date-time" -> JSON.textNode("2026-03-02T10:15:30Z");
            case "time", "partial-time" -> JSON.textNode("10:15:00");
            default -> JSON.textNode(remplissage.texte(nom));
        };
    }
}
