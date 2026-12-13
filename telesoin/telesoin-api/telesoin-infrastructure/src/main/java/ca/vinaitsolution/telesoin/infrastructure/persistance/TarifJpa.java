package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un tarif d'entente avec un prestataire (critère 9.1; ADR-0067, Liquibase 111), en ajout seul : un prix en cents,
 * entier — aucun arrondi ne s'y glisse.
 */
@Entity
@Immutable
@Table(name = "tarif_d_entente")
public class TarifJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "entente_id", nullable = false)
    private UUID entente;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID service;

    @Enumerated(EnumType.STRING)
    @Column(name = "unite", length = 8, nullable = false)
    private UniteDeTarif unite;

    @Column(name = "prix_en_cents", nullable = false)
    private long prixEnCents;

    @Column(name = "du", nullable = false)
    private LocalDate du;

    @Column(name = "au")
    private LocalDate au;

    @Column(name = "inscrit_par", length = 128, nullable = false)
    private String inscritPar;

    @Column(name = "inscrit_le", nullable = false)
    private Instant inscritLe;

    protected TarifJpa() {
    }

    static TarifJpa de(Tarif tarif) {
        TarifJpa ligne = new TarifJpa();
        ligne.identifiant = tarif.identifiant();
        ligne.etablissement = tarif.etablissement().code();
        ligne.entente = tarif.entente();
        ligne.service = tarif.service().valeur();
        ligne.unite = tarif.unite();
        ligne.prixEnCents = tarif.prixEnCents();
        ligne.du = tarif.du();
        ligne.au = tarif.au().orElse(null);
        ligne.inscritPar = tarif.inscritPar();
        ligne.inscritLe = tarif.inscritLe();
        return ligne;
    }

    Tarif versDomaine() {
        return new Tarif(identifiant, new IdentifiantEtablissement(etablissement), entente,
                new IdentifiantValeur(service), unite, prixEnCents, du, Optional.ofNullable(au), inscritPar, inscritLe);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
