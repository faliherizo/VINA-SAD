package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Une connexion temps réel ouverte, partagée entre les instances de l'API (Devis 17.5; Liquibase 243 et 277;
 * ADR-0191) : une ligne par connexion, que son instance renouvelle. Table technique, sans établissement ni
 * cloisonnement, éphémère. L'entité ne se charge jamais : elle ne se lit qu'en projection et ne s'écrit qu'en
 * instructions JPQL ({@link PresencesTempsReelRepository}).
 *
 * <p>L'instant de renouvellement garde son décalage ({@code timestamp with time zone}, {@code datetimeoffset(6)}) : il
 * se lie en UTC ({@link SqlTypes#TIMESTAMP_UTC}), le type que les deux SGBD rendent pour ces colonnes.
 */
@Entity
@Table(name = "presence_temps_reel")
@IdClass(PresenceTempsReelJpa.Cle.class)
public class PresenceTempsReelJpa {

    /** Clé composite : l'instance qui tient la connexion et la session STOMP chez elle. */
    public record Cle(String instance, String sessionStomp) implements Serializable {
    }

    @Id
    @Column(name = "instance", length = 64)
    private String instance;

    @Id
    @Column(name = "session_stomp", length = 128)
    private String sessionStomp;

    @Column(name = "utilisateur", length = 320, nullable = false)
    private String utilisateur;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "renouvelee_a", nullable = false)
    private Instant renouveleeA;

    protected PresenceTempsReelJpa() {
    }
}
