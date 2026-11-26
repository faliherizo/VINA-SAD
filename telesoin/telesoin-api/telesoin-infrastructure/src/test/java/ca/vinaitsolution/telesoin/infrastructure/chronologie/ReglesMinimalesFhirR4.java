package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Règles minimales de FHIR R4 (4.0.1) qu'un Bundle de type {@code document} doit tenir, vérifiées sans HAPI FHIR
 * (absent de la construction hors ligne, ADR-0088) :
 *
 * <ul>
 *   <li>JSON FHIR : ni {@code null}, ni chaîne vide, ni tableau ou objet vide (§ JSON Representation);</li>
 *   <li>chaque ressource a son {@code resourceType} et un {@code id} conforme ({@code [A-Za-z0-9\-.]{1,64}});</li>
 *   <li>Bundle : {@code identifier} (système et valeur, bdl-9), {@code timestamp} (bdl-10), {@code fullUrl}
 *       uniques (bdl-7), une {@code Composition} en première entrée (bdl-11);</li>
 *   <li>chaque renvoi interne ({@code reference}) est résolu par le {@code fullUrl} d'une entrée;</li>
 *   <li>cardinalités requises (1..1, 1..*) de chaque type présent, codes des jeux de valeurs obligatoires
 *       ({@code required}) : statuts de {@code Composition}, {@code MedicationStatement},
 *       {@code DocumentReference}, narratif;</li>
 *   <li>sections : texte, entrées ou sous-sections (cmp-1); raison d'absence seulement sans entrée (cmp-2);
 *       narratif XHTML dans l'espace de noms XHTML;</li>
 *   <li>{@code Attachment} : des données ont leur {@code contentType} (att-1);</li>
 *   <li>dates, instants et dates-heures selon les expressions régulières de FHIR R4;</li>
 *   <li>aucun codage ne se réclame de SNOMED CT ni de LOINC : les codes de l'export sont locaux.</li>
 * </ul>
 *
 * <p>Ce n'est pas un validateur FHIR complet (profils, terminologies, invariants FHIRPath) : c'est le plancher que
 * l'essai garantit, et l'ADR le dit.
 */
