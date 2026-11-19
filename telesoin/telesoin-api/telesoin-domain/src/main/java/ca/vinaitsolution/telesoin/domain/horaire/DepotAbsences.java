package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des absences des intervenants, toujours lues dans l'établissement du contexte. Une absence
 * s'ajoute, puis reçoit au plus son annulation (ADR-0033).
 */
public interface DepotAbsences {

    /** Ajoute l'absence, ou inscrit son annulation si elle existe déjà. */
    void enregistrer(Absence absence);

    Optional<Absence> absence(ContexteAutorisation contexte, UUID identifiant);

    /** Les absences de ces intervenants qui touchent la période, annulées comprises, par début croissant. */
    List<Absence> sur(ContexteAutorisation contexte, Collection<String> intervenants, Intervalle periode);
}
