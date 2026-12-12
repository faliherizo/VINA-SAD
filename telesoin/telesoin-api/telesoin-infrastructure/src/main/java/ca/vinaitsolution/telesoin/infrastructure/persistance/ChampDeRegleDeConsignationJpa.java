package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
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
 * Un champ d'exercice autorisé par une règle de consignation (critères 4.1 et 4.7, Liquibase 085), en ajout seul. La
 * table porte l'établissement : la base la cloisonne.
 */
@Entity
@Immutable
@Table(name = "regle_de_consignation_champ")
@IdClass(ChampDeRegleDeConsignationJpa.Cle.class)
public class ChampDeRegleDeConsignationJpa extends EntiteAIdentifiantAttribue<ChampDeRegleDeConsignationJpa.Cle> {

    @Id
    @Column(name = "regle_id")
    private UUID regleId;

    @Id
    @Column(name = "champ_valeur_id")
    private UUID champValeurId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected ChampDeRegleDeConsignationJpa() {
    }

    ChampDeRegleDeConsignationJpa(UUID regleId, String etablissement, IdentifiantValeur champ) {
        this.regleId = regleId;
        this.etablissement = etablissement;
        this.champValeurId = champ.valeur();
    }

    UUID regleId() {
        return regleId;
    }

    IdentifiantValeur champ() {
        return new IdentifiantValeur(champValeurId);
    }

    @Override
    public Cle getId() {
        return new Cle(regleId, champValeurId);
    }

    /** Clé composite : un champ figure au plus une fois dans une règle. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID regleId;
        private UUID champValeurId;

        public Cle() {
        }

        public Cle(UUID regleId, UUID champValeurId) {
            this.regleId = regleId;
            this.champValeurId = champValeurId;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(regleId, cle.regleId)
                    && Objects.equals(champValeurId, cle.champValeurId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(regleId, champValeurId);
        }
    }
}
