package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'archivage d'un fil d'échanges (ADR-0182, Liquibase 224), en ajout seul : un par fil, le premier fait foi. Il ne
 * s'écrit que par {@link ArchivagesDeFilsRepository#archiver}.
 */
@Entity
@Immutable
@Table(name = "archivage_de_fil_d_echange")
public class ArchivageDeFilDEchangeJpa {

    @Id
    @Column(name = "fil_id")
    private UUID fil;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "archive_par", length = 128, nullable = false)
    private String archivePar;

    @Column(name = "archive_le", nullable = false)
    private Instant archiveLe;

    protected ArchivageDeFilDEchangeJpa() {
    }
}
