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

/**
 * Un établissement de la portée d'une fenêtre de travaux (Liquibase 231; ADR-0187), en ajout seul. La table porte
 * l'établissement : la base la cloisonne (ADR-0090), si bien qu'une session ne voit que le sien.
 */
@Entity
@Immutable
@Table(name = "fenetre_de_travaux_portee")
@IdClass(PorteeDeFenetreDeTravauxJpa.Cle.class)
public class PorteeDeFenetreDeTravauxJpa extends EntiteAIdentifiantAttribue<PorteeDeFenetreDeTravauxJpa.Cle> {

    @Id
    @Column(name = "fenetre")
    private UUID fenetre;

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    protected PorteeDeFenetreDeTravauxJpa() {
    }

    PorteeDeFenetreDeTravauxJpa(UUID fenetre, IdentifiantEtablissement etablissement) {
        this.fenetre = fenetre;
        this.etablissement = etablissement.code();
    }

    UUID fenetre() {
        return fenetre;
    }

    IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement(etablissement);
    }

    @Override
    public Cle getId() {
        return new Cle(fenetre, etablissement);
    }

    /** Clé composite : un établissement figure au plus une fois dans la portée d'une fenêtre. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID fenetre;
        private String etablissement;

        public Cle() {
        }

        public Cle(UUID fenetre, String etablissement) {
            this.fenetre = fenetre;
            this.etablissement = etablissement;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(fenetre, cle.fenetre)
                    && Objects.equals(etablissement, cle.etablissement);
        }

        @Override
        public int hashCode() {
            return Objects.hash(fenetre, etablissement);
        }
    }
}
