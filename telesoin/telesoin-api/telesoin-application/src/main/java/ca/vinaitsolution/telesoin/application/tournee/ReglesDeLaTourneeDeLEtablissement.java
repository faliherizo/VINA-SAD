package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import java.time.Duration;
import java.util.function.Function;

/**
 * Les règles de la tournée d'un établissement (critères 6.8 et 16.11, ADR-0050), lues dans les paramètres
 * du module « terrain » en vigueur au jour de son calendrier (DYN-05). Un paramètre absent garde sa valeur
 * par défaut.
 */
public final class ReglesDeLaTourneeDeLEtablissement {

    /** Module qui déclare les paramètres. */
    public static final String MODULE = "terrain";

    /** Paramètre entier : jours suivants que le paquet emporte. */
    public static final String JOURS_SUIVANTS = "tourneeJoursSuivants";

    /** Paramètre entier : durée de conservation du paquet sur l'appareil, en heures. */
    public static final String CONSERVATION = "tourneeConservationHeures";

    private ReglesDeLaTourneeDeLEtablissement() {
    }

    public static Function<IdentifiantEtablissement, ReglesDeLaTournee> selon(ParametresDEtablissement parametres) {
        return etablissement -> lire(parametres.enVigueur(etablissement, MODULE));
    }

    static ReglesDeLaTournee lire(ConfigurationDeModule configuration) {
        int jours = configuration.valeur(JOURS_SUIVANTS).map(Integer::parseInt).orElse(0);
        long heures = configuration.valeur(CONSERVATION).map(Long::parseLong)
                .orElse((long) ReglesDeLaTournee.CONSERVATION_PAR_DEFAUT_HEURES);
        return new ReglesDeLaTournee(jours, Duration.ofHours(heures));
    }
}
