package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Une suspension de compte et sa levée (US-647, Liquibase 380 / 381). */
@Entity
@Table(name = "suspension_de_compte")
public class SuspensionDeCompteJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "motif", length = 32, nullable = false)
    private String motif;

    @Column(name = "cause", nullable = false)
    private UUID cause;

    @Column(name = "suspendue_le", nullable = false)
    private Instant suspendueLe;

    @Column(name = "levee_le")
    private Instant leveeLe;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCompte() { return compte; }
    public void setCompte(String compte) { this.compte = compte; }
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
    public UUID getCause() { return cause; }
    public void setCause(UUID cause) { this.cause = cause; }
    public Instant getSuspendueLe() { return suspendueLe; }
    public void setSuspendueLe(Instant suspendueLe) { this.suspendueLe = suspendueLe; }
    public Instant getLeveeLe() { return leveeLe; }
    public void setLeveeLe(Instant leveeLe) { this.leveeLe = leveeLe; }
}
