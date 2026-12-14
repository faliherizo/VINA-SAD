package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Ancre de la chaîne du journal d'utilisation après une épuration (Liquibase 082; ADR-0013, ADR-0036, ADR-0267), en
 * ajout seul : la vérification repart du rang et de l'empreinte de la dernière entrée retirée.
 *
 * <p>La colonne {@code transaction_de_pose} n'est pas décrite : la base la remplit elle-même ({@code txid_current()},
 * {@code current_transaction_id()}), et sa garde n'ouvre le journal qu'à la transaction qui a posé l'ancre.
 */
@Entity
@Immutable
@Table(name = "ancre_du_journal")
public class AncreDuJournalJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "epuration", nullable = false)
    private UUID epuration;

    @Column(name = "jusqu_au", nullable = false)
    private Instant jusquAu;

    @Column(name = "rang", nullable = false)
    private long rang;

    @Column(name = "empreinte", length = 128, nullable = false)
    private String empreinte;

    @Column(name = "entrees_epurees", nullable = false)
    private long entreesEpurees;

    @Column(name = "posee_a", nullable = false)
    private Instant poseeA;

    protected AncreDuJournalJpa() {
    }

    /** Ce que l'épuration pose avant de retirer ses entrées. */
    public record Pose(UUID identifiant, String etablissement, UUID epuration, Instant jusquAu, Instant poseeA) {
    }

    public static AncreDuJournalJpa de(Pose pose, TeteDeChaine ancre, long entreesEpurees) {
        AncreDuJournalJpa entite = new AncreDuJournalJpa();
        entite.identifiant = pose.identifiant();
        entite.etablissement = pose.etablissement();
        entite.epuration = pose.epuration();
        entite.jusquAu = pose.jusquAu();
        entite.poseeA = pose.poseeA();
        entite.rang = ancre.rang();
        entite.empreinte = ancre.empreinte().valeur();
        entite.entreesEpurees = entreesEpurees;
        return entite;
    }

    public TeteDeChaine versDomaine() {
        return new TeteDeChaine(rang, new Empreinte(empreinte));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
