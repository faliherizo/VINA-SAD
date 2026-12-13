package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La prise de connaissance d'un avis d'affectation (critère 6.5; ADR-0069, Liquibase 113), en ajout seul : une par
 * avis, la première date fait foi. Elle ne s'écrit que par {@link AvisDAffectationRepository#prendreConnaissance}.
 */
@Entity
@Immutable
@Table(name = "prise_de_connaissance_d_avis")
public class PriseDeConnaissanceDAvisJpa {

    @Id
    @Column(name = "avis_id")
    private UUID avis;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected PriseDeConnaissanceDAvisJpa() {
    }
}
