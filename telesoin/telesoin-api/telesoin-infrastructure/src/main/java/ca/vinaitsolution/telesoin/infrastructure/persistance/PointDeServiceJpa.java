package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Unité administrative (point de service) rattachée à un territoire, avec son type et ses services. */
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

    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Column(name = "type_valeur_id")
    private UUID type;

    /* La table fille porte l'établissement dans sa clé de jointure : l'export la filtre directement. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "point_de_service_service", joinColumns = {
            @JoinColumn(name = "code_point_de_service", referencedColumnName = "code"),
            @JoinColumn(name = "etablissement", referencedColumnName = "etablissement")})
    @Column(name = "service_valeur_id")
    private Set<UUID> services = new HashSet<>();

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
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public UUID getType() { return type; }
    public void setType(UUID type) { this.type = type; }
    public Set<UUID> getServices() { return services; }
}
