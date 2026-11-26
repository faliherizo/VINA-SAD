package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * L'écriture d'une date (critère 9.1, ADR-0110) : une année (AAAA ou AA), un mois (MM) et un jour (JJ), une fois
 * chacun, séparés ou non. Un vocabulaire fermé plutôt qu'un motif libre : rien de ce que l'établissement saisit n'est
 * interprété par un moteur.
 */
public record FormatDeDate(String motif) {

    private static final String SEPARATEUR = "[-/. ]?";
    private static final Pattern ADMIS = Pattern.compile("AA(AA)?" + SEPARATEUR + "(MM" + SEPARATEUR + "JJ|JJ"
            + SEPARATEUR + "MM)|MM" + SEPARATEUR + "JJ" + SEPARATEUR + "AA(AA)?|JJ" + SEPARATEUR + "MM" + SEPARATEUR
            + "AA(AA)?");

    public FormatDeDate {
        motif = motif == null ? "" : motif.strip().toUpperCase(java.util.Locale.ROOT);
        if (!ADMIS.matcher(motif).matches()) {
            throw new RegleMetierViolee("refus.domaine.facturation.format-date-combine-aaaa-aa-mm-jj-fois-chacun",
                    "Le format de date combine AAAA (ou AA), MM et JJ, une fois chacun, par exemple "
                    + "AAAA-MM-JJ ou JJ/MM/AAAA.");
        }
    }

    /** Le jour que dit ce texte; vide s'il n'est pas une date de ce format. */
    Optional<LocalDate> lire(String texte) {
        if (texte.length() != motif.length()) {
            return Optional.empty();
        }
        String java = motif.replace("AAAA", "uuuu").replace("AA", "uu").replace("JJ", "dd");
        try {
            return Optional.of(LocalDate.parse(texte, DateTimeFormatter.ofPattern(java)
                    .withResolverStyle(ResolverStyle.STRICT)));
        } catch (DateTimeParseException illisible) {
            return Optional.empty();
        }
    }
}
