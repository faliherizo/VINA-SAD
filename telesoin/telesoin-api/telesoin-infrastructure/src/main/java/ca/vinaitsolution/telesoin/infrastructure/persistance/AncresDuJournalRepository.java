package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Les ancres du journal d'utilisation, en ajout seul (ADR-0036, ADR-0267), consommées par l'épurateur du journal seul.
 */
public interface AncresDuJournalRepository extends Repository<AncreDuJournalJpa, UUID> {

    /** La dernière ancre de l'établissement : la plus haute, la plus récente à rang égal. */
    Optional<AncreDuJournalJpa> findFirstByEtablissementOrderByRangDescPoseeADesc(String etablissement);

    /** Pose l'ancre, écrite aussitôt : la garde du journal la lit avant la première suppression. */
    AncreDuJournalJpa saveAndFlush(AncreDuJournalJpa ancre);
}
