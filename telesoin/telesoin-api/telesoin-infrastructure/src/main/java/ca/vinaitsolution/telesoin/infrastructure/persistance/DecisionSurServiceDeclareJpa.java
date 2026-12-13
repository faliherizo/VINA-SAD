package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Decision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La décision sur un service déclaré par un partenaire (critère 8.5; ADR-0081, Liquibase 122), en ajout seul : une par
 * service — sa clé primaire est celle du service, qui refuse une seconde décision.
 */
@Entity
@Immutable
@Table(name = "decision_service_declare")
public class DecisionSurServiceDeclareJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "service_id")
    private UUID service;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "reconnu", nullable = false)
    private boolean reconnu;

    @Column(name = "motif", length = 2000)
    private String motif;

    @Column(name = "decide_par", length = 128, nullable = false)
    private String decidePar;

    @Column(name = "decide_le", nullable = false)
    private Instant decideLe;

    protected DecisionSurServiceDeclareJpa() {
    }

    static DecisionSurServiceDeclareJpa de(ServiceDeclareParLePartenaire decide) {
        Decision decision = decide.decision().orElseThrow();
        DecisionSurServiceDeclareJpa ligne = new DecisionSurServiceDeclareJpa();
        ligne.service = decide.identifiant();
        ligne.etablissement = decide.etablissement().code();
        ligne.usager = decide.usager().valeur();
        ligne.reconnu = decision.reconnu();
        ligne.motif = decision.motif();
        ligne.decidePar = decision.par();
        ligne.decideLe = decision.le();
        return ligne;
    }

    Decision versDomaine() {
        return new Decision(reconnu, motif, decidePar, decideLe);
    }

    @Override
    public UUID getId() {
        return service;
    }
}
