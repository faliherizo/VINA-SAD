package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DecisionSurLAcces;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un accès de soutien demandé à un établissement (critère 16.7, Liquibase 083; ADR-0037), en ajout seul : ses portées
 * et ses décisions sont des lignes à part ({@link PorteeDAccesDeSoutienJpa}, {@link DecisionSurAccesDeSoutienJpa}).
 */
@Entity
@Immutable
@Table(name = "acces_de_soutien")
public class AccesDeSoutienJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "demandeur", length = 128, nullable = false)
    private String demandeur;

    @Column(name = "motif", length = 1000, nullable = false)
    private String motif;

    @Column(name = "reference_du_billet", length = 64, nullable = false)
    private String referenceDuBillet;

    @Column(name = "heures_demandees", nullable = false)
    private int heuresDemandees;

    @Column(name = "demande_le", nullable = false)
    private Instant demandeLe;

    protected AccesDeSoutienJpa() {
    }

    static AccesDeSoutienJpa de(AccesDeSoutien acces) {
        AccesDeSoutienJpa ligne = new AccesDeSoutienJpa();
        ligne.identifiant = acces.identifiant();
        ligne.etablissement = acces.etablissement().code();
        ligne.demandeur = acces.demandeur();
        ligne.motif = acces.demande().motif();
        ligne.referenceDuBillet = acces.demande().referenceDuBillet();
        ligne.heuresDemandees = acces.demande().heures();
        ligne.demandeLe = acces.demandeLe();
        return ligne;
    }

    AccesDeSoutien versDomaine(Set<PorteeDuSoutien> portees, List<DecisionSurLAcces> decisions) {
        return new AccesDeSoutien(identifiant, new IdentifiantEtablissement(etablissement), demandeur,
                new DemandeDeSoutien(motif, referenceDuBillet, portees, heuresDemandees), demandeLe, decisions);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
