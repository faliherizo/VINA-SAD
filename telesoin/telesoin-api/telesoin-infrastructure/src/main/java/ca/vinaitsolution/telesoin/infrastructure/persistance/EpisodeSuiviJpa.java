package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "episode_suivi")
public class EpisodeSuiviJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    /** Discriminant de cloisonnement — non modifiable après création (décision AD-05). */
    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    /** Vide pour une prise en charge sans télésurveillance (ADR-0166). */
    @Column(name = "code_protocole", length = 64)
    private String codeProtocole;

    @Column(name = "version_protocole")
    private Integer versionProtocole;

    @Column(name = "equipe_id")
    private UUID equipeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 32)
    private EtatSuivi etat;

    @Column(name = "active_a", nullable = false)
    private Instant activeA;

    @Column(name = "cloture_a")
    private Instant clotureA;

    /* Historique en ajout seul, comme les transitions d'une alerte (voir AlerteJpa). */
    @OneToMany(mappedBy = "episode", fetch = FetchType.EAGER)
    @OrderBy("survenueA asc")
    private List<TransitionSuiviJpa> transitions = new ArrayList<>();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getUsagerId() {
        return usagerId;
    }

    public void setUsagerId(UUID usagerId) {
        this.usagerId = usagerId;
    }

    public String getEtablissement() {
        return etablissement;
    }

    public void setEtablissement(String etablissement) {
        this.etablissement = etablissement;
    }

    public String getCodeProtocole() {
        return codeProtocole;
    }

    public void setCodeProtocole(String codeProtocole) {
        this.codeProtocole = codeProtocole;
    }

    public Integer getVersionProtocole() {
        return versionProtocole;
    }

    public void setVersionProtocole(Integer versionProtocole) {
        this.versionProtocole = versionProtocole;
    }

    public UUID getEquipeId() {
        return equipeId;
    }

    public void setEquipeId(UUID equipeId) {
        this.equipeId = equipeId;
    }

    public EtatSuivi getEtat() {
        return etat;
    }

    public void setEtat(EtatSuivi etat) {
        this.etat = etat;
    }

    public Instant getActiveA() {
        return activeA;
    }

    public void setActiveA(Instant activeA) {
        this.activeA = activeA;
    }

    public Instant getClotureA() {
        return clotureA;
    }

    public void setClotureA(Instant clotureA) {
        this.clotureA = clotureA;
    }

    public List<TransitionSuiviJpa> getTransitions() {
        return transitions;
    }

    public void setTransitions(List<TransitionSuiviJpa> transitions) {
        this.transitions = transitions;
    }
}
