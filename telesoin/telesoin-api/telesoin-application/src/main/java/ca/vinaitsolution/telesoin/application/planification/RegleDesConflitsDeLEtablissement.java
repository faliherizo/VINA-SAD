package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.function.Function;

/**
 * La règle des conflits d'un établissement (critère 5.3, ADR-0040), lue dans les paramètres du module
 * « planification » en vigueur à la date du jour de son calendrier (DYN-05) : pour chaque nature de
 * conflit, avertir ou bloquer. Depuis US-613 (ADR-0214), chaque gravité se règle aussi par territoire ou unité.
 */
public final class RegleDesConflitsDeLEtablissement {

    /** Module qui déclare les paramètres. */
    public static final String MODULE = "planification";

    private RegleDesConflitsDeLEtablissement() {
    }

    public static Function<IdentifiantEtablissement, RegleDesConflits> selon(ParametresDEtablissement parametres) {
        return etablissement -> lire(parametres.enVigueur(etablissement, MODULE));
    }

    /**
     * La règle au lieu de l'équipe de chaque occurrence (US-613, ADR-0214) : une unité qui bloque ce que
     * l'établissement se contente de signaler fixe sa propre gravité.
     */
    public static RegleDesConflitsEnVigueur desLieux(ParametresAuLieu lieux) {
        return (contexte, equipe) -> lire(lieux.deLEquipe(contexte, MODULE, equipe));
    }

    /** Les paramètres des natures de conflit, un par nature : ceux qui se règlent aussi par lieu. */
    public static String[] parametres() {
        return Arrays.stream(NatureDeConflit.values()).map(NatureDeConflit::parametre).toArray(String[]::new);
    }

    private static RegleDesConflits lire(ConfigurationDeModule configuration) {
        EnumMap<NatureDeConflit, GraviteDeConflit> gravites = new EnumMap<>(NatureDeConflit.class);
        for (NatureDeConflit nature : NatureDeConflit.values()) {
            configuration.valeur(nature.parametre())
                    .ifPresent(valeur -> gravites.put(nature, GraviteDeConflit.valueOf(valeur)));
        }
        return new RegleDesConflits(gravites);
    }
}
