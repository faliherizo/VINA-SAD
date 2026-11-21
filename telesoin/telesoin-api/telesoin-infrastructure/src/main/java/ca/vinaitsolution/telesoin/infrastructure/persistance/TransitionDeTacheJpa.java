package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.tache.NoteDeRealisation;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un pas de l'historique d'une tâche (DYN-08, Liquibase 067) : jamais mis à jour, jamais supprimé.
 *
 * <p>La tâche est désignée par son identifiant, non par une association : l'historique n'est jamais
 * une collection de la tâche, qu'un enregistrement pourrait réécrire en cascade.
 */
@Entity
@Immutable
@Table(name = "tache_transition")
public class TransitionDeTacheJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "tache_id", nullable = false)
    private UUID tacheId;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "de", length = 40)
    private String de;

    @Column(name = "vers", nullable = false, length = 40)
    private String vers;

    @Column(name = "transition", length = 40)
    private String transition;

    @Column(name = "version_du_cycle", nullable = false)
    private int versionDuCycle;

    @Column(name = "auteur", nullable = false, length = 128)
    private String auteur;

    @Column(name = "survenue_a", nullable = false)
    private Instant survenueA;

    @Column(name = "motif", length = 512)
    private String motif;

    /** Liquibase 070 : la ligne change le porteur, non l'état (Devis 2.7, 5.5). */
    @Column(name = "est_reassignation", nullable = false)
    private boolean estReassignation;

    @Column(name = "intervenant_avant", length = 128)
    private String intervenantAvant;

    @Column(name = "intervenant_apres", length = 128)
    private String intervenantApres;

    /** Liquibase 096 : la note de réalisation, sur la seule transition qui achève la tâche (Devis 5.7). */
    @Column(name = "realisation_constat", length = NoteDeRealisation.CONSTAT_MAXIMAL)
    private String realisationConstat;

    @Column(name = "realisation_duree_minutes")
    private Integer realisationDureeMinutes;

    @Column(name = "realisation_realisee_a")
    private Instant realisationRealiseeA;

    /** Pour Hibernate : une ligne relue n'est jamais construite autrement. */
    protected TransitionDeTacheJpa() {
    }

    /** Une ligne nouvelle, à son rang dans l'historique de sa tâche. */
    TransitionDeTacheJpa(TransitionDeTache pas, Tache tache, int rang) {
        this.identifiant = pas.identifiant();
        this.tacheId = tache.identifiant();
        this.rang = rang;
        this.etablissement = tache.etablissement().code();
        this.usagerId = tache.usager().valeur();
        this.de = pas.de();
        this.vers = pas.vers();
        this.transition = pas.transition();
        this.versionDuCycle = pas.versionDuCycle();
        this.auteur = pas.auteur();
        this.survenueA = pas.survenueA();
        this.motif = pas.motif();
        this.estReassignation = pas.estReassignation();
        if (estReassignation) {
            this.intervenantAvant = pas.reassignation().intervenantAvant();
            this.intervenantApres = pas.reassignation().intervenantApres();
        }
        pas.noteDeRealisation().ifPresent(note -> {
            this.realisationConstat = note.constat();
            this.realisationDureeMinutes = note.dureeEnMinutes();
            this.realisationRealiseeA = note.realiseeA();
        });
    }

    TransitionDeTache versDomaine() {
        return new TransitionDeTache(identifiant, de, vers, transition, versionDuCycle, auteur, survenueA, motif,
                estReassignation ? new TransitionDeTache.ChangementDePorteur(intervenantAvant, intervenantApres) : null,
                // La base garantit la note entière ou absente (Liquibase 096) : le constat suffit à la reconnaître.
                realisationConstat == null ? null
                        : new NoteDeRealisation(realisationConstat, realisationDureeMinutes, realisationRealiseeA));
    }
}
