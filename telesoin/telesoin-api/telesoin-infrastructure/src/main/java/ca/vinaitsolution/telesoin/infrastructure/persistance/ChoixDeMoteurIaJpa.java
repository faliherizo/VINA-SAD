package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.Immutable;

/**
 * Un moteur d'IA retenu par un établissement pour un système (Liquibase 074, ADR-0027), en ajout seul. La clé primaire
 * (établissement, système, instant de saisie) refuse deux choix saisis au même instant pour le même système.
 */
@Entity
@Immutable
@Table(name = "choix_moteur_ia")
@IdClass(ChoixDeMoteurIaJpa.Cle.class)
public class ChoixDeMoteurIaJpa extends EntiteAIdentifiantAttribue<ChoixDeMoteurIaJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "systeme", length = 60)
    private String systeme;

    @Id
    @Column(name = "saisi_a")
    private Instant saisiA;

    @Column(name = "moteur", length = 60, nullable = false)
    private String moteur;

    @Column(name = "effectif_du", nullable = false)
    private LocalDate effectifDu;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "saisi_par", length = 128, nullable = false)
    private String saisiPar;

    protected ChoixDeMoteurIaJpa() {
    }

    static ChoixDeMoteurIaJpa de(IdentifiantEtablissement etablissement, ChoixDeMoteurIa choix) {
        ChoixDeMoteurIaJpa ligne = new ChoixDeMoteurIaJpa();
        ligne.etablissement = etablissement.code();
        ligne.systeme = choix.systeme();
        ligne.saisiA = choix.saisie().a();
        ligne.moteur = choix.moteur();
        ligne.effectifDu = choix.effectifDu();
        ligne.motif = choix.motif();
        ligne.saisiPar = choix.saisie().auteur();
        return ligne;
    }

    ChoixDeMoteurIa versDomaine() {
        return new ChoixDeMoteurIa(systeme, moteur, effectifDu, motif, new TraceDeSaisie(saisiPar, saisiA));
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, systeme, saisiA);
    }

    /** Clé composite : l'établissement, le système et l'instant de la saisie. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String systeme;
        private Instant saisiA;

        public Cle() {
        }

        Cle(String etablissement, String systeme, Instant saisiA) {
            this.etablissement = etablissement;
            this.systeme = systeme;
            this.saisiA = saisiA;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(systeme, cle.systeme) && Objects.equals(saisiA, cle.saisiA);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, systeme, saisiA);
        }
    }
}
