package ca.vinaitsolution.telesoin.infrastructure.persistance;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;

/**
 * Forme JSON figée d'une version publiée (FONC-T05) : une liste ou un dictionnaire de textes, triés,
 * écrits une fois et relus tels quels.
 *
 * <p>Du JSON plutôt qu'une table fille : une version se lit d'une ligne, se compare sans jointure,
 * et sa forme dans l'export de l'établissement est celle qu'on lit en base.
 */
class JsonFige {

    private static final TypeReference<List<String>> LISTE = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, String>> DICTIONNAIRE = new TypeReference<>() {
    };

    private final ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();

    String liste(SortedSet<String> valeurs) {
        return ecrire(List.copyOf(valeurs));
    }

    String dictionnaire(SortedMap<String, String> valeurs) {
        return ecrire(valeurs);
    }

    List<String> lireListe(String texte) {
        return lire(texte, LISTE);
    }

    SortedMap<String, String> lireDictionnaire(String texte) {
        return new TreeMap<>(lire(texte, DICTIONNAIRE));
    }

    /* Des textes seulement : l'arbre se construit toujours, et son rendu est du JSON valide. */
    private String ecrire(Object valeur) {
        return json.valueToTree(valeur).toString();
    }

    private <T> T lire(String texte, TypeReference<T> type) {
        try {
            return json.readValue(texte, type);
        } catch (JacksonException e) {
            throw new IllegalStateException("Version de configuration illisible : JSON altéré.", e);
        }
    }
}
