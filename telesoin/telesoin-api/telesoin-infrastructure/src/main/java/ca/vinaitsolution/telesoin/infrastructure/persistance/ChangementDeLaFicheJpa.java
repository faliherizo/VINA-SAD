package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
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
 * Le changement d'un champ dans une version de la fiche (critère 3.4, Liquibase 073), en clair, en ajout seul : la
 * valeur d'avant et celle d'après.
 */
@Entity
@Immutable
@Table(name = "fiche_usager_changement")
@IdClass(ChangementDeLaFicheJpa.Cle.class)
public class ChangementDeLaFicheJpa extends EntiteAIdentifiantAttribue<ChangementDeLaFicheJpa.Cle> {

    @Id
    @Column(name = "version_id")
    private UUID versionId;

    @Id
    @Column(name = "champ", length = 40)
    private String champ;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "avant")
    private String avant;

    @Column(name = "apres")
    private String apres;

    protected ChangementDeLaFicheJpa() {
    }

    static ChangementDeLaFicheJpa de(UUID version, ModificationDeLaFiche modification, ChangementDeChamp changement) {
        ChangementDeLaFicheJpa ligne = new ChangementDeLaFicheJpa();
        ligne.versionId = version;
        ligne.champ = changement.champ();
        ligne.usagerId = modification.usager().valeur();
        ligne.etablissement = modification.etablissement().code();
        ligne.avant = changement.avant();
        ligne.apres = changement.apres();
        return ligne;
    }

    ChangementDeChamp versDomaine() {
        return new ChangementDeChamp(champ, avant, apres);
    }

    UUID version() {
        return versionId;
    }

    @Override
    public Cle getId() {
        return new Cle(versionId, champ);
    }

    /** Clé composite : la version et le champ changé. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID versionId;
        private String champ;

        public Cle() {
        }

        public Cle(UUID versionId, String champ) {
            this.versionId = versionId;
            this.champ = champ;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(versionId, cle.versionId)
                    && Objects.equals(champ, cle.champ);
        }

        @Override
        public int hashCode() {
            return Objects.hash(versionId, champ);
        }
    }
}
