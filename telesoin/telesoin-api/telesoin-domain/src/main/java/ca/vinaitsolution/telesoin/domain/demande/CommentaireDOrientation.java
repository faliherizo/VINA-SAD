package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un commentaire échangé sur une orientation (critère 2.4), entre l'équipe émettrice et le
 * destinataire; immuable, conservé en ajout seul.
 */
public record CommentaireDOrientation(UUID identifiant, UUID orientation, String auteur, Instant ecritA,
                                      String texte) {

    static final int TEXTE_MAXIMAL = 1000;

    public CommentaireDOrientation {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(orientation, "orientation");
        Objects.requireNonNull(ecritA, "ecritA");
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.demande.commentaire-imputable", "Un commentaire est imputable.");
        }
        if (texte == null || texte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.demande.commentaire-porte-texte",
                    "Un commentaire porte un texte.");
        }
        texte = texte.strip();
        if (texte.length() > TEXTE_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.demande.commentaire-tient-caracteres",
                    "Un commentaire tient en {{texteMaximal}} caractères.",
                    ParametreDeRefus.texte("texteMaximal", String.valueOf(TEXTE_MAXIMAL)));
        }
    }
}
