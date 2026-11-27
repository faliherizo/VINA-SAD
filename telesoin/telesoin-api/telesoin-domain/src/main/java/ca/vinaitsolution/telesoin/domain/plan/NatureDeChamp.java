package ca.vinaitsolution.telesoin.domain.plan;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.function.Consumer;

/**
 * La nature d'un champ d'un gabarit de plan (ADR-0142) : un texte, une date ou une heure. Une date et une heure
 * s'écrivent au format ISO ({@code 2027-03-01}, {@code 14:30}), le seul que l'écran et l'import échangent.
 */
public enum NatureDeChamp {
    TEXTE("texte", valeur -> { }),
    DATE("date (AAAA-MM-JJ)", LocalDate::parse),
    HEURE("heure (HH:MM)", LocalTime::parse);

    private final String enClair;
    private final Consumer<String> lecture;

    NatureDeChamp(String enClair, Consumer<String> lecture) {
        this.enClair = enClair;
        this.lecture = lecture;
    }

    public String enClair() {
        return enClair;
    }

    /** Vrai si la valeur saisie est de cette nature. */
    public boolean admet(String valeur) {
        try {
            lecture.accept(valeur);
            return true;
        } catch (DateTimeParseException invalide) {
            return false;
        }
    }
}
