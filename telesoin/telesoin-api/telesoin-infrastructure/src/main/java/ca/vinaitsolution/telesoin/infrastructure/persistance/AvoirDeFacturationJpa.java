package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un avoir sur un relevé mensuel clos (US-630, Liquibase 386 / 387), en ajout seul. */
@Entity
@Immutable
@Table(name = "avoir_de_facturation")
public class AvoirDeFacturationJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "mois_corrige", length = 7, nullable = false)
    private String moisCorrige;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "montant", precision = 14, scale = 2, nullable = false)
    private BigDecimal montant;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "emis_le", nullable = false)
    private Instant emisLe;

    @Column(name = "emis_par", length = 128, nullable = false)
    private String emisPar;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getMoisCorrige() { return moisCorrige; }
    public void setMoisCorrige(String moisCorrige) { this.moisCorrige = moisCorrige; }
    public int getNumero() { return numero; }
    public void setNumero(int numero) { this.numero = numero; }
    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
    public Instant getEmisLe() { return emisLe; }
    public void setEmisLe(Instant emisLe) { this.emisLe = emisLe; }
    public String getEmisPar() { return emisPar; }
    public void setEmisPar(String emisPar) { this.emisPar = emisPar; }
}
