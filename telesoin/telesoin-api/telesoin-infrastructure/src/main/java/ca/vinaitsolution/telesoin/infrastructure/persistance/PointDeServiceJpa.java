package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Point de service rattaché à un territoire. */
@Entity
@Table(name = "point_de_service")
@IdClass(TerritoireJpa.Cle.class)
public class PointDeServiceJpa {

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "code_territoire", nullable = false, length = 64)
    private String codeTerritoire;

    @Column(name = "libelle", nullable = false, length = 256)
    private String libelle;

    @Column(name = "adresse", length = 512)
    private String adresse;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCodeTerritoire() { return codeTerritoire; }
    public void setCodeTerritoire(String codeTerritoire) { this.codeTerritoire = codeTerritoire; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
}
