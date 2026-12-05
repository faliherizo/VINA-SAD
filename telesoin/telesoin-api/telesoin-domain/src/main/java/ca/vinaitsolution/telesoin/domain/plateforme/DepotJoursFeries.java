package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Port des jours fériés du contrat, communs à la plateforme (ADR-0192). */
public interface DepotJoursFeries {

    /** Tous les jours inscrits, du plus ancien au plus récent. */
    List<JourFerie> tous();

    Optional<JourFerie> le(LocalDate jour);

    void inscrire(JourFerie jourFerie);

    void retirer(LocalDate jour);
}
