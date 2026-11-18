package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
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

/** Fait en écriture seule : chaque transition d'alerte est conservée telle quelle. */
@Entity
@Immutable
@Table(name = "alerte_transition")
public class TransitionAlerteJpa {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "alerte_id", nullable = false)
    private AlerteJpa alerte;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 24)
    private EtatAlerte etat;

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

    public AlerteJpa getAlerte() {
        return alerte;
    }

    public void setAlerte(AlerteJpa alerte) {
        this.alerte = alerte;
    }

    public EtatAlerte getEtat() {
        return etat;
    }

    public void setEtat(EtatAlerte etat) {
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
