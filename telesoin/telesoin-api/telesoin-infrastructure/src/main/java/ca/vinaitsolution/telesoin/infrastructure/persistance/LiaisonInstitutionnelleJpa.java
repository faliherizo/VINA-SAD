package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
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
 * La liaison d'un sujet institutionnel (iss + sub) à un compte (Liquibase 202 et 384; ADR-0158, ADR-0249), écrite à la
 * première connexion institutionnelle et jamais réécrite ici.
 *
 * <p>La table n'a pas de clé primaire : une liaison en vigueur est unique par sujet et par compte (index uniques
 * partiels {@code uq_liaison_sujet_en_vigueur}, {@code uq_liaison_compte_en_vigueur}), une liaison retirée reste
 * inscrite. L'identité JPA est donc le sujet et l'instant de la liaison, qui la distinguent de toutes les autres.
 */
@Entity
@Immutable
@Table(name = "liaison_institutionnelle")
@IdClass(LiaisonInstitutionnelleJpa.Cle.class)
public class LiaisonInstitutionnelleJpa extends EntiteAIdentifiantAttribue<LiaisonInstitutionnelleJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "emetteur", length = 512)
    private String emetteur;

    @Id
    @Column(name = "sujet", length = 255)
    private String sujet;

    @Id
    @Column(name = "liee_a")
    private Instant lieeA;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "locataire", length = 64)
    private String locataire;

    @Column(name = "objet", length = 64)
    private String objet;

    @Column(name = "retiree_le")
    private Instant retireeLe;

    protected LiaisonInstitutionnelleJpa() {
    }

    static LiaisonInstitutionnelleJpa de(LiaisonInstitutionnelle liaison) {
        LiaisonInstitutionnelleJpa ligne = new LiaisonInstitutionnelleJpa();
        ligne.etablissement = liaison.etablissement().code();
        ligne.emetteur = liaison.sujet().emetteur();
        ligne.sujet = liaison.sujet().sujet();
        ligne.lieeA = liaison.lieeA();
        ligne.compte = liaison.compte();
        ligne.locataire = liaison.locataire();
        ligne.objet = liaison.objet();
        return ligne;
    }

    LiaisonInstitutionnelle versDomaine() {
        return new LiaisonInstitutionnelle(new IdentifiantEtablissement(etablissement),
                new SujetInstitutionnel(emetteur, sujet), compte, lieeA, locataire, objet);
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, emetteur, sujet, lieeA);
    }

    /** Clé composite : le sujet institutionnel dans son établissement, et l'instant de sa liaison. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String emetteur;
        private String sujet;
        private Instant lieeA;

        public Cle() {
        }

        Cle(String etablissement, String emetteur, String sujet, Instant lieeA) {
            this.etablissement = etablissement;
            this.emetteur = emetteur;
            this.sujet = sujet;
            this.lieeA = lieeA;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(emetteur, cle.emetteur) && Objects.equals(sujet, cle.sujet)
                    && Objects.equals(lieeA, cle.lieeA);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, emetteur, sujet, lieeA);
        }
    }
}
