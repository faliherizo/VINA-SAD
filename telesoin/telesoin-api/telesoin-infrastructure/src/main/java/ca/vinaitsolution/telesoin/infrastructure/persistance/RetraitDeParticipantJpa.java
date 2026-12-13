package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retrait d'un participant remplacé (critères 5.11, 5.12; Liquibase 090, ADR-0044), en ajout seul : l'assignation
 * d'origine reste lisible, le retrait s'y ajoute. Un intervenant n'est retiré qu'une fois d'une occurrence.
 */
@Entity
@Immutable
@Table(name = "retrait_participant")
public class RetraitDeParticipantJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Column(name = "remplacant", length = 128, nullable = false)
    private String remplacant;

    @Column(name = "motif_valeur_id", nullable = false)
    private UUID motif;

    @Column(name = "precision_motif", length = 512)
    private String precisionMotif;

    @Column(name = "retire_par", length = 128, nullable = false)
    private String retirePar;

    @Column(name = "retire_a", nullable = false)
    private Instant retireA;

    @Column(name = "transfert_id")
    private UUID transfert;

    protected RetraitDeParticipantJpa() {
    }

    static RetraitDeParticipantJpa de(UUID identifiant, OccurrenceDIntervention occurrence, Retrait retrait) {
        RetraitDeParticipantJpa ligne = new RetraitDeParticipantJpa();
        ligne.identifiant = identifiant;
        ligne.occurrence = occurrence.identifiant();
        ligne.etablissement = occurrence.etablissement().code();
        ligne.usager = occurrence.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.intervenant = retrait.intervenant();
        ligne.remplacant = retrait.remplacant();
        ligne.motif = retrait.motif().motif().valeur();
        ligne.precisionMotif = retrait.motif().precision().orElse(null);
        ligne.retirePar = retrait.par();
        ligne.retireA = retrait.le();
        ligne.transfert = retrait.transfert().orElse(null);
        return ligne;
    }

    UUID occurrence() {
        return occurrence;
    }

    String intervenant() {
        return intervenant;
    }

    Retrait versDomaine() {
        return new Retrait(intervenant, remplacant, MotifDeChangement.de(new IdentifiantValeur(motif), precisionMotif),
                retirePar, retireA, Optional.ofNullable(transfert));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
