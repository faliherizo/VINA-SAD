package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Établissement locataire de la plateforme. */
@Entity
@Table(name = "locataire")
public class LocataireJpa {

    @Id
    @Column(name = "identifiant", length = 32)
    private String identifiant;

    @Column(name = "nom", nullable = false, length = 180)
    private String nom;

    @Column(name = "region", length = 120)
    private String region;

    @Column(name = "raccorde_a", nullable = false)
    private Instant raccordeA;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    public String getIdentifiant() { return identifiant; }
    public void setIdentifiant(String identifiant) { this.identifiant = identifiant; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Instant getRaccordeA() { return raccordeA; }
    public void setRaccordeA(Instant raccordeA) { this.raccordeA = raccordeA; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
}
