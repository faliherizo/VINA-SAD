package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une tentative de connexion sur un compte inconnu (devis 18.13, US-474, Liquibase 155), en ajout seul, sans
 * établissement. L'identifiant saisi n'y est jamais : seulement son empreinte HMAC-SHA256. Elle ne s'écrit que par
 * {@link TentativesSurCompteInconnuRepository#consigner} et ne se lit que projetée.
 */
@Entity
@Immutable
@Table(name = "tentative_sur_compte_inconnu")
public class TentativeSurCompteInconnuJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "survenue_a", nullable = false)
    private Instant survenueA;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "voie", length = 32, nullable = false)
    private String voie;

    protected TentativeSurCompteInconnuJpa() {
    }
}
