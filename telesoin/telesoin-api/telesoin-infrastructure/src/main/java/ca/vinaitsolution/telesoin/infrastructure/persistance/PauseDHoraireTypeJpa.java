package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Pause;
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
 * Une pause d'un quart d'horaire type, à son rang (critère 5.1, Liquibase 080), en ajout seul. Son identifiant est
 * dérivé du quart et du rang ({@link IdentifiantsDerives}).
 */
@Entity
@Immutable
@Table(name = "horaire_type_pause")
public class PauseDHoraireTypeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "quart_id", nullable = false)
    private UUID quart;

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

    protected PauseDHoraireTypeJpa() {
    }

    static PauseDHoraireTypeJpa de(QuartDHoraireTypeJpa quart, String etablissement, int rang, Pause pause) {
        PauseDHoraireTypeJpa ligne = new PauseDHoraireTypeJpa();
        ligne.identifiant = IdentifiantsDerives.derive(quart.identifiant(), "pause", rang);
        ligne.quart = quart.identifiant();
        ligne.etablissement = etablissement;
        ligne.rang = rang;
        ligne.debut = pause.debut();
        ligne.fin = pause.fin();
        return ligne;
    }

    UUID quart() {
        return quart;
    }

    Pause versDomaine() {
        return new Pause(debut, fin);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
