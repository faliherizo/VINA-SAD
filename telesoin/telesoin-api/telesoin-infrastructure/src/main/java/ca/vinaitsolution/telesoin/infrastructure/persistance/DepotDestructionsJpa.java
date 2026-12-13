package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des instructions de destruction et des journaux d'effacement (Liquibase 051 et 131; ADR-0229), en ajout
 * seul : ni mise à jour ni suppression — la base le refuse d'ailleurs elle-même. L'effacement lui-même reste dans
 * {@code EffaceurDeDonneesJdbc} (couche de sécurité de la base) : le journal s'inscrit dans sa transaction, sur sa
 * connexion, avant que l'annonce de la destruction ne soit retirée.
 */
@Repository
public class DepotDestructionsJpa implements DepotDestructions {

    private final InstructionsDeDestructionRepository instructions;
    private final PiecesViseesParDestructionRepository pieces;
    private final JournauxDEffacementRepository journaux;
    private final TablesDesJournauxDEffacementRepository tables;

    public DepotDestructionsJpa(InstructionsDeDestructionRepository instructions,
                                PiecesViseesParDestructionRepository pieces, JournauxDEffacementRepository journaux,
                                TablesDesJournauxDEffacementRepository tables) {
        this.instructions = instructions;
        this.pieces = pieces;
        this.journaux = journaux;
        this.tables = tables;
    }

    @Override
    @Transactional
    public void consigner(InstructionDeDestruction instruction) {
        Consignation consignation = instruction.consignation();
        instructions.saveAndFlush(InstructionDeDestructionJpa.de(instruction));
        // ADR-0091 : la base n'ouvre les verrous d'une pièce jointe qu'à l'instruction qui la nomme ici.
        Set<UUID> visees = instruction.termes().cible().pieces();
        if (visees.isEmpty()) {
            return;
        }
        UUID usager = instruction.termes().cible().usager().orElseThrow();
        pieces.saveAllAndFlush(visees.stream().map(piece -> PieceViseeParDestructionJpa.de(consignation.identifiant(),
                piece, consignation.etablissement().code(), usager)).toList());
    }

    @Override
    @Transactional
    public void inscrire(JournalDEffacement journal) {
        Consignation instruction = journal.instruction().consignation();
        String etablissement = instruction.etablissement().code();
        Effacement effacement = journal.effacement();
        journaux.saveAndFlush(JournalDEffacementJpa.de(journal));
        List<TableDuJournalDEffacementJpa> detail = new ArrayList<>();
        effacement.operations().forEach(operation -> detail.add(TableDuJournalDEffacementJpa.effacee(
                instruction.identifiant(), etablissement, operation)));
        effacement.conservations().forEach(conservation -> detail.add(TableDuJournalDEffacementJpa.conservee(
                instruction.identifiant(), etablissement, conservation)));
        tables.saveAllAndFlush(detail);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InstructionDeDestruction> de(IdentifiantEtablissement etablissement) {
        return instructions.findByEtablissementOrderByConsigneeADescIdentifiantAsc(etablissement.code()).stream()
                .map(this::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InstructionDeDestruction> toutes() {
        return instructions.findAllByOrderByConsigneeADescIdentifiantAsc().stream().map(this::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InstructionDeDestruction> instruction(IdentifiantEtablissement etablissement, UUID identifiant) {
        return instructions.findByEtablissementAndIdentifiant(etablissement.code(), identifiant).map(this::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<JournalDEffacement> journal(InstructionDeDestruction instruction) {
        UUID identifiant = instruction.consignation().identifiant();
        return journaux.findById(identifiant).map(journal -> {
            List<OperationDEffacement> operations = new ArrayList<>();
            List<Conservation> conservations = new ArrayList<>();
            for (TableDuJournalDEffacementJpa table : tables.findByInstructionOrderByNomTableAsc(identifiant)) {
                if (table.estEffacee()) {
                    operations.add(table.operation());
                } else {
                    conservations.add(table.conservation());
                }
            }
            return journal.versDomaine(instruction, operations, conservations);
        });
    }

    /* Les pièces visées ne se lisent que pour une destruction de pièces jointes. */
    private InstructionDeDestruction versDomaine(InstructionDeDestructionJpa instruction) {
        Set<UUID> visees = instruction.visePieces() ? new HashSet<>(pieces.findByInstruction(instruction.getId())
                .stream().map(PieceViseeParDestructionJpa::piece).toList()) : Set.of();
        return instruction.versDomaine(visees);
    }
}
