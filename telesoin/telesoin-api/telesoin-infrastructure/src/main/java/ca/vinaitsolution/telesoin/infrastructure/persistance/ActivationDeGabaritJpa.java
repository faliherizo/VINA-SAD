package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ActivationDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une activation de gabarit pour un type de plan (critère 4.2, Liquibase 193 et 197; ADR-0142), en ajout seul. Son
 * numéro, attribué par la base, range les activations : la plus récente de chaque type fait foi.
 */
@Entity
@Immutable
@Table(name = "gabarit_de_plan_activation")
public class ActivationDeGabaritJpa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "numero")
    private Long numero;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "type_valeur_id", nullable = false)
    private UUID typeValeurId;

    @Column(name = "gabarit_code", length = 64)
    private String gabaritCode;

    @Column(name = "gabarit_version")
    private Integer gabaritVersion;

    @Column(name = "active_par", length = 128, nullable = false)
    private String activePar;

    @Column(name = "active_a", nullable = false)
    private Instant activeA;

    protected ActivationDeGabaritJpa() {
    }

    static ActivationDeGabaritJpa de(ActivationDeGabarit activation) {
        ActivationDeGabaritJpa ligne = new ActivationDeGabaritJpa();
        ligne.etablissement = activation.etablissement().code();
        ligne.typeValeurId = activation.type().valeur();
        ligne.gabaritCode = activation.gabarit().map(ReferenceDeGabarit::code).orElse(null);
        ligne.gabaritVersion = activation.gabarit().map(ReferenceDeGabarit::version).orElse(null);
        ligne.activePar = activation.definition().par();
        ligne.activeA = activation.definition().le();
        return ligne;
    }

    ActivationDeGabarit versDomaine() {
        Optional<ReferenceDeGabarit> gabarit = Optional.ofNullable(gabaritCode)
                .map(code -> new ReferenceDeGabarit(code, gabaritVersion));
        return new ActivationDeGabarit(new IdentifiantEtablissement(etablissement), new IdentifiantValeur(typeValeurId),
                gabarit, new SignatureDeVersion(activePar, activeA));
    }
}
