package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Le report d'un consentement à la fusion de deux dossiers (US-647, Liquibase 380 / 381). */
@Entity
@Table(name = "report_de_consentement")
public class ReportDeConsentementJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "cause", nullable = false)
    private UUID cause;

    @Column(name = "conserve_id", nullable = false)
    private UUID conserveId;

    @Column(name = "origine", nullable = false)
    private UUID origine;

    @Column(name = "reporte")
    private UUID reporte;

    @Column(name = "reporte_le", nullable = false)
    private Instant reporteLe;

    @Column(name = "retabli_le")
    private Instant retabliLe;

    @Column(name = "retabli")
    private UUID retabli;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public UUID getCause() { return cause; }
    public void setCause(UUID cause) { this.cause = cause; }
    public UUID getConserveId() { return conserveId; }
    public void setConserveId(UUID conserveId) { this.conserveId = conserveId; }
    public UUID getOrigine() { return origine; }
    public void setOrigine(UUID origine) { this.origine = origine; }
    public UUID getReporte() { return reporte; }
    public void setReporte(UUID reporte) { this.reporte = reporte; }
    public Instant getReporteLe() { return reporteLe; }
    public void setReporteLe(Instant reporteLe) { this.reporteLe = reporteLe; }
    public Instant getRetabliLe() { return retabliLe; }
    public void setRetabliLe(Instant retabliLe) { this.retabliLe = retabliLe; }
    public UUID getRetabli() { return retabli; }
    public void setRetabli(UUID retabli) { this.retabli = retabli; }
}
