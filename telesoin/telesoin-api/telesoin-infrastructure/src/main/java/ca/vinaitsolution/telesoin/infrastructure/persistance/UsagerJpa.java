package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Fiche d'usager : qui est la personne suivie. */
@Entity
@Table(name = "usager")
public class UsagerJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    /**
     * Numéro d'assurance maladie, clé de rapprochement avec le dossier clinique.
     *
     * <p>Conservé sans mise en forme — douze caractères — pour que la comparaison soit exacte : le
     * même numéro écrit « ABCD-1234-5678 » et « ABCD12345678 » produirait deux fiches.
     */
    @Column(name = "nam", nullable = false, length = 12)
    private String nam;

    @Column(name = "nom", nullable = false, length = 120)
    private String nom;

    @Column(name = "prenom", nullable = false, length = 120)
    private String prenom;

    @Column(name = "date_naissance", nullable = false)
    private LocalDate dateDeNaissance;

    @Column(name = "telephone", length = 40)
    private String telephone;

    @Column(name = "courriel", length = 254)
    private String courriel;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 32)
    private SourceUsager source;

    @Column(name = "creee_a", nullable = false)
    private Instant creeA;

    @Column(name = "creee_par", nullable = false, length = 128)
    private String creePar;

    @Column(name = "modifiee_a")
    private Instant modifieA;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID valeur) { this.identifiant = valeur; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String valeur) { this.etablissement = valeur; }
    public String getNam() { return nam; }
    public void setNam(String valeur) { this.nam = valeur; }
    public String getNom() { return nom; }
    public void setNom(String valeur) { this.nom = valeur; }
    public String getPrenom() { return prenom; }
    public void setPrenom(String valeur) { this.prenom = valeur; }
    public LocalDate getDateDeNaissance() { return dateDeNaissance; }
    public void setDateDeNaissance(LocalDate valeur) { this.dateDeNaissance = valeur; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String valeur) { this.telephone = valeur; }
    public String getCourriel() { return courriel; }
    public void setCourriel(String valeur) { this.courriel = valeur; }
    public SourceUsager getSource() { return source; }
    public void setSource(SourceUsager valeur) { this.source = valeur; }
    public Instant getCreeA() { return creeA; }
    public void setCreeA(Instant valeur) { this.creeA = valeur; }
    public String getCreePar() { return creePar; }
    public void setCreePar(String valeur) { this.creePar = valeur; }
    public Instant getModifieA() { return modifieA; }
    public void setModifieA(Instant valeur) { this.modifieA = valeur; }
}
