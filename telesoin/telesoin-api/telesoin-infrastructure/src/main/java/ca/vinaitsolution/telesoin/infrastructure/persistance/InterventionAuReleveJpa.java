package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une intervention planifiée lue par le relevé des horaires (critère 17.6, Liquibase 086; ADR-0229, ADR-0231) : son
 * service, son mode et son lieu, que chacune de ses occurrences reprend. En lecture seule.
 */
@Entity
@Immutable
@Table(name = "intervention_planifiee")
public class InterventionAuReleveJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID serviceValeurId;

    @Column(name = "mode_valeur_id", nullable = false)
    private UUID modeValeurId;

    @Column(name = "lieu", nullable = false, length = 300)
    private String lieu;

    public UUID getIdentifiant() { return identifiant; }
    public UUID getServiceValeurId() { return serviceValeurId; }
    public UUID getModeValeurId() { return modeValeurId; }
    public String getLieu() { return lieu; }
}
