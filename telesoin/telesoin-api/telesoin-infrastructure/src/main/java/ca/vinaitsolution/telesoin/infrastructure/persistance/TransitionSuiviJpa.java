package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Fait en écriture seule : jamais mis à jour, jamais supprimé. */
@Entity
@Immutable
@Table(name = "episode_suivi_transition")
public class TransitionSuiviJpa {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "episode_id", nullable = false)
    private EpisodeSuiviJpa episode;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 32)
    private EtatSuivi etat;

    @Column(name = "survenue_a", nullable = false)
    private Instant survenueA;

    @Column(name = "auteur", nullable = false, length = 128)
    private String auteur;

    @Column(name = "note", length = 1024)
    private String note;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public EpisodeSuiviJpa getEpisode() {
        return episode;
    }

    public void setEpisode(EpisodeSuiviJpa episode) {
        this.episode = episode;
    }

    public EtatSuivi getEtat() {
        return etat;
    }

    public void setEtat(EtatSuivi etat) {
        this.etat = etat;
    }

    public Instant getSurvenueA() {
        return survenueA;
    }

    public void setSurvenueA(Instant survenueA) {
        this.survenueA = survenueA;
    }

    public String getAuteur() {
        return auteur;
    }

    public void setAuteur(String auteur) {
        this.auteur = auteur;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
