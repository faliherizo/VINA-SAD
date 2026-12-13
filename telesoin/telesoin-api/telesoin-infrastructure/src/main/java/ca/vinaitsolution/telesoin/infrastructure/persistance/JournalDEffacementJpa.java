package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.SortDesSessions;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le journal d'effacement d'une instruction exécutée (Liquibase 051, 063 et 069), en ajout seul : un seul par
 * instruction. Le détail, table par table, est dans {@link TableDuJournalDEffacementJpa}.
 */
@Entity
@Immutable
@Table(name = "journal_effacement")
public class JournalDEffacementJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "instruction")
    private UUID instruction;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "executee_par", length = 100, nullable = false)
    private String executeePar;

    @Column(name = "debut", nullable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false)
    private Instant fin;

    @Column(name = "methode", nullable = false, columnDefinition = "text")
    private String methode;

    @Column(name = "conserver_jusqu_au", nullable = false)
    private LocalDate conserverJusquAu;

    @Column(name = "fuseau", length = 64, nullable = false)
    private String fuseau;

    @Enumerated(EnumType.STRING)
    @Column(name = "sessions", length = 16, nullable = false)
    private SortDesSessions sessions;

    protected JournalDEffacementJpa() {
    }

    static JournalDEffacementJpa de(JournalDEffacement journal) {
        JournalDEffacementJpa ligne = new JournalDEffacementJpa();
        ligne.instruction = journal.instruction().consignation().identifiant();
        ligne.etablissement = journal.instruction().consignation().etablissement().code();
        ligne.executeePar = journal.executeePar();
        ligne.debut = journal.effacement().debut();
        ligne.fin = journal.effacement().fin();
        ligne.methode = JournalDEffacement.METHODE;
        ligne.conserverJusquAu = journal.conserverJusquAu();
        ligne.fuseau = journal.fuseau().getId();
        ligne.sessions = journal.sessions();
        return ligne;
    }

    JournalDEffacement versDomaine(InstructionDeDestruction instruction, List<OperationDEffacement> operations,
                                   List<Conservation> conservations) {
        return new JournalDEffacement(instruction, executeePar, new Effacement(operations, conservations, debut, fin),
                conserverJusquAu, ZoneId.of(fuseau), sessions);
    }

    @Override
    public UUID getId() {
        return instruction;
    }
}
