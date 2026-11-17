package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Instruction de destruction telle que l'exploitation la saisit.
 *
 * @param usager       usager visé, pour une destruction ciblée
 * @param echeance     délai fixé par l'organisme, pour une destruction ciblée
 * @param finDuContrat fin du contrat, pour une destruction de l'établissement dont aucun contrat n'est
 *                     inscrit au registre; celui du registre l'emporte
 */
public record DemandeDInstruction(PorteeDeLaDestruction portee, UUID usager, String donneePar, LocalDate recueLe,
                                  LocalDate echeance, LocalDate finDuContrat) {
}
