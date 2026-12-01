package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Ce que l'effaceur a fait, table par table, et ce qu'il a laissé, entre deux instants.
 *
 * @param debut instant où l'effacement a commencé
 * @param fin   instant où le recomptage a confirmé l'effacement
 */
public record Effacement(List<OperationDEffacement> operations, List<Conservation> conservations,
                         Instant debut, Instant fin) {

    public Effacement {
        if (operations == null || conservations == null || debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.effacement-dit-efface-laisse-quand",
                    "Un effacement dit ce qu'il a effacé, ce qu'il a laissé, et quand.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.donnees.effacement-finit-avant-avoir-commence",
                    "Un effacement ne finit pas avant d'avoir commencé.");
        }
        operations = List.copyOf(operations);
        conservations = List.copyOf(conservations);
    }

    public long lignesEffacees() {
        return operations.stream().mapToLong(OperationDEffacement::lignes).sum();
    }

    public boolean complet() {
        return operations.stream().allMatch(operation -> operation.restantes() == 0);
    }
}
