package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * L'annulation d'une absence ou d'une exception d'horaire : qui, quand, pourquoi (ADR-0033). Rien ne
 * s'efface : l'absence annulée reste lisible avec son motif, et la base n'admet que cette écriture.
 */
public record Annulation(String par, Instant le, String motif) {

    static final int MOTIF_MAXIMAL = 512;

    public Annulation {
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.annulation-nomme-son-auteur-sa-date",
                    "Une annulation nomme son auteur et sa date.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.horaire.annulation-dit-pourquoi-motif-obligatoire",
                    "Une annulation dit pourquoi : le motif est obligatoire.");
        }
        motif = motif.strip();
        if (motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.horaire.motif-annulation-tient-caracteres",
                    "Le motif d'annulation tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }
}
