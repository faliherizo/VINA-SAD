package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une occurrence touchée par une suspension ou par sa reprise (critère 2.7, Liquibase 090), en ajout seul : le geste
 * dit laquelle ({@code SUSPENSION} ou {@code REPRISE}).
 */
@Entity
@Immutable
@Table(name = "occurrence_suspendue")
public class OccurrenceSuspendueJpa extends EntiteAIdentifiantAttribue<UUID> {

    static final String SUSPENSION = "SUSPENSION";
    static final String REPRISE = "REPRISE";

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "suspension_id", nullable = false)
    private UUID suspension;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "geste", length = 16, nullable = false)
    private String geste;

    protected OccurrenceSuspendueJpa() {
    }

    static OccurrenceSuspendueJpa de(UUID ligne, SuspensionDesServices suspension, UUID occurrence, String geste) {
        OccurrenceSuspendueJpa fiche = new OccurrenceSuspendueJpa();
        fiche.identifiant = ligne;
        fiche.suspension = suspension.identifiant();
        fiche.occurrence = occurrence;
        fiche.etablissement = suspension.etablissement().code();
        fiche.usagerId = suspension.usager().valeur();
        fiche.geste = geste;
        return fiche;
    }

    UUID suspension() {
        return suspension;
    }

    UUID occurrence() {
        return occurrence;
    }

    String geste() {
        return geste;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
