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
 * Une fenêtre du compteur de quotas partagé (Devis 19.2, 17.5; Liquibase 093 et 251; ADR-0049, ADR-0267) : le nombre
 * de requêtes d'un client, sous son empreinte, dans une fenêtre.
 *
 * <p>L'entité ne se charge jamais : elle ne s'écrit et ne se lit qu'en instructions JPQL ({@link
 * CompteurDeDebitRepository}), l'incrément en une seule instruction {@code update … set nombre = nombre + 1}. Les
 * instants gardent leur décalage ({@code timestamp with time zone}, {@code datetimeoffset(6)}) : ils se lient en UTC
 * ({@link SqlTypes#TIMESTAMP_UTC}), comme ceux d'{@link EchecDuFluxJpa}.
 */
@Entity
@Table(name = "compteur_de_debit")
@IdClass(CompteurDeDebitJpa.Cle.class)
public class CompteurDeDebitJpa {

    /** Clé primaire : l'empreinte du client et du quota, et le début de la fenêtre. */
    public record Cle(String cle, Instant debutFenetre) implements Serializable {
    }

    @Id
    @Column(name = "cle", length = 128)
    private String cle;

    @Id
    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "debut_fenetre")
    private Instant debutFenetre;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "fin_fenetre", nullable = false)
    private Instant finFenetre;

    @Column(name = "nombre", nullable = false)
    private long nombre;

    protected CompteurDeDebitJpa() {
    }
}
