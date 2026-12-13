package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un message du journal des interfaces (critères 19.4, 19.5 et 19.12, ADR-0063, Liquibase 107), en ajout seul : sa
 * provenance (flux, source, identifiant de message) est unique dans l'établissement. Il ne s'écrit que par
 * {@link MessagesDInterfaceRepository#consigner} et ne se lit qu'en projection, sans son contenu chiffré hors de
 * {@link MessagesDInterfaceRepository#contenu}. Son type est aussi celui qu'un changement de situation cite
 * ({@link ChangementsDeSituationRepository}).
 */
@Entity
@Immutable
@Table(name = "message_d_interface")
public class MessageDInterfaceJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "flux", length = 64, nullable = false)
    private String flux;

    @Column(name = "direction", length = 8, nullable = false)
    private String direction;

    @Column(name = "source", length = 199, nullable = false)
    private String source;

    @Column(name = "type_de_message", length = 64, nullable = false)
    private String typeDeMessage;

    @Column(name = "identifiant_de_message", length = 199, nullable = false)
    private String identifiantDeMessage;

    @Column(name = "version", length = 16, nullable = false)
    private String version;

    @Column(name = "date_du_message")
    private Instant dateDuMessage;

    @Column(name = "recu_le", nullable = false)
    private Instant recuLe;

    /* char(64) sous PostgreSQL, nchar(64) sous SQL Server : la définition sert à la seule validation (voir PieceJointeJpa). */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "empreinte", length = 64, nullable = false, columnDefinition = "nchar(64)")
    private String empreinte;

    // Pas de « @Lob » : une longueur explicite se valide sur bytea et sur varbinary(max) (voir SelEnveloppeJpa).
    // La longueur ne sert qu'à la validation du schéma, Hibernate ne tronque rien; au-delà du plafond du dialecte
    // PostgreSQL elle ferait attendre un « blob » et la validation au démarrage échouerait.
    @Column(name = "contenu", length = 1024 * 1024, nullable = false)
    private byte[] contenu;

    protected MessageDInterfaceJpa() {
    }
}
