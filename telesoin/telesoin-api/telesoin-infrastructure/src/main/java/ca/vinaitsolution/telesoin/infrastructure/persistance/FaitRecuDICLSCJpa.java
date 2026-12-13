package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un fait reçu d'I-CLSC, proposé à l'équipe (critère 19.8, ADR-0112, Liquibase 151), en ajout seul : un par clé dans
 * l'établissement ({@code uq_fait_recu_d_iclsc_cle}). Il ne s'écrit que par {@link FaitsRecusDICLSCRepository#proposer}.
 */
@Entity
@Immutable
@Table(name = "fait_recu_d_iclsc")
public class FaitRecuDICLSCJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "cle", length = 199, nullable = false)
    private String cle;

    @Column(name = "nature", length = 16, nullable = false)
    private String nature;

    @Column(name = "identifiant_iclsc", length = 199, nullable = false)
    private String identifiantICLSC;

    @Column(name = "objet", length = 199, nullable = false)
    private String objet;

    @Column(name = "survenu", nullable = false)
    private Instant survenu;

    @Column(name = "code_de_service", length = 64, nullable = false)
    private String codeDeService;

    @Column(name = "detail", length = 500, nullable = false)
    private String detail;

    @Column(name = "lot_id", nullable = false)
    private UUID lot;

    @Column(name = "recu_le", nullable = false)
    private Instant recuLe;

    protected FaitRecuDICLSCJpa() {
    }

    /** Le fait proposé, décidé si cette décision est donnée. */
    FaitICLSCPropose versDomaine(DecisionSurFaitICLSCJpa decision) {
        return new FaitICLSCPropose(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usager), new FaitRecuDICLSC(cle, FaitRecuDICLSC.Nature.valueOf(nature),
                identifiantICLSC, objet, survenu, codeDeService, detail), lot, recuLe,
                Optional.ofNullable(decision).map(DecisionSurFaitICLSCJpa::versDomaine));
    }
}
