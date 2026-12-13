package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** La décision de l'équipe sur un changement de situation (critère 5.4, ADR-0063, Liquibase 107), en ajout seul. */
@Entity
@Immutable
@Table(name = "decision_sur_changement")
public class DecisionSurChangementJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "changement_id")
    private UUID changement;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "issue", length = 16, nullable = false)
    private String issue;

    @Column(name = "suspension_id")
    private UUID suspension;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected DecisionSurChangementJpa() {
    }

    static DecisionSurChangementJpa de(ChangementDeSituation decide) {
        ChangementDeSituation.Decision decision = decide.decision().orElseThrow();
        DecisionSurChangementJpa ligne = new DecisionSurChangementJpa();
        ligne.changement = decide.identifiant();
        ligne.etablissement = decide.etablissement().code();
        ligne.usager = decide.usager().valeur();
        ligne.issue = decision.issue().name();
        ligne.suspension = decision.suspension().orElse(null);
        ligne.motif = decision.motif();
        ligne.par = decision.par();
        ligne.le = decision.le();
        return ligne;
    }

    ChangementDeSituation.Decision versDomaine() {
        return new ChangementDeSituation.Decision(ChangementDeSituation.Issue.valueOf(issue),
                Optional.ofNullable(suspension), motif, par, le);
    }

    @Override
    public UUID getId() {
        return changement;
    }
}
