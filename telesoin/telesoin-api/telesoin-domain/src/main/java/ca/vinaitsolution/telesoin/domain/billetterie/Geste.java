package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Qui fait quoi, et quand, sur une demande de soutien (ADR-0105) : l'identifiant du fait qu'il ajoute à l'historique,
 * la personne (ou la supervision) et l'instant — tous fournis par l'appelant, qui tient l'horloge et les identifiants.
 */
public record Geste(UUID fait, String par, Instant a) {

    public Geste {
        if (fait == null || par == null || par.isBlank() || a == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.geste-demande-soutien-porte-auteur-instant",
                    "Un geste sur une demande de soutien porte son auteur et son instant.");
        }
    }
}
