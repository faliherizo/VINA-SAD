package ca.vinaitsolution.telesoin.domain.communication.echanges;

import java.time.Instant;
import java.util.Objects;

/**
 * Une version du texte d'un message (ADR-0182) : la première à l'envoi, une de plus à chaque modification par
 * l'auteur. Les versions remplacées restent : ce qui a été lu l'a été dans ces mots-là.
 *
 * @param numero le rang de la version, à partir de 1
 * @param texte le texte de cette version, vide pour un message qui ne porte que des pièces
 * @param ecriteLe l'instant où elle a été écrite
 */
public record VersionDuTexte(int numero, String texte, Instant ecriteLe) {

    public VersionDuTexte {
        Objects.requireNonNull(texte, "texte");
        Objects.requireNonNull(ecriteLe, "ecriteLe");
        if (numero < 1) {
            throw new IllegalArgumentException("Une version se numérote à partir de 1.");
        }
    }
}
