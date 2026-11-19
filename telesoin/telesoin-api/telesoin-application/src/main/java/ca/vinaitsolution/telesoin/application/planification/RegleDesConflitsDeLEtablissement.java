package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import java.util.EnumMap;
import java.util.function.Function;

/**
 * La règle des conflits d'un établissement (critère 5.3, ADR-0040), lue dans les paramètres du module
 * « planification » en vigueur à la date du jour de son calendrier (DYN-05) : pour chaque nature de
 * conflit, avertir ou bloquer.
 */
public final class RegleDesConflitsDeLEtablissement {

    /** Module qui déclare les paramètres. */
    public static final String MODULE = "planification";

    private RegleDesConflitsDeLEtablissement() {
    }

    public static Function<IdentifiantEtablissement, RegleDesConflits> selon(ParametresDEtablissement parametres) {
        return etablissement -> {
            ConfigurationDeModule configuration = parametres.enVigueur(etablissement, MODULE);
            EnumMap<NatureDeConflit, GraviteDeConflit> gravites = new EnumMap<>(NatureDeConflit.class);
            for (NatureDeConflit nature : NatureDeConflit.values()) {
                configuration.valeur(nature.parametre())
                        .ifPresent(valeur -> gravites.put(nature, GraviteDeConflit.valueOf(valeur)));
            }
            return new RegleDesConflits(gravites);
        };
    }
}
