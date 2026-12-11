package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une observation du suivi infirmier de la médication (addenda 1, Q40; Liquibase 218; ADR-0176), en ajout seul; son
 * index unique garantit qu'une observation ne se corrige qu'une fois.
 */
@Entity
@Immutable
@Table(name = "observation_de_la_medication")
public class ObservationDeLaMedicationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "medicament_id")
    private UUID medicamentId;

    @Column(name = "observee_a", nullable = false)
    private Instant observeeA;

    @Column(name = "adhesion_valeur_id", nullable = false)
    private UUID adhesionValeurId;

    @Column(name = "effets_secondaires", length = 1000)
    private String effetsSecondaires;

    @Column(name = "reaction", length = 1000)
    private String reaction;

    @Column(name = "intervention", length = 1000)
    private String intervention;

    @Column(name = "allergie_id")
    private UUID allergieId;

    @Column(name = "tache_id")
    private UUID tacheId;

    @Column(name = "corrige_id")
    private UUID corrigeId;

    @Column(name = "motif_correction", length = 500)
    private String motifCorrection;

    @Column(name = "consignee_par", length = 128, nullable = false)
    private String consigneePar;

    @Column(name = "consignee_le", nullable = false)
    private Instant consigneeLe;

    protected ObservationDeLaMedicationJpa() {
    }

    static ObservationDeLaMedicationJpa de(ObservationDeLaMedication observation) {
        ObservationDeLaMedication.Constat constat = observation.constat();
        ObservationDeLaMedicationJpa ligne = new ObservationDeLaMedicationJpa();
        ligne.identifiant = observation.identifiant();
        ligne.etablissement = observation.sujet().etablissement().code();
        ligne.usagerId = observation.sujet().usager().valeur();
        ligne.medicamentId = observation.sujet().medicament().orElse(null);
        ligne.observeeA = constat.observeeA();
        ligne.adhesionValeurId = constat.adhesion().valeur();
        ligne.effetsSecondaires = constat.effetsSecondaires().orElse(null);
        ligne.reaction = constat.reaction().orElse(null);
        ligne.intervention = constat.intervention().orElse(null);
        ligne.allergieId = observation.suites().allergie().orElse(null);
        ligne.tacheId = observation.suites().tache().orElse(null);
        ligne.corrigeId = observation.addendum().map(AddendumDeCorrection::corrige).orElse(null);
        ligne.motifCorrection = observation.addendum().map(AddendumDeCorrection::motif).orElse(null);
        ligne.consigneePar = observation.consignation().par();
        ligne.consigneeLe = observation.consignation().le();
        return ligne;
    }

    ObservationDeLaMedication versDomaine() {
        return new ObservationDeLaMedication(identifiant,
                new ObservationDeLaMedication.Sujet(new IdentifiantUsager(usagerId),
                        new IdentifiantEtablissement(etablissement), Optional.ofNullable(medicamentId)),
                new ObservationDeLaMedication.Constat(observeeA, new IdentifiantValeur(adhesionValeurId),
                        Optional.ofNullable(effetsSecondaires), Optional.ofNullable(reaction),
                        Optional.ofNullable(intervention)),
                new ObservationDeLaMedication.Suites(Optional.ofNullable(allergieId), Optional.ofNullable(tacheId)),
                new ObservationDeLaMedication.Consignation(consigneePar, consigneeLe),
                Optional.ofNullable(corrigeId).map(corrige -> new AddendumDeCorrection(corrige, motifCorrection)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
