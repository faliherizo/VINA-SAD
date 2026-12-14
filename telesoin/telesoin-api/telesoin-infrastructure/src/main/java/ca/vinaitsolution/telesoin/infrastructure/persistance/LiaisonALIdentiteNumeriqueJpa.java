package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.Immutable;

/**
 * La liaison d'une identité citoyenne (iss + sub) au compte d'un usager ou d'un proche (Liquibase 396, 398, 406; US-649,
 * ADR-0264), écrite à l'activation et jamais réécrite. Clé primaire : l'identité dans son établissement; un compte n'a
 * qu'une liaison par émetteur ({@code uq_liaison_identite_numerique_compte}).
 */
@Entity
@Immutable
@Table(name = "liaison_identite_numerique")
@IdClass(LiaisonALIdentiteNumeriqueJpa.Cle.class)
public class LiaisonALIdentiteNumeriqueJpa extends EntiteAIdentifiantAttribue<LiaisonALIdentiteNumeriqueJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "emetteur", length = 512)
    private String emetteur;

    @Id
    @Column(name = "sujet", length = 255)
    private String sujet;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "liee_a", nullable = false)
    private Instant lieeA;

    protected LiaisonALIdentiteNumeriqueJpa() {
    }

    static LiaisonALIdentiteNumeriqueJpa de(LiaisonALIdentiteNumerique liaison) {
        LiaisonALIdentiteNumeriqueJpa ligne = new LiaisonALIdentiteNumeriqueJpa();
        ligne.etablissement = liaison.etablissement().code();
        ligne.emetteur = liaison.sujet().emetteur();
        ligne.sujet = liaison.sujet().sujet();
        ligne.compte = liaison.compte();
        ligne.lieeA = liaison.lieeA();
        return ligne;
    }

    LiaisonALIdentiteNumerique versDomaine() {
        return new LiaisonALIdentiteNumerique(new IdentifiantEtablissement(etablissement),
                new SujetInstitutionnel(emetteur, sujet), compte, lieeA);
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, emetteur, sujet);
    }

    /** Clé composite : l'identité citoyenne dans son établissement. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String emetteur;
        private String sujet;

        public Cle() {
        }

        Cle(String etablissement, String emetteur, String sujet) {
            this.etablissement = etablissement;
            this.emetteur = emetteur;
            this.sujet = sujet;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(emetteur, cle.emetteur) && Objects.equals(sujet, cle.sujet);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, emetteur, sujet);
        }
    }
}
