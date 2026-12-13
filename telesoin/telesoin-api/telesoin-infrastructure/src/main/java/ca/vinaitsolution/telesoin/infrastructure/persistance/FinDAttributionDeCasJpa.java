package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La fin d'une attribution de cas (critère 5.10, Liquibase 091), en ajout seul; une attribution n'en a qu'une, la base
 * y veille ({@code uq_fin_attribution_de_cas}).
 */
@Entity
@Immutable
@Table(name = "fin_attribution_de_cas")
public class FinDAttributionDeCasJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "attribution_id", nullable = false)
    private UUID attribution;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "fin", nullable = false)
    private LocalDate fin;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "terminee_par", length = 128, nullable = false)
    private String termineePar;

    @Column(name = "terminee_a", nullable = false)
    private Instant termineeA;

    protected FinDAttributionDeCasJpa() {
    }

    static FinDAttributionDeCasJpa de(UUID ligne, AttributionDeCas terminee, AttributionDeCas.Fin fin) {
        FinDAttributionDeCasJpa fiche = new FinDAttributionDeCasJpa();
        fiche.identifiant = ligne;
        fiche.attribution = terminee.identifiant();
        fiche.etablissement = terminee.etablissement().code();
        fiche.usagerId = terminee.usager().valeur();
        fiche.fin = fin.le();
        fiche.motif = fin.motif();
        fiche.termineePar = fin.terminee().par();
        fiche.termineeA = fin.terminee().le();
        return fiche;
    }

    AttributionDeCas.Fin versDomaine() {
        return new AttributionDeCas.Fin(fin, motif, new Trace(termineePar, termineeA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
