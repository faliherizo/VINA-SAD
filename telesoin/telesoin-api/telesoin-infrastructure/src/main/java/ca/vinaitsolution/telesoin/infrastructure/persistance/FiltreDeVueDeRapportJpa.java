package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un filtre d'une vue de rapport, à son rang (critère 11.2, Liquibase 081). Les filtres se réécrivent en bloc : une
 * ligne n'est jamais modifiée, seulement retirée avec les autres puis réinscrite.
 */
@Entity
@Immutable
@Table(name = "vue_de_rapport_filtre")
@IdClass(FiltreDeVueDeRapportJpa.Cle.class)
public class FiltreDeVueDeRapportJpa extends EntiteAIdentifiantAttribue<FiltreDeVueDeRapportJpa.Cle> {

    @Id
    @Column(name = "vue_id")
    private UUID vue;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "colonne", length = 64, nullable = false)
    private String colonne;

    @Column(name = "operateur", length = 12, nullable = false)
    private String operateur;

    @Column(name = "valeur", length = 200, nullable = false)
    private String valeur;

    protected FiltreDeVueDeRapportJpa() {
    }

    /** Le filtre à ce rang (à partir de 0) de la vue. */
    static FiltreDeVueDeRapportJpa de(UUID vue, int rang, IdentifiantEtablissement etablissement,
                                      FiltreDeColonne filtre) {
        FiltreDeVueDeRapportJpa ligne = new FiltreDeVueDeRapportJpa();
        ligne.vue = vue;
        ligne.rang = rang;
        ligne.etablissement = etablissement.code();
        ligne.colonne = filtre.colonne();
        ligne.operateur = filtre.operateur().name();
        ligne.valeur = filtre.valeur();
        return ligne;
    }

    FiltreDeColonne versDomaine() {
        return new FiltreDeColonne(colonne, OperateurDeFiltre.valueOf(operateur), valeur);
    }

    @Override
    public Cle getId() {
        return new Cle(vue, rang);
    }

    /** Clé composite : la vue et le rang du filtre. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID vue;
        private int rang;

        public Cle() {
        }

        Cle(UUID vue, int rang) {
            this.vue = vue;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(vue, cle.vue) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(vue, rang);
        }
    }
}
