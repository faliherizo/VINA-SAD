package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Un groupe du fournisseur qui propose un rôle (US-629, Liquibase 384 / 385). */
@Entity
@Table(name = "correspondance_groupe_role")
public class CorrespondanceGroupeRoleJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "groupe", length = 64, nullable = false)
    private String groupe;

    @Column(name = "libelle_groupe", length = 120)
    private String libelleGroupe;

    @Column(name = "role", nullable = false)
    private UUID role;

    @Column(name = "declaree_par", length = 128, nullable = false)
    private String declareePar;

    @Column(name = "declaree_le", nullable = false)
    private Instant declareeLe;

    @Column(name = "retiree_par", length = 128)
    private String retireePar;

    @Column(name = "retiree_le")
    private Instant retireeLe;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getGroupe() { return groupe; }
    public void setGroupe(String groupe) { this.groupe = groupe; }
    public String getLibelleGroupe() { return libelleGroupe; }
    public void setLibelleGroupe(String libelleGroupe) { this.libelleGroupe = libelleGroupe; }
    public UUID getRole() { return role; }
    public void setRole(UUID role) { this.role = role; }
    public String getDeclareePar() { return declareePar; }
    public void setDeclareePar(String declareePar) { this.declareePar = declareePar; }
    public Instant getDeclareeLe() { return declareeLe; }
    public void setDeclareeLe(Instant declareeLe) { this.declareeLe = declareeLe; }
    public void setRetireePar(String retireePar) { this.retireePar = retireePar; }
    public Instant getRetireeLe() { return retireeLe; }
    public void setRetireeLe(Instant retireeLe) { this.retireeLe = retireeLe; }
}
