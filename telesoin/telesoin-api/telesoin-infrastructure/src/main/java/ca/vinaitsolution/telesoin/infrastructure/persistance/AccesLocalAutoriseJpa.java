package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * Un accès local autorisé à un compte (Liquibase 072; ADR-0025) : une ligne par compte, que la nouvelle autorisation
 * remplace et que le retrait date et signe; rien ne s'y efface (FONC-T02).
 */
@Entity
@Table(name = "acces_local_autorise")
@IdClass(AccesLocalAutoriseJpa.Cle.class)
public class AccesLocalAutoriseJpa extends EntiteAIdentifiantAttribue<AccesLocalAutoriseJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "compte", length = 128)
    private String compte;

    @Column(name = "motif", length = 16, nullable = false)
    private String motif;

    @Column(name = "justification", length = 1000, nullable = false)
    private String justification;

    @Column(name = "autorise_par", length = 128, nullable = false)
    private String autorisePar;

    @Column(name = "autorise_le", nullable = false)
    private Instant autoriseLe;

    @Column(name = "revoir_avant", nullable = false)
    private Instant revoirAvant;

    @Column(name = "retire_par", length = 128)
    private String retirePar;

    @Column(name = "retire_le")
    private Instant retireLe;

    protected AccesLocalAutoriseJpa() {
    }

    /** La ligne neuve du compte, à décrire par {@link #autoriser(AccesLocalAutorise)}. */
    static AccesLocalAutoriseJpa du(IdentifiantEtablissement etablissement, String compte) {
        AccesLocalAutoriseJpa ligne = new AccesLocalAutoriseJpa();
        ligne.etablissement = etablissement.code();
        ligne.compte = compte;
        return ligne;
    }

    /** Remplace l'autorisation du compte; un retrait antérieur cesse de valoir. */
    AccesLocalAutoriseJpa autoriser(AccesLocalAutorise acces) {
        motif = acces.motif().name();
        justification = acces.justification();
        autorisePar = acces.autorisePar();
        autoriseLe = acces.autoriseLe();
        revoirAvant = acces.revoirAvant();
        retirePar = null;
        retireLe = null;
        return this;
    }

    AccesLocalAutorise versDomaine() {
        return new AccesLocalAutorise(new IdentifiantEtablissement(etablissement), compte,
                MotifDAccesLocal.valueOf(motif), justification, autorisePar, autoriseLe, revoirAvant);
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, compte);
    }

    /** Clé composite : l'établissement et le compte. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String compte;

        public Cle() {
        }

        public Cle(String etablissement, String compte) {
            this.etablissement = etablissement;
            this.compte = compte;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(compte, cle.compte);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, compte);
        }
    }
}
