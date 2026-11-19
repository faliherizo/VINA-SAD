package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des exceptions d'horaire, toujours lues dans l'établissement du contexte. Une exception s'ajoute,
 * puis reçoit au plus son annulation (ADR-0033).
 */
public interface DepotExceptionsDHoraire {

    /** Ajoute l'exception, ou inscrit son annulation si elle existe déjà. */
    void enregistrer(ExceptionDHoraire exception);

    Optional<ExceptionDHoraire> exception(ContexteAutorisation contexte, UUID identifiant);

    /** Les exceptions de ces intervenants pour les jours du premier au dernier inclus, annulées comprises. */
    List<ExceptionDHoraire> entre(ContexteAutorisation contexte, Collection<String> intervenants, LocalDate du,
                                  LocalDate au);
}
