package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Tâche de suivi. */
@Entity
@Table(name = "tache")
public class TacheJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "libelle", nullable = false, length = 500)
    private String libelle;

    @Column(name = "echeance", nullable = false)
    private Instant echeance;

    @Column(name = "assigne_a", length = 128)
    private String assigneA;

    @Column(name = "equipe_assignee")
    private UUID equipeAssignee;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 16)
    private EtatTache etat;

    /** Code de l'état dans le cycle configuré (DYN-08); {@link #etat} en garde la nature. */
    @Column(name = "etat_du_cycle", nullable = false, length = 40)
    private String etatDuCycle;

    @Column(name = "version_du_cycle", nullable = false)
    private int versionDuCycle;

    @Enumerated(EnumType.STRING)
    @Column(name = "origine", nullable = false, updatable = false, length = 16)
    private OrigineTache origine;

    @Column(name = "fait_declencheur", updatable = false)
    private UUID faitDeclencheur;

    @Column(name = "motif_de_cloture", length = 512)
    private String motifDeCloture;

    @Column(name = "cloture_par", length = 128)
    private String cloturePar;

    @Column(name = "cloturee_a")
    private Instant clotureeA;

    @Column(name = "cree_par", nullable = false, updatable = false, length = 128)
    private String creePar;

    @Column(name = "creee_a", nullable = false, updatable = false)
    private Instant creeeA;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public Instant getEcheance() { return echeance; }
    public void setEcheance(Instant echeance) { this.echeance = echeance; }
    public String getAssigneA() { return assigneA; }
    public void setAssigneA(String assigneA) { this.assigneA = assigneA; }
    public UUID getEquipeAssignee() { return equipeAssignee; }
    public void setEquipeAssignee(UUID equipeAssignee) { this.equipeAssignee = equipeAssignee; }
    public EtatTache getEtat() { return etat; }
    public void setEtat(EtatTache etat) { this.etat = etat; }
    public String getEtatDuCycle() { return etatDuCycle; }
    public void setEtatDuCycle(String etatDuCycle) { this.etatDuCycle = etatDuCycle; }
    public int getVersionDuCycle() { return versionDuCycle; }
    public void setVersionDuCycle(int versionDuCycle) { this.versionDuCycle = versionDuCycle; }
    public OrigineTache getOrigine() { return origine; }
    public void setOrigine(OrigineTache origine) { this.origine = origine; }
    public UUID getFaitDeclencheur() { return faitDeclencheur; }
    public void setFaitDeclencheur(UUID faitDeclencheur) { this.faitDeclencheur = faitDeclencheur; }
    public String getMotifDeCloture() { return motifDeCloture; }
    public void setMotifDeCloture(String motif) { this.motifDeCloture = motif; }
    public String getCloturePar() { return cloturePar; }
    public void setCloturePar(String cloturePar) { this.cloturePar = cloturePar; }
    public Instant getClotureeA() { return clotureeA; }
    public void setClotureeA(Instant clotureeA) { this.clotureeA = clotureeA; }
    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }
    public Instant getCreeeA() { return creeeA; }
    public void setCreeeA(Instant creeeA) { this.creeeA = creeeA; }
}
