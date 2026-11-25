package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.RegleDeJustification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les règles des services rendus d'un établissement (critères 7.3, 7.4 et 7.6, ADR-0043), lues dans les
 * paramètres du module « services-rendus » en vigueur à la date du jour de son calendrier (DYN-05). Un
 * paramètre absent garde sa valeur par défaut.
 */
public final class ReglesDesServicesRendusDeLEtablissement {

    /** Module qui déclare les paramètres. */
    public static final String MODULE = "services-rendus";

    /** Paramètre entier : tolérance d'écart entre durée rendue et durée planifiée, en minutes. */
    public static final String TOLERANCE = "toleranceDeDureeEnMinutes";

    /** Paramètre entier : tolérance de la confirmation géolocalisée, en mètres (ADR-0103). */
    public static final String TOLERANCE_DE_GEOLOCALISATION = "toleranceDeGeolocalisationEnMetres";

    /** Paramètre entier : pas de l'arrondi de la distance conservée, en mètres (ADR-0103). */
    public static final String ARRONDI_DE_LA_DISTANCE = "arrondiDeLaDistanceEnMetres";

    private ReglesDesServicesRendusDeLEtablissement() {
    }

    public static Function<IdentifiantEtablissement, ReglesDesServicesRendus> selon(ParametresDEtablissement parametres) {
        return etablissement -> lire(parametres.enVigueur(etablissement, MODULE));
    }

    static ReglesDesServicesRendus lire(ConfigurationDeModule configuration) {
        Set<ModeDeConfirmation> modes = Arrays.stream(ModeDeConfirmation.values())
                .filter(mode -> configuration.valeur(mode.parametre()).map(Boolean::parseBoolean)
                        .orElse(mode.offertParDefaut()))
                .collect(Collectors.toSet());
        Set<NatureDeRealisation> exigees = Arrays.stream(NatureDeRealisation.values())
                .filter(nature -> configuration.valeur(nature.parametre()).map(Boolean::parseBoolean)
                        .orElse(nature.exigeUneJustificationParDefaut()))
                .collect(Collectors.toSet());
        Duration tolerance = Duration.ofMinutes(configuration.valeur(TOLERANCE).map(Long::parseLong)
                .orElse((long) ReglesDesServicesRendus.TOLERANCE_PAR_DEFAUT));
        ReglesDePosition position = new ReglesDePosition(
                configuration.valeur(TOLERANCE_DE_GEOLOCALISATION).map(Integer::parseInt)
                        .orElse(ReglesDePosition.TOLERANCE_PAR_DEFAUT),
                configuration.valeur(ARRONDI_DE_LA_DISTANCE).map(Integer::parseInt)
                        .orElse(ReglesDePosition.ARRONDI_PAR_DEFAUT));
        return new ReglesDesServicesRendus(modes, new RegleDeJustification(exigees), tolerance, position);
    }
}
