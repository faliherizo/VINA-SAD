package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une décision sur un doublon d'usagers (critère 19.7, ADR-0065, Liquibase 109), en ajout seul, à son rang : la clé
 * (doublon, rang) refuse deux décisions concurrentes au même rang.
 */
@Entity
@Immutable
@Table(name = "decision_sur_doublon")
@IdClass(DecisionSurDoublonJpa.Cle.class)
public class DecisionSurDoublonJpa extends EntiteAIdentifiantAttribue<DecisionSurDoublonJpa.Cle> {

    @Id
    @Column(name = "doublon_id")
    private UUID doublon;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "conserve_id", nullable = false)
    private UUID conserve;

    @Column(name = "verse_id", nullable = false)
    private UUID verse;

    @Column(name = "etat", length = 16, nullable = false)
    private String etat;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected DecisionSurDoublonJpa() {
    }

    /** La dernière décision du doublon, à son rang : le nombre de ses décisions. */
    static DecisionSurDoublonJpa derniere(DoublonDUsagers doublon) {
        DoublonDUsagers.Decision decision = doublon.decisions().getLast();
        DecisionSurDoublonJpa ligne = new DecisionSurDoublonJpa();
        ligne.doublon = doublon.identifiant();
        ligne.rang = doublon.decisions().size();
        ligne.etablissement = doublon.etablissement().code();
        ligne.conserve = doublon.conserve().valeur();
        ligne.verse = doublon.verse().valeur();
        ligne.etat = decision.etat().name();
        ligne.motif = decision.motif();
        ligne.par = decision.par();
        ligne.le = decision.le();
        return ligne;
    }

    UUID doublon() {
        return doublon;
    }

    DoublonDUsagers.Decision versDomaine() {
        return new DoublonDUsagers.Decision(DoublonDUsagers.Etat.valueOf(etat), motif, par, le);
    }

    @Override
    public Cle getId() {
        return new Cle(doublon, rang);
    }

    /** Clé composite : le doublon et le rang de la décision. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID doublon;
        private int rang;

        public Cle() {
        }

        public Cle(UUID doublon, int rang) {
            this.doublon = doublon;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(doublon, cle.doublon) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(doublon, rang);
        }
    }
}
