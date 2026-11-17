package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Port des notes d'intervention. Aucune méthode de modification ni de suppression : AD-24. */
public interface DepotInterventions {

    void consigner(NoteIntervention note);

    Optional<NoteIntervention> note(ContexteAutorisation contexte, UUID identifiant);

    Page<NoteIntervention> notesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                   Pagination pagination);

    /** Charge d'intervention de l'établissement sur une période — sert la section 12. */
    ChargeIntervention charge(ContexteAutorisation contexte, Instant debut, Instant fin);

    record ChargeIntervention(long nombreDeNotes, Duration dureeTotale, long usagersRejoints) {
    }
}
