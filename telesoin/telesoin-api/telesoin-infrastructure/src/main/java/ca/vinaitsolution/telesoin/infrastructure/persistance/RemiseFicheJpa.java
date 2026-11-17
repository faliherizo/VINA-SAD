package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Fait de remise d'une fiche éducative à un usager. */
@Entity
@Table(name = "remise_fiche")
public class RemiseFicheJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "code_fiche", nullable = false, length = 64)
    private String codeFiche;

    @Column(name = "numero_version", nullable = false)
    private int numeroVersion;

    @Column(name = "remise_par", nullable = false, length = 128)
    private String remisePar;

    @Column(name = "remise_a", nullable = false)
    private Instant remiseA;

    @Column(name = "lue_a")
    private Instant lueA;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCodeFiche() { return codeFiche; }
    public void setCodeFiche(String codeFiche) { this.codeFiche = codeFiche; }
    public int getNumeroVersion() { return numeroVersion; }
    public void setNumeroVersion(int numeroVersion) { this.numeroVersion = numeroVersion; }
    public String getRemisePar() { return remisePar; }
    public void setRemisePar(String remisePar) { this.remisePar = remisePar; }
    public Instant getRemiseA() { return remiseA; }
    public void setRemiseA(Instant remiseA) { this.remiseA = remiseA; }
    public Instant getLueA() { return lueA; }
    public void setLueA(Instant lueA) { this.lueA = lueA; }
}
