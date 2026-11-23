package ca.vinaitsolution.telesoin.domain.interfacage;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Les horodatages HL7 v2 (types TS et DTM) : {@code AAAA[MM[JJ[HH[MM[SS[.S]]]]]][±ZZZZ]}. Sans décalage, l'heure est
 * celle de l'établissement — l'émetteur et lui partagent un fuseau — et non celle du serveur.
 */
public final class HorodatageHl7 {

    private static final Pattern FORME = Pattern.compile(
            "(\\d{4})(\\d{2})?(\\d{2})?(\\d{2})?(\\d{2})?(\\d{2})?(?:\\.\\d{1,4})?([+-]\\d{4})?");
    private static final DateTimeFormatter ECRITURE = DateTimeFormatter.ofPattern("yyyyMMddHHmmssxx");

    private HorodatageHl7() {
    }

    /** L'instant écrit, ou rien si le champ est vide; une forme invalide est une erreur de contenu (AE). */
    public static Optional<Instant> lire(String valeur, ZoneId fuseau, String segment) {
        if (valeur == null || valeur.isBlank()) {
            return Optional.empty();
        }
        Matcher lu = FORME.matcher(valeur.strip());
        try {
            if (!lu.matches()) {
                throw new DateTimeException(valeur);
            }
            LocalDateTime local = LocalDateTime.of(entier(lu, 1, 0), entier(lu, 2, 1), entier(lu, 3, 1),
                    entier(lu, 4, 0), entier(lu, 5, 0), entier(lu, 6, 0));
            ZoneId zone = lu.group(7) == null ? fuseau : ZoneOffset.of(lu.group(7));
            return Optional.of(local.atZone(zone).toInstant());
        } catch (DateTimeException invalide) {
            throw RefusHl7.erreur(CodeDErreurHl7.TYPE_DE_DONNEE, segment,
                    "Horodatage « " + valeur + " » invalide : AAAAMMJJHHMMSS±ZZZZ est attendu.");
        }
    }

    private static int entier(Matcher lu, int groupe, int defaut) {
        return lu.group(groupe) == null ? defaut : Integer.parseInt(lu.group(groupe));
    }

    /** L'instant écrit au fuseau de l'établissement, décalage compris. */
    public static String ecrire(Instant instant, ZoneId fuseau) {
        return ECRITURE.format(instant.atZone(fuseau));
    }
}
