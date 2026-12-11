package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.DecisionSurCorrection;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** La décision sur une correction de service rendu (critère 7.5, Liquibase 089), en ajout seul. */
@Entity
@Immutable
@Table(name = "decision_correction_service")
public class DecisionSurCorrectionJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "version_id", nullable = false)
    private UUID versionId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "approuvee", nullable = false)
    private boolean approuvee;

    @Column(name = "decidee_par", length = 128, nullable = false)
    private String decideePar;

    @Column(name = "decidee_a", nullable = false)
    private Instant decideeA;

    @Column(name = "motif", length = 500)
    private String motif;

    protected DecisionSurCorrectionJpa() {
    }

    static DecisionSurCorrectionJpa de(ServiceRendu service, DecisionSurCorrection decision) {
        DecisionSurCorrectionJpa ligne = new DecisionSurCorrectionJpa();
        ligne.identifiant = decision.identifiant();
        ligne.versionId = decision.version();
        ligne.etablissement = service.entete().etablissement().code();
        ligne.usagerId = service.entete().usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.approuvee = decision.approuvee();
        ligne.decideePar = decision.par();
        ligne.decideeA = decision.le();
        ligne.motif = decision.motif().orElse(null);
        return ligne;
    }

    UUID versionId() {
        return versionId;
    }

    DecisionSurCorrection versDomaine() {
        return new DecisionSurCorrection(identifiant, versionId, approuvee, decideePar, decideeA,
                Optional.ofNullable(motif));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
