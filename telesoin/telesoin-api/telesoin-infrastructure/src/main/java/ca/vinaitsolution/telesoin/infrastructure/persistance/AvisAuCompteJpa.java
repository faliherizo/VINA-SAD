package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Un avis au titulaire d'un compte (US-647, Liquibase 380 / 381). */
@Entity
@Table(name = "avis_au_compte")
public class AvisAuCompteJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "nature", length = 32, nullable = false)
    private String nature;

    @Column(name = "cause", nullable = false)
    private UUID cause;

    @Column(name = "emis_le", nullable = false)
    private Instant emisLe;

    @Column(name = "lu_le")
    private Instant luLe;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCompte() { return compte; }
    public void setCompte(String compte) { this.compte = compte; }
    public String getNature() { return nature; }
    public void setNature(String nature) { this.nature = nature; }
    public UUID getCause() { return cause; }
    public void setCause(UUID cause) { this.cause = cause; }
    public Instant getEmisLe() { return emisLe; }
    public void setEmisLe(Instant emisLe) { this.emisLe = emisLe; }
    public Instant getLuLe() { return luLe; }
    public void setLuLe(Instant luLe) { this.luLe = luLe; }
}
