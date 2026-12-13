package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un échec d'authentification au flux analytique, partagé par toutes les instances de l'API (critère 11.3, Devis 17.5;
 * Liquibase 249 et 276; ADR-0210) : une ligne par échec, sous l'empreinte du compte, jamais son nom en clair.
 *
 * <p>La table n'a pas de clé primaire : deux instances qui refusent au même instant le même compte y ajoutent deux
 * lignes, et chacune voit les deux. La clé déclarée ici (empreinte, instant) ne sert qu'à JPA : l'entité ne se charge
 * jamais, elle ne se lit qu'en projection et ne s'écrit qu'en instructions JPQL ({@link EchecsDuFluxRepository}), qui
 * ne supposent pas cette unicité.
 *
 * <p>L'instant garde son décalage ({@code timestamp with time zone}, {@code datetimeoffset(6)}) : il se lie en UTC
 * ({@link SqlTypes#TIMESTAMP_UTC}), le type que les deux SGBD rendent pour ces colonnes.
 */
@Entity
@Immutable
@Table(name = "echec_du_flux_analytique")
@IdClass(EchecDuFluxJpa.Cle.class)
public class EchecDuFluxJpa {

    /** Clé déclarée à JPA seul : l'empreinte du compte et l'instant de l'échec. */
    public record Cle(String cle, Instant survenuA) implements Serializable {
    }

    @Id
    @Column(name = "cle", length = 128)
    private String cle;

    @Id
    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "survenu_a")
    private Instant survenuA;

    protected EchecDuFluxJpa() {
    }
}
