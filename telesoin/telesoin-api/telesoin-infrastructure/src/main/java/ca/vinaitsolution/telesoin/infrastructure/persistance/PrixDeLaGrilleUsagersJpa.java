package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le coût d'un item pour une année du contrat, dans une version de grille (US-630, Liquibase 386 / 387). */
@Entity
@Immutable
@Table(name = "prix_de_la_grille_usagers")
public class PrixDeLaGrilleUsagersJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "item", nullable = false)
    private int item;

    @Column(name = "annee", nullable = false)
    private int annee;

    @Column(name = "cout_unitaire_annuel", precision = 14, scale = 2, nullable = false)
    private BigDecimal coutUnitaireAnnuel;

    @Column(name = "volume")
    private Long volume;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public int getItem() { return item; }
    public void setItem(int item) { this.item = item; }
    public int getAnnee() { return annee; }
    public void setAnnee(int annee) { this.annee = annee; }
    public BigDecimal getCoutUnitaireAnnuel() { return coutUnitaireAnnuel; }
    public void setCoutUnitaireAnnuel(BigDecimal cout) { this.coutUnitaireAnnuel = cout; }
    public Long getVolume() { return volume; }
    public void setVolume(Long volume) { this.volume = volume; }
}
