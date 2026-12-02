package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import java.util.Optional;

/**
 * Un mécanisme de confirmation d'un service (critère 7.6, ADR-0043) : une stratégie qui dit qui peut
 * l'employer, et sur quelle occurrence. Un mécanisme de plus s'ajoute au registre
 * ({@link MecanismesDeConfirmation}), sans toucher aux autres.
 */
interface MecanismeDeConfirmation {

    ModeDeConfirmation mode();

    /** Vrai si la personne peut confirmer cette occurrence par ce mécanisme. */
    boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces);

    /** Le refus opposé à la personne à qui le mécanisme est refusé, avec ce qu'il faut lui dire. */
    AccesRefuse refus();

    /**
     * La preuve que le mécanisme produit pour cette confirmation (ADR-0103), avant que rien ne soit écrit; aucune pour
     * les mécanismes qui n'en exigent pas.
     */
    default Optional<PreuveDeConfirmation> preuve(DemandeDePreuve demande) {
        return Optional.empty();
    }
}
