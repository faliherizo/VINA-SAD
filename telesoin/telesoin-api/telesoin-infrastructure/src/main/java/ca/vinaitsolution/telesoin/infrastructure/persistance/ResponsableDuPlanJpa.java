package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un responsable d'un élément d'une version de plan (critères 4.2 et 4.11, Liquibase 077), à son rang, en ajout seul.
 * Un partenaire se nomme en texte libre, sans référence.
 */
@Entity
@Immutable
@Table(name = "plan_intervention_responsable")
@IdClass(ResponsableDuPlanJpa.Cle.class)
public class ResponsableDuPlanJpa extends EntiteAIdentifiantAttribue<ResponsableDuPlanJpa.Cle> {

    @Id
    @Column(name = "version_id")
    private UUID versionId;

    @Id
    @Column(name = "element_cle")
    private UUID elementCle;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false)
    private Responsable.Nature nature;

    @Column(name = "reference", length = 128)
    private String reference;

    @Column(name = "libelle", length = 200, nullable = false)
    private String libelle;

    protected ResponsableDuPlanJpa() {
    }

    static ResponsableDuPlanJpa de(LigneDeVersion ligne, UUID elementCle, int rang, Responsable responsable) {
        ResponsableDuPlanJpa entite = new ResponsableDuPlanJpa();
        entite.versionId = ligne.version();
        entite.elementCle = elementCle;
        entite.rang = rang;
        entite.etablissement = ligne.etablissement();
        entite.usagerId = ligne.usager();
        entite.nature = responsable.nature();
        entite.reference = responsable.reference();
        entite.libelle = responsable.libelle();
        return entite;
    }

    /** L'élément de la version que ce responsable porte. */
    String element() {
        return versionId + "/" + elementCle;
    }

    Responsable versDomaine() {
        return new Responsable(nature, reference, libelle);
    }

    @Override
    public Cle getId() {
        return new Cle(versionId, elementCle, rang);
    }

    /** Clé composite : le rang d'un responsable parmi ceux d'un élément d'une version. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID versionId;
        private UUID elementCle;
        private int rang;

        public Cle() {
        }

        public Cle(UUID versionId, UUID elementCle, int rang) {
            this.versionId = versionId;
            this.elementCle = elementCle;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(versionId, cle.versionId)
                    && Objects.equals(elementCle, cle.elementCle) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(versionId, elementCle, rang);
        }
    }
}
