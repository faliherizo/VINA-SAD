package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La reprise des services suspendus (critère 2.7, Liquibase 090), en ajout seul; une suspension n'en a qu'une, la base
 * y veille ({@code uq_reprise_de_services_suspension}).
 */
@Entity
@Immutable
@Table(name = "reprise_de_services")
public class RepriseDeServicesJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "suspension_id", nullable = false)
    private UUID suspension;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "le", nullable = false)
    private LocalDate le;

    @Column(name = "note", length = 512)
    private String note;

    @Column(name = "reprise_par", length = 128, nullable = false)
    private String reprisePar;

    @Column(name = "reprise_a", nullable = false)
    private Instant repriseA;

    protected RepriseDeServicesJpa() {
    }

    static RepriseDeServicesJpa de(UUID ligne, SuspensionDesServices suspension, Reprise reprise) {
        RepriseDeServicesJpa fiche = new RepriseDeServicesJpa();
        fiche.identifiant = ligne;
        fiche.suspension = suspension.identifiant();
        fiche.etablissement = suspension.etablissement().code();
        fiche.usagerId = suspension.usager().valeur();
        fiche.le = reprise.le();
        fiche.note = reprise.note().orElse(null);
        fiche.reprisePar = reprise.geste().par();
        fiche.repriseA = reprise.geste().le();
        return fiche;
    }

    Reprise versDomaine() {
        return new Reprise(le, Optional.ofNullable(note), new Geste(reprisePar, repriseA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
