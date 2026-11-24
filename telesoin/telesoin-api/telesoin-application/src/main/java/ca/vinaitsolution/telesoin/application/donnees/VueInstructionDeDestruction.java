package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.SituationDeLInstruction;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Une instruction de destruction et, si elle est exécutée, son journal d'effacement (FONC-S06, S07).
 *
 * @param usager        usager visé, vide pour une destruction de l'établissement
 * @param finDuContrat  fin du contrat, pour une destruction de l'établissement seulement
 * @param joursRestants jours jusqu'à l'échéance : négatif une fois dépassée
 * @param execution     journal d'effacement, vide tant que l'instruction n'est pas exécutée
 * @param pieces        pièces jointes effacées, pour une destruction de pièces jointes seulement (ADR-0091)
 */
public record VueInstructionDeDestruction(UUID identifiant, String etablissement, PorteeDeLaDestruction portee,
                                          UUID usager, String donneePar, LocalDate recueLe, LocalDate echeance,
                                          LocalDate finDuContrat, String consigneePar, Instant consigneeA,
                                          SituationDeLInstruction situation, long joursRestants,
                                          VueExecution execution, List<UUID> pieces) {

    /** Ce que le journal d'effacement retient de l'exécution. */
    public record VueExecution(String executeePar, Instant debut, Instant fin, long lignesEffacees,
                               LocalDate conserverJusquAu, String methode, List<VueOperation> operations,
                               List<Conservation> conservations) {

        static VueExecution de(JournalDEffacement journal) {
            Effacement effacement = journal.effacement();
            return new VueExecution(journal.executeePar(), effacement.debut(), effacement.fin(),
                    effacement.lignesEffacees(), journal.conserverJusquAu(), JournalDEffacement.METHODE,
                    effacement.operations().stream().map(operation -> new VueOperation(operation.table(),
                            operation.lignes(), operation.empreinte().valeur(), operation.restantes())).toList(),
                    effacement.conservations());
        }
    }

    public record VueOperation(String table, long lignes, String empreinte, long restantes) {
    }

    static VueInstructionDeDestruction de(InstructionDeDestruction instruction, Optional<JournalDEffacement> journal,
                                          Clock horloge) {
        TermesDeLInstruction termes = instruction.termes();
        return new VueInstructionDeDestruction(instruction.consignation().identifiant(),
                instruction.consignation().etablissement().code(), termes.cible().portee(),
                termes.cible().usager().orElse(null), termes.donneePar(), termes.recueLe(), termes.echeance(),
                instruction.finDuContrat().orElse(null), instruction.consignation().par(),
                instruction.consignation().a(), instruction.situation(journal, horloge),
                instruction.joursRestants(horloge), journal.map(VueExecution::de).orElse(null),
                List.copyOf(termes.cible().pieces()));
    }
}
