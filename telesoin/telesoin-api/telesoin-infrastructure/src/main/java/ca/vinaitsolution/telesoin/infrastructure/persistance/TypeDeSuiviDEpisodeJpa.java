package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une déclaration du type de suivi d'un épisode (US-630, Liquibase 386 / 387), en ajout seul. */
@Entity
@Immutable
@Table(name = "type_de_suivi_d_episode")
public class TypeDeSuiviDEpisodeJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "episode_id", nullable = false)
    private UUID episodeId;

    @Column(name = "type", length = 16, nullable = false)
    private String type;

    @Column(name = "fin_prevue")
    private LocalDate finPrevue;

    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "decidee_le", nullable = false)
    private Instant decideeLe;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public UUID getEpisodeId() { return episodeId; }
    public void setEpisodeId(UUID episodeId) { this.episodeId = episodeId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public LocalDate getFinPrevue() { return finPrevue; }
    public void setFinPrevue(LocalDate finPrevue) { this.finPrevue = finPrevue; }
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
    public String getAuteur() { return auteur; }
    public void setAuteur(String auteur) { this.auteur = auteur; }
    public Instant getDecideeLe() { return decideeLe; }
    public void setDecideeLe(Instant decideeLe) { this.decideeLe = decideeLe; }
}
