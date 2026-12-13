package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une version de la grille de prix d'un établissement (US-630, Liquibase 386 / 387), en ajout seul. */
@Entity
@Immutable
@Table(name = "grille_de_prix_usagers")
public class GrilleDePrixUsagersJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "modele", length = 16, nullable = false)
    private String modele;

    @Column(name = "seuil_d_alerte", nullable = false)
    private int seuilDAlerte;

    @Column(name = "saisie_le", nullable = false)
    private Instant saisieLe;

    @Column(name = "saisie_par", length = 128, nullable = false)
    private String saisiePar;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public String getModele() { return modele; }
    public void setModele(String modele) { this.modele = modele; }
    public int getSeuilDAlerte() { return seuilDAlerte; }
    public void setSeuilDAlerte(int seuilDAlerte) { this.seuilDAlerte = seuilDAlerte; }
    public Instant getSaisieLe() { return saisieLe; }
    public void setSaisieLe(Instant saisieLe) { this.saisieLe = saisieLe; }
    public String getSaisiePar() { return saisiePar; }
    public void setSaisiePar(String saisiePar) { this.saisiePar = saisiePar; }
}
