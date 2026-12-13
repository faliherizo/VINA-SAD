package ca.vinaitsolution.telesoin.domain.usager;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que le compte de l'usager doit savoir du suivi de sa fiche (US-645) : un épisode est-il ouvert, et sinon, quand le
 * dernier s'est clos. Rien d'autre du dossier : ni protocole, ni équipe, ni motif de clôture.
 *
 * @param ouvert           un épisode actif ou suspendu existe
 * @param derniereCloture  le dernier épisode clos, s'il en est un
 */
public record SuiviDeLaFiche(boolean ouvert, Optional<Cloture> derniereCloture) {

    public SuiviDeLaFiche {
        Objects.requireNonNull(derniereCloture);
    }

    /** L'épisode clos le plus récent et l'instant de sa clôture. */
    public record Cloture(UUID episode, Instant le) {

        public Cloture {
            Objects.requireNonNull(episode);
            Objects.requireNonNull(le);
        }
    }

    /** Une fiche jamais suivie : ni épisode ouvert, ni clôture. */
    public static SuiviDeLaFiche jamaisSuivie() {
        return new SuiviDeLaFiche(false, Optional.empty());
    }
}
