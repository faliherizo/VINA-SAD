package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;

/**
 * Un quart d'une version d'horaire type, à son rang (critère 5.1, Liquibase 080), en ajout seul. Son identifiant est
 * dérivé de la version et du rang ({@link IdentifiantsDerives}); le jour est celui de la norme ISO (1 = lundi).
 */
@Entity
@Immutable
@Table(name = "horaire_type_quart")
public class QuartDHoraireTypeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "horaire_id", nullable = false)
    private UUID horaire;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "jour", nullable = false)
    private short jour;

    // Heure murale liée telle quelle (ADR-0252) : sans cela, hibernate.jdbc.time_zone la décale du fuseau de la JVM.
    @Column(name = "debut", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime debut;

    @Column(name = "fin", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime fin;

    protected QuartDHoraireTypeJpa() {
    }

    static QuartDHoraireTypeJpa de(HoraireType version, int rang) {
        Quart quart = version.quarts().get(rang - 1);
        QuartDHoraireTypeJpa ligne = new QuartDHoraireTypeJpa();
        ligne.identifiant = IdentifiantsDerives.derive(version.identifiant(), "quart", rang);
        ligne.horaire = version.identifiant();
        ligne.etablissement = version.etablissement().code();
        ligne.rang = rang;
        ligne.jour = (short) quart.jour().getValue();
        ligne.debut = quart.plage().debut();
        ligne.fin = quart.plage().fin();
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    UUID horaire() {
        return horaire;
    }

    Quart versDomaine(List<Pause> pauses) {
        return new Quart(DayOfWeek.of(jour), new PlageDuJour(debut, fin, pauses));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
