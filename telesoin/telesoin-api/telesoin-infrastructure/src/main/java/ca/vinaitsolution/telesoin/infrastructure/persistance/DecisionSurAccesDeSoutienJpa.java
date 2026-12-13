package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DecisionSurLAcces;
import ca.vinaitsolution.telesoin.domain.soutien.NatureDeLaDecision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une décision sur un accès de soutien (critère 16.7, Liquibase 083), en ajout seul, au rang que lui donne la suite des
 * décisions : la clé (accès, rang) ne laisse qu'une décision par rang.
 */
@Entity
@Immutable
@Table(name = "decision_sur_acces_de_soutien")
@IdClass(DecisionSurAccesDeSoutienJpa.Cle.class)
public class DecisionSurAccesDeSoutienJpa extends EntiteAIdentifiantAttribue<DecisionSurAccesDeSoutienJpa.Cle> {

    @Id
    @Column(name = "acces")
    private UUID acces;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "nature", length = 16, nullable = false)
    private String nature;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "motif", length = 1000)
    private String motif;

    @Column(name = "decidee_le", nullable = false)
    private Instant decideeLe;

    @Column(name = "fin_accordee")
    private Instant finAccordee;

    protected DecisionSurAccesDeSoutienJpa() {
    }

    /** La dernière décision de cet accès, au rang qu'elle occupe dans sa suite (à partir de 1). */
    static DecisionSurAccesDeSoutienJpa de(AccesDeSoutien decide, DecisionSurLAcces decision) {
        DecisionSurAccesDeSoutienJpa ligne = new DecisionSurAccesDeSoutienJpa();
        ligne.acces = decide.identifiant();
        ligne.rang = decide.decisions().size();
        ligne.etablissement = decide.etablissement().code();
        ligne.nature = decision.nature().name();
        ligne.par = decision.par();
        ligne.motif = decision.motif();
        ligne.decideeLe = decision.le();
        ligne.finAccordee = decision.finAccordee().orElse(null);
        return ligne;
    }

    DecisionSurLAcces versDomaine() {
        return new DecisionSurLAcces(NatureDeLaDecision.valueOf(nature), par, motif, decideeLe,
                Optional.ofNullable(finAccordee));
    }

    @Override
    public Cle getId() {
        return new Cle(acces, rang);
    }

    /** Clé composite : l'accès et le rang de la décision dans sa suite. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID acces;
        private int rang;

        public Cle() {
        }

        Cle(UUID acces, int rang) {
            this.acces = acces;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(acces, cle.acces) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(acces, rang);
        }
    }
}
