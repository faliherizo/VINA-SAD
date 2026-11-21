package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import java.util.List;

/**
 * Ce que lisent et écrivent les gestes de continuité en plus de la planification (ADR-0044) : les
 * suspensions et les transferts, la charge que l'intervenant porte dans les autres modules — un adaptateur
 * par module, que le transfert appelle sans les connaître —, et la transaction unique d'un transfert.
 */
public record SourcesDeLaContinuite(DepotContinuite depot, List<ChargeDUnAutreModule> autresCharges,
                                    TransactionUnique transaction) {

    public SourcesDeLaContinuite {
        autresCharges = autresCharges == null ? List.of() : List.copyOf(autresCharges);
    }
}