public final class ReglesMinimalesFhirR4 {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9\\-.]{1,64}");
    private static final Pattern DATE = Pattern.compile("\\d{4}(-(0[1-9]|1[0-2])(-(0[1-9]|[12]\\d|3[01]))?)?");
    private static final Pattern DATE_HEURE = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])"
            + "T([01]\\d|2[0-3]):[0-5]\\d:([0-5]\\d|60)(\\.\\d+)?(Z|[+-]((0\\d|1[0-3]):[0-5]\\d|14:00))");
    private static final Set<String> DATES = Set.of("birthDate");
    private static final Set<String> DATES_HEURES = Set.of("timestamp", "date", "recordedDate", "onsetDateTime",
            "effectiveDateTime", "dateAsserted", "time", "start", "creation");
    private static final Set<String> SYSTEMES_INTERDITS = Set.of("http://snomed.info/sct", "http://loinc.org");
    private static final Map<String, Set<String>> STATUTS = Map.of(
            "Composition", Set.of("preliminary", "final", "amended", "entered-in-error"),
            "MedicationStatement", Set.of("active", "completed", "entered-in-error", "intended", "stopped",
                    "on-hold", "unknown", "not-taken"),
            "DocumentReference", Set.of("current", "superseded", "entered-in-error"));
    private static final Map<String, List<String>> REQUIS = Map.of(
            "Composition", List.of("status", "type", "date", "author", "title"),
            "Condition", List.of("subject"),
            "AllergyIntolerance", List.of("patient"),
            "MedicationStatement", List.of("status", "subject"),
            "DocumentReference", List.of("status", "content"),
            "Patient", List.of(),
            "Organization", List.of());

    private final List<String> violations = new ArrayList<>();
    private final Set<String> fullUrls = new HashSet<>();
    private final List<String> renvois = new ArrayList<>();

    private ReglesMinimalesFhirR4() {
    }

    /** Les violations du Bundle reçu en octets; aucune s'il tient les règles. */
    public static List<String> violations(byte[] bundle) {
        try {
            return violations(JSON.readTree(bundle));
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    public static List<String> violations(JsonNode bundle) {
        ReglesMinimalesFhirR4 regles = new ReglesMinimalesFhirR4();
        regles.parcourir("Bundle", bundle);
        regles.bundle(bundle);
        regles.renvois.stream().filter(renvoi -> !regles.fullUrls.contains(renvoi))
                .forEach(renvoi -> regles.violations.add("renvoi non résolu : " + renvoi));
        return List.copyOf(regles.violations);
    }

    private void bundle(JsonNode bundle) {
        exiger(bundle, "resourceType", "Bundle");
        exigerId("Bundle", bundle);
        exiger(bundle, "type", "document");
        exigerTexte("Bundle", bundle.path("identifier"), "system");
        exigerTexte("Bundle", bundle.path("identifier"), "value");
        exigerTexte("Bundle", bundle, "timestamp");
        JsonNode entrees = bundle.path("entry");
        if (!entrees.isArray() || entrees.isEmpty()) {
            violations.add("Bundle : aucune entrée");
            return;
        }
        if (!"Composition".equals(entrees.get(0).path("resource").path("resourceType").asText())) {
            violations.add("Bundle document : la première entrée n'est pas une Composition (bdl-11)");
        }
        entrees.forEach(this::entree);
    }

    private void entree(JsonNode entree) {
        String fullUrl = entree.path("fullUrl").asText("");
        if (!fullUrl.startsWith("urn:uuid:")) {
            violations.add("entrée sans fullUrl urn:uuid : " + fullUrl);
        }
        if (!fullUrls.add(fullUrl)) {
            violations.add("fullUrl en double (bdl-7) : " + fullUrl);
        }
        JsonNode ressource = entree.path("resource");
        String type = ressource.path("resourceType").asText("");
        if (!REQUIS.containsKey(type)) {
            violations.add("ressource sans type connu : " + fullUrl);
            return;
        }
        exigerId(type, ressource);
        if (!fullUrl.endsWith(ressource.path("id").asText("?"))) {
            violations.add(type + " : fullUrl et id discordants");
        }
        REQUIS.get(type).forEach(champ -> exigerPresent(type, ressource, champ));
        statut(type, ressource);
        specifiques(type, ressource);
    }

    private void specifiques(String type, JsonNode ressource) {
        switch (type) {
            case "Composition" -> {
                exigerPresent(type, ressource, "subject");
                ressource.path("section").forEach(this::section);
            }
            case "MedicationStatement" -> {
                if (ressource.path("medicationCodeableConcept").isMissingNode()
                        && ressource.path("medicationReference").isMissingNode()) {
                    violations.add("MedicationStatement : medication[x] manquant");
                }
            }
            case "DocumentReference" -> ressource.path("content").forEach(contenu -> {
                exigerPresent(type + ".content", contenu, "attachment");
                JsonNode piece = contenu.path("attachment");
                if (piece.has("data") && !piece.has("contentType")) {
                    violations.add("Attachment : données sans contentType (att-1)");
                }
            });
            case "Organization" -> {
                if (ressource.path("identifier").isMissingNode() && ressource.path("name").isMissingNode()) {
                    violations.add("Organization : ni identifiant ni nom (org-1)");
                }
            }
            default -> {
                // Patient, Condition, AllergyIntolerance : leurs champs requis sont vérifiés par REQUIS.
            }
        }
    }

    private void section(JsonNode section) {
        boolean aDuTexte = section.has("text");
        boolean aDesEntrees = section.has("entry");
        if (!aDuTexte && !aDesEntrees && !section.has("section")) {
            violations.add("section sans texte, entrée ni sous-section (cmp-1) : " + section.path("title"));
        }
        if (section.has("emptyReason") && aDesEntrees) {
            violations.add("section avec entrées et raison d'absence (cmp-2) : " + section.path("title"));
        }
        if (aDuTexte) {
            narratif(section.path("text"));
        }
    }

    private void narratif(JsonNode texte) {
        if (!Set.of("generated", "extensions", "additional", "empty").contains(texte.path("status").asText())) {
            violations.add("narratif : statut hors du jeu de valeurs");
        }
        String div = texte.path("div").asText("");
        if (!div.startsWith("<div xmlns=\"http://www.w3.org/1999/xhtml\">") || !div.endsWith("</div>")) {
            violations.add("narratif : div XHTML attendu");
        }
    }

    private void statut(String type, JsonNode ressource) {
        Set<String> admis = STATUTS.get(type);
        if (admis != null && !admis.contains(ressource.path("status").asText())) {
            violations.add(type + " : statut hors du jeu de valeurs requis : " + ressource.path("status"));
        }
    }

    /** Parcourt tout l'arbre : JSON FHIR, renvois, formats de date, systèmes de codage. */
    private void parcourir(String chemin, JsonNode noeud) {
        if (noeud.isNull() || (noeud.isTextual() && noeud.asText().isEmpty())
                || (noeud.isContainerNode() && noeud.isEmpty())) {
            violations.add("valeur vide ou nulle : " + chemin);
            return;
        }
        if (noeud.isArray()) {
            noeud.forEach(enfant -> parcourir(chemin + "[]", enfant));
            return;
        }
        for (Iterator<Map.Entry<String, JsonNode>> champs = noeud.fields(); champs.hasNext(); ) {
            Map.Entry<String, JsonNode> champ = champs.next();
            String nom = champ.getKey();
            JsonNode valeur = champ.getValue();
            verifierLeChamp(chemin + "." + nom, nom, valeur);
            parcourir(chemin + "." + nom, valeur);
        }
    }

    private void verifierLeChamp(String chemin, String nom, JsonNode valeur) {
        String texte = valeur.asText();
        if ("reference".equals(nom)) {
            renvois.add(texte);
        }
        if (DATES.contains(nom) && !DATE.matcher(texte).matches()) {
            violations.add("date invalide : " + chemin + " = " + texte);
        }
        if (DATES_HEURES.contains(nom) && valeur.isTextual() && !DATE_HEURE.matcher(texte).matches()) {
            violations.add("date-heure invalide : " + chemin + " = " + texte);
        }
        if ("system".equals(nom) && SYSTEMES_INTERDITS.contains(texte)) {
            violations.add("code local présenté comme " + texte + " : " + chemin);
        }
    }

    private void exigerId(String type, JsonNode ressource) {
        if (!ID.matcher(ressource.path("id").asText("")).matches()) {
            violations.add(type + " : id absent ou non conforme : " + ressource.path("id"));
        }
    }

    private void exiger(JsonNode noeud, String champ, String attendu) {
        if (!attendu.equals(noeud.path(champ).asText())) {
            violations.add(champ + " attendu « " + attendu + " » : " + noeud.path(champ));
        }
    }

    private void exigerTexte(String type, JsonNode noeud, String champ) {
        if (noeud.path(champ).asText("").isBlank()) {
            violations.add(type + " : " + champ + " manquant");
        }
    }

    private void exigerPresent(String type, JsonNode noeud, String champ) {
        if (noeud.path(champ).isMissingNode()) {
            violations.add(type + " : " + champ + " manquant (cardinalité requise)");
        }
    }
}
