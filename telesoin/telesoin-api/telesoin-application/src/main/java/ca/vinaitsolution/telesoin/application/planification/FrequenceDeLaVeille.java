package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.function.Function;

/**
 * Le temps entre deux passages de la veille de l'agenda, choisi par l'établissement (critère 6.7, ADR-0109). Le
 * traitement planifié bat toutes les {@link #BATTEMENT} pour toute la plateforme; l'établissement n'est veillé qu'aux
 * battements qui tombent sur un multiple de sa fréquence. Aucun état à conserver : deux instances en déduisent la même
 * chose de l'heure.
 */
public enum FrequenceDeLaVeille {

    CINQ_MINUTES(5),
    DIX_MINUTES(10),
    QUINZE_MINUTES(15),
    TRENTE_MINUTES(30),
    UNE_HEURE(60);

    /** Paramètre de l'établissement (module « planification »), en minutes. */
    public static final String PARAMETRE = "veilleFrequenceMinutes";
    static final Duration BATTEMENT = Duration.ofMinutes(5);

    private final long minutes;

    FrequenceDeLaVeille(long minutes) {
        this.minutes = minutes;
    }

    public String valeur() {
        return Long.toString(minutes);
    }

    public static String[] valeurs() {
        return Arrays.stream(values()).map(FrequenceDeLaVeille::valeur).toArray(String[]::new);
    }

    /** La fréquence lue aux paramètres en vigueur de l'établissement; à défaut, un quart d'heure. */
    public static Function<IdentifiantEtablissement, FrequenceDeLaVeille> selon(ParametresDEtablissement parametres) {
        return etablissement -> parametres.enVigueur(etablissement, RegleDesConflitsDeLEtablissement.MODULE)
                .valeur(PARAMETRE).map(FrequenceDeLaVeille::de).orElse(QUINZE_MINUTES);
    }

    private static FrequenceDeLaVeille de(String valeur) {
        return Arrays.stream(values()).filter(frequence -> frequence.valeur().equals(valeur)).findFirst()
                .orElse(QUINZE_MINUTES);
    }

    /** Vrai si le battement de cet instant tombe sur un multiple de la fréquence. */
    boolean estDue(Instant maintenant) {
        long battement = Math.floorDiv(maintenant.getEpochSecond(), BATTEMENT.toSeconds()) * BATTEMENT.toMinutes();
        return battement % minutes == 0;
    }
}
