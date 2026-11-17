package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registre des instructions de destruction et de leurs journaux d'effacement, en ajout seul : une
 * instruction ne se modifie pas, un journal ne se retire pas (conservation minimale de 3 ans,
 * annexe 10.23.06 A).
 */
public interface DepotDestructions {

    void consigner(InstructionDeDestruction instruction);

    /** Inscrit le journal d'un effacement; appelé dans la transaction même de l'effacement. */
    void inscrire(JournalDEffacement journal);

    /** Les instructions d'un établissement, de la plus récente à la plus ancienne. */
    List<InstructionDeDestruction> de(IdentifiantEtablissement etablissement);

    /** Toutes les instructions, de la plus récente à la plus ancienne : la vue de l'exploitation. */
    List<InstructionDeDestruction> toutes();

    /** Une instruction, si elle relève de cet établissement — l'identifiant ne traverse pas les cloisons. */
    Optional<InstructionDeDestruction> instruction(IdentifiantEtablissement etablissement, UUID identifiant);

    Optional<JournalDEffacement> journal(InstructionDeDestruction instruction);
}
