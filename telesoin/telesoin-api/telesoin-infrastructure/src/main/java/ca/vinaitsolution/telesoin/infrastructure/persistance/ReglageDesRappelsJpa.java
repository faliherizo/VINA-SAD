package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;

/**
 * Réglage des rappels, une ligne par établissement.
 *
 * <p>Le code d'établissement est la clé primaire, et non une colonne discriminante ordinaire :
 * un établissement ne peut avoir qu'un seul horaire de rappels, et la base le garantit plutôt
 * que le code applicatif.
 */
@Entity
@Table(name = "reglage_rappels")
public class ReglageDesRappelsJpa {

    @Id
    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    // Heure murale liée telle quelle (ADR-0252) : sans cela, hibernate.jdbc.time_zone la décale du fuseau de la JVM.
    @Column(name = "debut_journee", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime debutJournee;

    @Column(name = "fin_journee", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime finJournee;

    @Column(name = "avance_minutes", nullable = false)
    private int avanceMinutes;

    @Column(name = "grace_minutes", nullable = false)
    private int graceMinutes;

    /** Fuseau imposé aux rappels; {@code null} : celui de l'établissement (DYN-05, Liquibase 064). */
    @Column(name = "fuseau", length = 64)
    private String fuseau;

    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }

    public LocalTime getDebutJournee() { return debutJournee; }
    public void setDebutJournee(LocalTime debutJournee) { this.debutJournee = debutJournee; }

    public LocalTime getFinJournee() { return finJournee; }
    public void setFinJournee(LocalTime finJournee) { this.finJournee = finJournee; }

    public int getAvanceMinutes() { return avanceMinutes; }
    public void setAvanceMinutes(int avanceMinutes) { this.avanceMinutes = avanceMinutes; }

    public int getGraceMinutes() { return graceMinutes; }
    public void setGraceMinutes(int graceMinutes) { this.graceMinutes = graceMinutes; }

    public String getFuseau() { return fuseau; }
    public void setFuseau(String fuseau) { this.fuseau = fuseau; }
}
