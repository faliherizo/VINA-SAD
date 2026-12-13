package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une autorisation d'heures en allocation directe (addenda 1, Q27; Liquibase 214; ADR-0174), en ajout seul : elle
 * s'insère et ne se réécrit jamais. L'index unique de {@code remplace_id} garantit qu'une autorisation ne se remplace
 * qu'une fois.
 */
@Entity
@Immutable
@Table(name = "heures_autorisees")
public class AutorisationDHeuresJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "heures", precision = 5, scale = 2, nullable = false)
    private BigDecimal heures;

    @Enumerated(EnumType.STRING)
    @Column(name = "periodicite", length = 16, nullable = false)
    private Periodicite periodicite;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID service;

    @Column(name = "besoins", length = 500)
    private String besoins;

    @Column(name = "valide_du", nullable = false)
    private LocalDate valideDu;

    @Column(name = "valide_au")
    private LocalDate valideAu;

    @Column(name = "decidee_le", nullable = false)
    private LocalDate decideeLe;

    @Column(name = "reference_decision", length = 100)
    private String reference;

    @Column(name = "remplace_id")
    private UUID remplace;

    @Column(name = "inscrite_par", length = 128, nullable = false)
    private String inscritePar;

    @Column(name = "inscrite_le", nullable = false)
    private Instant inscriteLe;

    protected AutorisationDHeuresJpa() {
    }

    static AutorisationDHeuresJpa de(AutorisationDHeures autorisation) {
        AutorisationDHeures.Termes termes = autorisation.termes();
        AutorisationDHeures.Decision decision = autorisation.decision();
        AutorisationDHeuresJpa ligne = new AutorisationDHeuresJpa();
        ligne.identifiant = autorisation.identifiant();
        ligne.etablissement = autorisation.etablissement().code();
        ligne.usagerId = autorisation.usager().valeur();
        ligne.heures = termes.heures().heures();
        ligne.periodicite = termes.heures().periodicite();
        ligne.service = termes.visee().service().valeur();
        ligne.besoins = termes.visee().besoins().orElse(null);
        ligne.valideDu = termes.validite().du();
        ligne.valideAu = termes.validite().au().orElse(null);
        ligne.decideeLe = decision.renduLe();
        ligne.reference = decision.reference().orElse(null);
        ligne.remplace = autorisation.remplace().orElse(null);
        ligne.inscritePar = decision.par();
        ligne.inscriteLe = decision.le();
        return ligne;
    }

    AutorisationDHeures versDomaine() {
        return new AutorisationDHeures(identifiant, new IdentifiantUsager(usagerId),
                new IdentifiantEtablissement(etablissement), new AutorisationDHeures.Termes(
                        new AutorisationDHeures.HeuresParPeriode(heures, periodicite),
                        new AutorisationDHeures.Validite(valideDu, Optional.ofNullable(valideAu)),
                        new AutorisationDHeures.Visee(new IdentifiantValeur(service), Optional.ofNullable(besoins))),
                new AutorisationDHeures.Decision(decideeLe, Optional.ofNullable(reference), inscritePar, inscriteLe),
                Optional.ofNullable(remplace));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
