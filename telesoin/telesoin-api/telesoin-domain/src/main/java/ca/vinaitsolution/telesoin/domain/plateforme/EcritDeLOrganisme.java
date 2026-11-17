package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.LocalDate;

/**
 * L'écrit de l'organisme public sur lequel repose une inscription au registre : sa référence (numéro
 * de lettre, de résolution, de dossier) et sa date.
 *
 * <p>Le registre ne conserve pas le document : il garde de quoi le retrouver, pour en rendre compte à
 * l'organisme sur demande (10.26.04 c).
 */
public record EcritDeLOrganisme(String reference, LocalDate date) {

    /** Une référence de lettre ou de dossier, pas le texte de l'écrit. */
    public static final int LONGUEUR_MAXIMALE_REFERENCE = 200;

    public EcritDeLOrganisme {
        if (reference == null || reference.isBlank() || date == null) {
            throw new AutorisationIaInvalide("Un écrit de l'organisme porte sa référence et sa date.");
        }
        reference = reference.strip();
        if (reference.length() > LONGUEUR_MAXIMALE_REFERENCE) {
            throw new AutorisationIaInvalide(("La référence de l'écrit dépasse %d caractères : citez son numéro, "
                    + "pas son contenu.").formatted(LONGUEUR_MAXIMALE_REFERENCE));
        }
    }
}
