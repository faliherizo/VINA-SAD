package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Port de l'épuration du journal d'utilisation (Devis 16.14, ADR-0013, ADR-0036).
 *
 * <p>L'adaptateur retire, en une transaction, les entrées antérieures au seuil qui forment le
 * <strong>début</strong> de la chaîne, et inscrit d'abord l'ancre : le rang et l'empreinte de la
 * dernière entrée retirée. La vérification d'intégrité repart de cette ancre; la chaîne qui reste se
 * vérifie donc entière, et toute entrée retirée hors de ce début la romprait.
 */
public interface EpurateurDuJournal {

    /** Ce que l'épuration a retiré, et l'ancre d'où la chaîne restante se vérifie. */
    record EpurationDuJournal(long entrees, TeteDeChaine ancre) {
    }

    /**
     * @param geles usagers gelés : l'épuration s'arrête avant la première entrée qui désigne l'un d'eux (ADR-0115)
     */
    EpurationDuJournal epurer(EpurationApprouvee approbation, Instant avant, Set<UUID> geles);
}
