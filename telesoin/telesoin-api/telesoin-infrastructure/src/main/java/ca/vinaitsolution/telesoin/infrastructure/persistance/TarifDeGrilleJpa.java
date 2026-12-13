package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un tarif d'entente inscrit par une version de grille tarifaire (US-469, Liquibase 152), en ajout seul. */
@Entity
@Immutable
@Table(name = "tarif_de_grille")
@IdClass(TarifDeGrilleJpa.Cle.class)
public class TarifDeGrilleJpa extends EntiteAIdentifiantAttribue<TarifDeGrilleJpa.Cle> {

    @Id
    @Column(name = "grille_id")
    private UUID grille;

    @Id
    @Column(name = "tarif_id")
    private UUID tarif;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected TarifDeGrilleJpa() {
    }

    TarifDeGrilleJpa(IdentifiantEtablissement etablissement, UUID grille, UUID tarif) {
        this.etablissement = etablissement.code();
        this.grille = grille;
        this.tarif = tarif;
    }

    @Override
    public Cle getId() {
        return new Cle(grille, tarif);
    }

    /** La clé composée d'une inscription : la grille et le tarif inscrit. */
    public static class Cle implements Serializable {

        private UUID grille;
        private UUID tarif;

        protected Cle() {
        }

        Cle(UUID grille, UUID tarif) {
            this.grille = grille;
            this.tarif = tarif;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(grille, cle.grille) && Objects.equals(tarif, cle.tarif);
        }

        @Override
        public int hashCode() {
            return Objects.hash(grille, tarif);
        }
    }
}
