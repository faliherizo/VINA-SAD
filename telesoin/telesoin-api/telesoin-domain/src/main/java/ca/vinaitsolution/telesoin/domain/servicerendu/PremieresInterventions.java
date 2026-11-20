package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.UUID;

/**
 * Port d'écriture vers les demandes de services (critère 2.3, ADR-0029, ADR-0043) : un service rendu,
 * même en partie, sur une intervention qui découle d'une demande constate la première intervention de
 * cette demande, si elle ne l'est pas déjà. Le suivi ne touche à aucune demande : il signale le fait, le
 * module des demandes en décide.
 */
@FunctionalInterface
public interface PremieresInterventions {

    void constater(ContexteAutorisation contexte, UUID demande, Instant debut);
}
