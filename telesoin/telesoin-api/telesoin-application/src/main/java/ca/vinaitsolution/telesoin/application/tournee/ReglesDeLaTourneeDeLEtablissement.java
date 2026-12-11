package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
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

    /** Paramètre booléen : l'établissement recueille le tracé de la route exécutée (ADR-0207); éteint par défaut. */
    public static final String TRACE_EXECUTEE = "traceDeLaRouteExecutee";

    /** Paramètre entier : jours pendant lesquels le tracé de la route exécutée se garde (ADR-0207). */
    public static final String TRACE_CONSERVATION = "traceDeLaRouteExecuteeConservationJours";

    /** Paramètre entier : pas de la grille sur laquelle chaque position du tracé est ramenée, en mètres (ADR-0207). */
    public static final String TRACE_PAS = "traceDeLaRouteExecuteePasMetres";

    private ReglesDeLaTourneeDeLEtablissement() {
    }

    /** Le réglage du tracé de la route exécutée de chaque établissement, lu dans les paramètres du module « terrain ». */
    public static Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> traceSelon(
            ParametresDEtablissement parametres) {
        return etablissement -> lireLaTrace(parametres.enVigueur(etablissement, MODULE));
    }

    static ReglesDeLaTraceExecutee lireLaTrace(ConfigurationDeModule configuration) {
        return new ReglesDeLaTraceExecutee(configuration.valeur(TRACE_EXECUTEE).map(Boolean::parseBoolean).orElse(false),
                configuration.valeur(TRACE_CONSERVATION).map(Integer::parseInt)
                        .orElse(ReglesDeLaTraceExecutee.CONSERVATION_PAR_DEFAUT_JOURS),
                configuration.valeur(TRACE_PAS).map(Integer::parseInt).orElse(ReglesDePosition.ARRONDI_PAR_DEFAUT));
    }

    /**
     * Les règles au port d'attache de l'intervenante (US-613, ADR-0214) : une unité dont les tournées durent plus
     * longtemps hors réseau garde le paquet plus longtemps sur l'appareil.
     */
    public static ReglesDeLaTourneeEnVigueur desLieux(ParametresAuLieu lieux) {
        return (contexte, intervenant) -> lire(lieux.deLIntervenant(contexte, MODULE, intervenant));
    }

    static ReglesDeLaTournee lire(ConfigurationDeModule configuration) {
        int jours = configuration.valeur(JOURS_SUIVANTS).map(Integer::parseInt).orElse(0);
        long heures = configuration.valeur(CONSERVATION).map(Long::parseLong)
                .orElse((long) ReglesDeLaTournee.CONSERVATION_PAR_DEFAUT_HEURES);
        return new ReglesDeLaTournee(jours, Duration.ofHours(heures));
    }
}
