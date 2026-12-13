package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le détail d'un journal d'effacement, table par table (Liquibase 051), en ajout seul : une table effacée (lignes,
 * empreinte SHA-256 du contenu effacé, recomptage) ou conservée (motif). La base refuse une ligne qui mêle les deux
 * ({@code journal_effacement_table_selon_sort}).
 */
@Entity
@Immutable
@Table(name = "journal_effacement_table")
@IdClass(TableDuJournalDEffacementJpa.Cle.class)
public class TableDuJournalDEffacementJpa extends EntiteAIdentifiantAttribue<TableDuJournalDEffacementJpa.Cle> {

    /** Clé composite : l'instruction et le nom de la table. */
    public record Cle(UUID instruction, String nomTable) implements Serializable {
    }

    static final String EFFACEE = "EFFACEE";
    static final String CONSERVEE = "CONSERVEE";

    @Id
    @Column(name = "instruction")
    private UUID instruction;

    @Id
    @Column(name = "nom_table", length = 128)
    private String nomTable;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "sort", length = 16, nullable = false)
    private String sort;

    @Column(name = "lignes")
    private Long lignes;

    @Column(name = "empreinte", length = 64)
    private String empreinte;

    @Column(name = "restantes")
    private Long restantes;

    @Column(name = "motif", columnDefinition = "text")
    private String motif;

    protected TableDuJournalDEffacementJpa() {
    }

    static TableDuJournalDEffacementJpa effacee(UUID instruction, String etablissement, OperationDEffacement operation) {
        TableDuJournalDEffacementJpa ligne = ligne(instruction, etablissement, operation.table(), EFFACEE);
        ligne.lignes = operation.lignes();
        ligne.empreinte = operation.empreinte().valeur();
        ligne.restantes = operation.restantes();
        return ligne;
    }

    static TableDuJournalDEffacementJpa conservee(UUID instruction, String etablissement, Conservation conservation) {
        TableDuJournalDEffacementJpa ligne = ligne(instruction, etablissement, conservation.table(), CONSERVEE);
        ligne.motif = conservation.motif();
        return ligne;
    }

    private static TableDuJournalDEffacementJpa ligne(UUID instruction, String etablissement, String table,
                                                      String sort) {
        TableDuJournalDEffacementJpa ligne = new TableDuJournalDEffacementJpa();
        ligne.instruction = instruction;
        ligne.etablissement = etablissement;
        ligne.nomTable = table;
        ligne.sort = sort;
        return ligne;
    }

    boolean estEffacee() {
        return EFFACEE.equals(sort);
    }

    OperationDEffacement operation() {
        return new OperationDEffacement(nomTable, lignes, new Empreinte(empreinte), restantes);
    }

    Conservation conservation() {
        return new Conservation(nomTable, motif);
    }

    @Override
    public Cle getId() {
        return new Cle(instruction, nomTable);
    }
}
