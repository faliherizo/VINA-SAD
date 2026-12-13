package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une instruction de destruction au registre (Liquibase 051 et 131; ADR-0091), en ajout seul : la base refuse toute
 * modification ou suppression. Les pièces jointes qu'elle vise sont nommées à côté
 * ({@link PieceViseeParDestructionJpa}).
 */
@Entity
@Immutable
@Table(name = "instruction_destruction")
public class InstructionDeDestructionJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "portee", length = 16, nullable = false)
    private PorteeDeLaDestruction portee;

    @Column(name = "usager")
    private UUID usager;

    @Column(name = "donnee_par", length = 300, nullable = false)
    private String donneePar;

    @Column(name = "recue_le", nullable = false)
    private LocalDate recueLe;

    @Column(name = "echeance", nullable = false)
    private LocalDate echeance;

    @Column(name = "consignee_par", length = 100, nullable = false)
    private String consigneePar;

    @Column(name = "consignee_a", nullable = false)
    private Instant consigneeA;

    protected InstructionDeDestructionJpa() {
    }

    static InstructionDeDestructionJpa de(InstructionDeDestruction instruction) {
        Consignation consignation = instruction.consignation();
        TermesDeLInstruction termes = instruction.termes();
        InstructionDeDestructionJpa ligne = new InstructionDeDestructionJpa();
        ligne.identifiant = consignation.identifiant();
        ligne.etablissement = consignation.etablissement().code();
        ligne.portee = termes.cible().portee();
        ligne.usager = termes.cible().usager().orElse(null);
        ligne.donneePar = termes.donneePar();
        ligne.recueLe = termes.recueLe();
        ligne.echeance = termes.echeance();
        ligne.consigneePar = consignation.par();
        ligne.consigneeA = consignation.a();
        return ligne;
    }

    /** Seule une destruction de pièces jointes nomme des pièces. */
    boolean visePieces() {
        return portee == PorteeDeLaDestruction.PIECES_JOINTES;
    }

    InstructionDeDestruction versDomaine(Set<UUID> pieces) {
        CibleDeLaDestruction cible = switch (portee) {
            case USAGER -> CibleDeLaDestruction.usager(usager);
            case ETABLISSEMENT -> CibleDeLaDestruction.etablissement();
            case PIECES_JOINTES -> CibleDeLaDestruction.piecesJointes(usager, pieces);
        };
        return new InstructionDeDestruction(
                new Consignation(identifiant, new IdentifiantEtablissement(etablissement), consigneePar, consigneeA),
                new TermesDeLInstruction(cible, donneePar, recueLe, echeance));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
