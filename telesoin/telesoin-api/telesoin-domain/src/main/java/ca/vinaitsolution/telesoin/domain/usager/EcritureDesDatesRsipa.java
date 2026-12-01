package ca.vinaitsolution.telesoin.domain.usager;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;

/**
 * L'écriture des jours dans un fichier du RSIPA (ADR-0177). Elle se choisit parmi des écritures fixes : « 03/02 » se
 * lit de deux façons, et un jour d'évaluation ne se devine pas. Aucun motif fourni par l'établissement n'est évalué.
 */
public enum EcritureDesDatesRsipa {
    AAAA_MM_JJ("uuuu-MM-dd"),
    JJ_MM_AAAA("dd/MM/uuuu");

    private final DateTimeFormatter lecteur;

    EcritureDesDatesRsipa(String motif) {
        this.lecteur = DateTimeFormatter.ofPattern(motif).withResolverStyle(ResolverStyle.STRICT);
    }

    /** Le jour écrit; vide s'il ne suit pas cette écriture ou n'existe pas au calendrier. */
    Optional<LocalDate> lire(String texte) {
        try {
            return Optional.of(LocalDate.parse(texte, lecteur));
        } catch (DateTimeParseException illisible) {
            return Optional.empty();
        }
    }
}
