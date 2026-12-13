package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Un rôle proposé par un groupe du fournisseur, et sa décision (US-629, Liquibase 384 / 385). */
@Entity
@Table(name = "proposition_de_role")
public class PropositionDeRoleJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "role", nullable = false)
    private UUID role;

    @Column(name = "groupe", length = 64, nullable = false)
    private String groupe;

    @Column(name = "proposee_le", nullable = false)
    private Instant proposeeLe;

    @Column(name = "decision", length = 16)
    private String decision;

    @Column(name = "decidee_par", length = 128)
    private String decideePar;

    @Column(name = "decidee_le")
    private Instant decideeLe;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCompte() { return compte; }
    public void setCompte(String compte) { this.compte = compte; }
    public UUID getRole() { return role; }
    public void setRole(UUID role) { this.role = role; }
    public String getGroupe() { return groupe; }
    public void setGroupe(String groupe) { this.groupe = groupe; }
    public Instant getProposeeLe() { return proposeeLe; }
    public void setProposeeLe(Instant proposeeLe) { this.proposeeLe = proposeeLe; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getDecideePar() { return decideePar; }
    public void setDecideePar(String decideePar) { this.decideePar = decideePar; }
    public Instant getDecideeLe() { return decideeLe; }
    public void setDecideeLe(Instant decideeLe) { this.decideeLe = decideeLe; }
}
