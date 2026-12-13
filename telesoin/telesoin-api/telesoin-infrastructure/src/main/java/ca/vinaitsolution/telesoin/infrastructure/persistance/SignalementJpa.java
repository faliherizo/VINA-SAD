package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un signalement fait sous un mandat (critère 8.5; ADR-0047, Liquibase 092). Il reçoit sa prise en charge une fois, par
 * une mise à jour conditionnelle ({@link SignalementsRepository#prendreEnCharge}); sur PostgreSQL, la base refuse
 * toute autre réécriture.
 */
@Entity
@Table(name = "mandat_signalement")
public class SignalementJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "mandat_id", nullable = false, updatable = false)
    private UUID mandat;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usager;

    @Column(name = "nature_valeur_id", nullable = false, updatable = false)
    private UUID nature;

    @Column(name = "description", length = 2000, nullable = false, updatable = false)
    private String description;

    @Column(name = "signale_par", length = 128, nullable = false, updatable = false)
    private String signalePar;

    @Column(name = "signale_le", nullable = false, updatable = false)
    private Instant signaleLe;

    @Column(name = "pris_en_charge_par", length = 128)
    private String prisEnChargePar;

    @Column(name = "pris_en_charge_le")
    private Instant prisEnChargeLe;

    @Column(name = "suite", length = 2000)
    private String suite;

    protected SignalementJpa() {
    }

    /** Le signalement tel qu'il est fait, rangé sous l'établissement et l'usager de son mandat : sans prise en charge. */
    static SignalementJpa de(MandatJpa mandat, Signalement signalement) {
        SignalementJpa ligne = new SignalementJpa();
        ligne.identifiant = signalement.identifiant();
        ligne.mandat = mandat.getId();
        ligne.etablissement = mandat.etablissement();
        ligne.usager = mandat.usager();
        ligne.nature = signalement.nature().valeur();
        ligne.description = signalement.description();
        ligne.signalePar = signalement.signalePar();
        ligne.signaleLe = signalement.signaleLe();
        return ligne;
    }

    Signalement versDomaine() {
        return new Signalement(identifiant, mandat, new IdentifiantValeur(nature), description, signalePar, signaleLe,
                prisEnChargePar == null ? Optional.empty()
                : Optional.of(new Signalement.PriseEnCharge(prisEnChargePar, prisEnChargeLe, suite)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
