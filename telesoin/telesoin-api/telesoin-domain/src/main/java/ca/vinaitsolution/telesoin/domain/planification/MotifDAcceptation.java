package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * La règle du motif qui accepte des conflits (critère 5.3, ADR-0040, ADR-0184), commune à l'assignation
 * ({@link Participant}) et au déplacement ({@link Deplacement}) : obligatoire dès qu'un conflit est accepté ou levé,
 * borné, et oublié quand rien n'a été accepté — un texte qui ne justifie rien n'a pas à être conservé.
 */
final class MotifDAcceptation {

    static final int MOTIF_MAXIMAL = 512;

    private MotifDAcceptation() {
    }

    /** Le motif à consigner avec ces conflits acceptés : nettoyé, ou {@code null} s'il n'y a rien à justifier. */
    static String retenu(String motif, List<Conflit> acceptes) {
        boolean sansMotif = motif == null || motif.isBlank();
        if (!acceptes.isEmpty() && sansMotif) {
            throw new RegleMetierViolee("refus.domaine.planification.avertissement-accepte-dit-pourquoi-motif",
                    "Un avertissement accepté dit pourquoi : le motif est obligatoire.");
        }
        if (sansMotif || acceptes.isEmpty()) {
            return null;
        }
        String retenu = motif.strip();
        if (retenu.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.planification.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
        return retenu;
    }
}
