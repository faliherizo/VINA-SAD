package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le déplacement d'une occurrence (critère 5.2; Liquibase 241, ADR-0184), en ajout seul : les périodes quittée et
 * nouvelle, qui l'a décidé, quand, et pourquoi s'il a accepté des conflits.
 */
@Entity
@Immutable
@Table(name = "deplacement_occurrence")
public class DeplacementDOccurrenceJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "debut_quitte", nullable = false)
    private Instant debutQuitte;

    @Column(name = "fin_quittee", nullable = false)
    private Instant finQuittee;

    @Column(name = "nouveau_debut", nullable = false)
    private Instant nouveauDebut;

    @Column(name = "nouvelle_fin", nullable = false)
    private Instant nouvelleFin;

    @Column(name = "deplace_par", length = 128, nullable = false)
    private String deplacePar;

    @Column(name = "deplace_a", nullable = false)
    private Instant deplaceA;

    @Column(name = "motif_acceptation", length = 512)
    private String motifAcceptation;

    protected DeplacementDOccurrenceJpa() {
    }

    static DeplacementDOccurrenceJpa de(UUID identifiant, OccurrenceDIntervention deplacee, Deplacement deplacement) {
        DeplacementDOccurrenceJpa ligne = new DeplacementDOccurrenceJpa();
        ligne.identifiant = identifiant;
        ligne.occurrence = deplacee.identifiant();
        ligne.etablissement = deplacee.etablissement().code();
        ligne.usager = deplacee.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.debutQuitte = deplacement.de().debut();
        ligne.finQuittee = deplacement.de().fin();
        ligne.nouveauDebut = deplacement.vers().debut();
        ligne.nouvelleFin = deplacement.vers().fin();
        ligne.deplacePar = deplacement.deplacePar();
        ligne.deplaceA = deplacement.deplaceA();
        ligne.motifAcceptation = deplacement.motifDAcceptation();
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    String etablissement() {
        return etablissement;
    }

    UUID usager() {
        return usager;
    }

    Deplacement versDomaine(List<Conflit> conflitsAcceptes) {
        return new Deplacement(new Intervalle(debutQuitte, finQuittee), new Intervalle(nouveauDebut, nouvelleFin),
                deplacePar, deplaceA, motifAcceptation, conflitsAcceptes);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
