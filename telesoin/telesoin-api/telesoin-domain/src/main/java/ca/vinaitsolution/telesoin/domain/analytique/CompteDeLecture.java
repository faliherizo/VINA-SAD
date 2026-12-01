package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Un compte PostgreSQL de lecture analytique, rattaché à un seul établissement (critère 11.3, ADR-0079 et ADR-0098).
 *
 * <p>Il ne lit que les vues {@code analytique}, et seulement les lignes de son établissement; révoqué, il ne se
 * connecte plus et ses sessions ouvertes perdent l'accès aux vues. La révocation est définitive : le nom reste au
 * registre et ne se réattribue pas, pour qu'une ligne des journaux de la base désigne toujours le même compte.
 */
public record CompteDeLecture(NomDeCompteDeLecture nom, IdentifiantEtablissement etablissement, String accordePar,
                              Instant accordeLe, String revoquePar, Instant revoqueLe) {

    public CompteDeLecture {
        if (nom == null || etablissement == null || accordePar == null || accordePar.isBlank() || accordeLe == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.compte-lecture-porte-nom-etablissement-accord-date",
                    "Un compte de lecture porte son nom, son établissement et son accord daté.");
        }
        if ((revoquePar == null) != (revoqueLe == null)) {
            throw new RegleMetierViolee("refus.domaine.analytique.revocation-dit-qui-faite-quand",
                    "Une révocation dit qui l'a faite et quand.");
        }
    }

    public static CompteDeLecture accorde(NomDeCompteDeLecture nom, IdentifiantEtablissement etablissement,
                                          String par, Instant le) {
        return new CompteDeLecture(nom, etablissement, par, le, null, null);
    }

    public boolean estActif() {
        return revoqueLe == null;
    }

    public Optional<Instant> revocation() {
        return Optional.ofNullable(revoqueLe);
    }
}
