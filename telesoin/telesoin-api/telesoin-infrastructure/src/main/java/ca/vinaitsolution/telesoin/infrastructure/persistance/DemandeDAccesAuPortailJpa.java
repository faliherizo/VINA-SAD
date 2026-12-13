package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Une demande d'accès au portail (US-650, Liquibase 378 / 379) : ce que l'usager a saisi, et ce qu'il en advient. */
@Entity
@Table(name = "demande_d_acces_au_portail")
public class DemandeDAccesAuPortailJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "prenom", length = 100, nullable = false)
    private String prenom;

    @Column(name = "nom", length = 100, nullable = false)
    private String nom;

    @Column(name = "date_de_naissance", nullable = false)
    private LocalDate dateDeNaissance;

    @Column(name = "courriel", length = 254, nullable = false)
    private String courriel;

    @Column(name = "langue", length = 8, nullable = false)
    private String langue;

    @Column(name = "recue_a", nullable = false)
    private Instant recueA;

    @Column(name = "echeance", nullable = false)
    private Instant echeance;

    @Column(name = "etat", length = 16, nullable = false)
    private String etat;

    @Column(name = "examinee_a")
    private Instant examineeA;

    @Column(name = "traitee_a")
    private Instant traiteeA;

    @Column(name = "traitee_par", length = 128)
    private String traiteePar;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "motif_de_rejet", length = 500)
    private String motifDeRejet;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public LocalDate getDateDeNaissance() { return dateDeNaissance; }
    public void setDateDeNaissance(LocalDate dateDeNaissance) { this.dateDeNaissance = dateDeNaissance; }
    public String getCourriel() { return courriel; }
    public void setCourriel(String courriel) { this.courriel = courriel; }
    public String getLangue() { return langue; }
    public void setLangue(String langue) { this.langue = langue; }
    public Instant getRecueA() { return recueA; }
    public void setRecueA(Instant recueA) { this.recueA = recueA; }
    public Instant getEcheance() { return echeance; }
    public void setEcheance(Instant echeance) { this.echeance = echeance; }
    public String getEtat() { return etat; }
    public void setEtat(String etat) { this.etat = etat; }
    public Instant getExamineeA() { return examineeA; }
    public void setExamineeA(Instant examineeA) { this.examineeA = examineeA; }
    public Instant getTraiteeA() { return traiteeA; }
    public void setTraiteeA(Instant traiteeA) { this.traiteeA = traiteeA; }
    public String getTraiteePar() { return traiteePar; }
    public void setTraiteePar(String traiteePar) { this.traiteePar = traiteePar; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getMotifDeRejet() { return motifDeRejet; }
    public void setMotifDeRejet(String motifDeRejet) { this.motifDeRejet = motifDeRejet; }
}
