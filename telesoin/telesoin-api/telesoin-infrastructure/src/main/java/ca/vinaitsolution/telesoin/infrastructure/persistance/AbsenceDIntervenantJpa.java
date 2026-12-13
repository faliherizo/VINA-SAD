package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * L'absence d'un intervenant (critère 5.1, Liquibase 080) : elle s'insère, puis ne reçoit que son annulation, écrite
 * par une mise à jour conditionnelle ({@link AbsencesRepository#annuler}). Les autres colonnes ne se réécrivent pas;
 * la base, sur PostgreSQL, refuse toute autre écriture.
 */
@Entity
@Table(name = "absence_intervenant")
public class AbsenceDIntervenantJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "intervenant", length = 128, nullable = false, updatable = false)
    private String intervenant;

    @Column(name = "type_valeur_id", nullable = false, updatable = false)
    private UUID type;

    @Column(name = "debut", nullable = false, updatable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false, updatable = false)
    private Instant fin;

    @Column(name = "motif", length = 512, updatable = false)
    private String motif;

    @Column(name = "declaree_par", length = 128, nullable = false, updatable = false)
    private String declareePar;

    @Column(name = "declaree_a", nullable = false, updatable = false)
    private Instant declareeA;

    @Column(name = "annulee_par", length = 128)
    private String annuleePar;

    @Column(name = "annulee_a")
    private Instant annuleeA;

    @Column(name = "motif_annulation", length = 512)
    private String motifAnnulation;

    protected AbsenceDIntervenantJpa() {
    }

    static AbsenceDIntervenantJpa de(Absence absence) {
        AbsenceDIntervenantJpa ligne = new AbsenceDIntervenantJpa();
        ligne.identifiant = absence.identifiant();
        ligne.etablissement = absence.etablissement().code();
        ligne.intervenant = absence.intervenant();
        ligne.type = absence.type().valeur();
        ligne.debut = absence.periode().debut();
        ligne.fin = absence.periode().fin();
        ligne.motif = absence.motif();
        ligne.declareePar = absence.declareePar();
        ligne.declareeA = absence.declareeA();
        absence.annulationEventuelle().ifPresent(annulation -> {
            ligne.annuleePar = annulation.par();
            ligne.annuleeA = annulation.le();
            ligne.motifAnnulation = annulation.motif();
        });
        return ligne;
    }

    Absence versDomaine() {
        return new Absence(identifiant, new IdentifiantEtablissement(etablissement), intervenant,
                new IdentifiantValeur(type), new Intervalle(debut, fin), motif, declareePar, declareeA,
                annuleeA == null ? null : new Annulation(annuleePar, annuleeA, motifAnnulation));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
