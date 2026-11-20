package ca.vinaitsolution.telesoin.domain.planification;

import java.util.EnumMap;
import java.util.Map;

/**
 * La gravité de chaque nature de conflit dans un établissement (critère 5.3, ADR-0040) : avertir ou
 * bloquer. Lue dans les paramètres du module; une nature qu'ils ne fixent pas garde sa gravité par
 * défaut.
 */
public record RegleDesConflits(Map<NatureDeConflit, GraviteDeConflit> gravites) {

    public RegleDesConflits {
        EnumMap<NatureDeConflit, GraviteDeConflit> completes = new EnumMap<>(NatureDeConflit.class);
        for (NatureDeConflit nature : NatureDeConflit.values()) {
            completes.put(nature, nature.parDefaut());
        }
        if (gravites != null) {
            completes.putAll(gravites);
        }
        gravites = Map.copyOf(completes);
    }

    public static RegleDesConflits parDefaut() {
        return new RegleDesConflits(Map.of());
    }

    public GraviteDeConflit gravite(NatureDeConflit nature) {
        return gravites.get(nature);
    }
}
