package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un transfert de charge d'un intervenant à un autre (critères 5.11 et 5.12, Liquibase 090 et 230), en ajout seul; ses
 * éléments s'inscrivent à part ({@link ElementTransfereJpa}). Un transfert temporaire ne se rend qu'une fois : la base y
 * veille ({@code uq_transfert_de_charge_retour_de}).
 */
@Entity
@Immutable
@Table(name = "transfert_de_charge")
public class TransfertDeChargeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "sortant", length = 128, nullable = false)
    private String sortant;

    @Column(name = "entrant", length = 128, nullable = false)
    private String entrant;

    @Column(name = "date_effet", nullable = false)
    private LocalDate dateEffet;

    @Column(name = "motif_valeur_id", nullable = false)
    private UUID motif;

    @Column(name = "precision_motif", length = 512)
    private String precision;

    @Column(name = "motif_acceptation", length = 512)
    private String motifAcceptation;

    @Column(name = "transfere_par", length = 128, nullable = false)
    private String transferePar;

    @Column(name = "transfere_a", nullable = false)
    private Instant transfereA;

    @Column(name = "jusqu_au")
    private LocalDate jusquAu;

    @Column(name = "retour_de")
    private UUID retourDe;

    protected TransfertDeChargeJpa() {
    }

    static TransfertDeChargeJpa de(TransfertDeCharge transfert) {
        PerimetreDuTransfert perimetre = transfert.perimetre();
        TransfertDeChargeJpa ligne = new TransfertDeChargeJpa();
        ligne.identifiant = transfert.identifiant();
        ligne.etablissement = transfert.etablissement().code();
        ligne.usagerId = perimetre.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.sortant = perimetre.sortant();
        ligne.entrant = perimetre.entrant();
        ligne.dateEffet = perimetre.dateDEffet();
        ligne.motif = transfert.motif().motif().valeur();
        ligne.precision = transfert.motif().precision().orElse(null);
        ligne.motifAcceptation = transfert.motifDAcceptation().orElse(null);
        ligne.transferePar = transfert.geste().par();
        ligne.transfereA = transfert.geste().le();
        ligne.jusquAu = perimetre.jusquAu().orElse(null);
        ligne.retourDe = transfert.retourDe().orElse(null);
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    TransfertDeCharge versDomaine(List<ElementDeCharge> elements) {
        return new TransfertDeCharge(identifiant, new IdentifiantEtablissement(etablissement),
                new PerimetreDuTransfert(sortant, entrant, Optional.ofNullable(usagerId).map(IdentifiantUsager::new),
                        dateEffet, Optional.ofNullable(jusquAu)),
                MotifDeChangement.de(new IdentifiantValeur(motif), precision), Optional.ofNullable(motifAcceptation),
                new Geste(transferePar, transfereA), elements, Optional.ofNullable(retourDe));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
