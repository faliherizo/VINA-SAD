package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * L'en-tête d'une exception d'horaire (critère 5.1, Liquibase 080) : elle s'insère avec ses plages
 * ({@link PlageDExceptionDHoraireJpa}), puis ne reçoit que son annulation, écrite par une mise à jour conditionnelle
 * ({@link ExceptionsDHoraireRepository#annuler}). La base, sur PostgreSQL, refuse toute autre écriture.
 */
@Entity
@Table(name = "horaire_exception")
public class ExceptionDHoraireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "intervenant", length = 128, nullable = false, updatable = false)
    private String intervenant;

    @Column(name = "date_visee", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "motif", length = 512, nullable = false, updatable = false)
    private String motif;

    @Column(name = "auteur", length = 128, nullable = false, updatable = false)
    private String auteur;

    @Column(name = "consigne_a", nullable = false, updatable = false)
    private Instant consigneA;

    @Column(name = "annulee_par", length = 128)
    private String annuleePar;

    @Column(name = "annulee_a")
    private Instant annuleeA;

    @Column(name = "motif_annulation", length = 512)
    private String motifAnnulation;

    protected ExceptionDHoraireJpa() {
    }

    static ExceptionDHoraireJpa de(ExceptionDHoraire exception) {
        ExceptionDHoraireJpa ligne = new ExceptionDHoraireJpa();
        ligne.identifiant = exception.identifiant();
        ligne.etablissement = exception.etablissement().code();
        ligne.intervenant = exception.intervenant();
        ligne.date = exception.date();
        ligne.motif = exception.motif();
        ligne.auteur = exception.auteur();
        ligne.consigneA = exception.consigneA();
        exception.annulationEventuelle().ifPresent(annulation -> {
            ligne.annuleePar = annulation.par();
            ligne.annuleeA = annulation.le();
            ligne.motifAnnulation = annulation.motif();
        });
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    ExceptionDHoraire versDomaine(List<PlageDuJour> plages) {
        return new ExceptionDHoraire(identifiant, new IdentifiantEtablissement(etablissement), intervenant, date,
                plages, motif, auteur, consigneA,
                annuleeA == null ? null : new Annulation(annuleePar, annuleeA, motifAnnulation));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
