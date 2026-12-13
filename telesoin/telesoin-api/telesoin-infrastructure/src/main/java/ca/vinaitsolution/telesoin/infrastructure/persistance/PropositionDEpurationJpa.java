package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DecisionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une proposition d'épuration (Liquibase 082; ADR-0036), en ajout seul : ses éléments, sa décision et son rapport
 * s'y ajoutent, chacun dans sa table.
 */
@Entity
@Immutable
@Table(name = "proposition_d_epuration")
public class PropositionDEpurationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "proposee_par", length = 128, nullable = false)
    private String proposeePar;

    @Column(name = "proposee_a", nullable = false)
    private Instant proposeeA;

    protected PropositionDEpurationJpa() {
    }

    static PropositionDEpurationJpa de(Consignation consignation) {
        PropositionDEpurationJpa ligne = new PropositionDEpurationJpa();
        ligne.identifiant = consignation.identifiant();
        ligne.etablissement = consignation.etablissement().code();
        ligne.proposeePar = consignation.par();
        ligne.proposeeA = consignation.a();
        return ligne;
    }

    PropositionDEpuration versDomaine(List<ElementDEpuration> elements, Optional<DecisionDEpuration> decision) {
        return new PropositionDEpuration(new Consignation(identifiant, new IdentifiantEtablissement(etablissement),
                proposeePar, proposeeA), elements, decision);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
