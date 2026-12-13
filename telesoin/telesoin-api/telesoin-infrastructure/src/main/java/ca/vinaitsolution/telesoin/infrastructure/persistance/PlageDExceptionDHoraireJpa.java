package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;

/**
 * Une plage d'une exception d'horaire, à son rang (critère 5.1, Liquibase 080), en ajout seul. Son identifiant est
 * dérivé de l'exception et du rang ({@link IdentifiantsDerives}).
 */
@Entity
@Immutable
@Table(name = "horaire_exception_plage")
public class PlageDExceptionDHoraireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "exception_id", nullable = false)
    private UUID exception;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "rang", nullable = false)
    private int rang;

    // Heure murale liée telle quelle (ADR-0252) : sans cela, hibernate.jdbc.time_zone la décale du fuseau de la JVM.
    @Column(name = "debut", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime debut;

    @Column(name = "fin", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime fin;

    protected PlageDExceptionDHoraireJpa() {
    }

    static PlageDExceptionDHoraireJpa de(ExceptionDHoraire exception, int rang) {
        PlageDuJour plage = exception.plages().get(rang - 1);
        PlageDExceptionDHoraireJpa ligne = new PlageDExceptionDHoraireJpa();
        ligne.identifiant = IdentifiantsDerives.derive(exception.identifiant(), "plage", rang);
        ligne.exception = exception.identifiant();
        ligne.etablissement = exception.etablissement().code();
        ligne.rang = rang;
        ligne.debut = plage.debut();
        ligne.fin = plage.fin();
        return ligne;
    }

    UUID exception() {
        return exception;
    }

    PlageDuJour versDomaine() {
        return new PlageDuJour(debut, fin);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
