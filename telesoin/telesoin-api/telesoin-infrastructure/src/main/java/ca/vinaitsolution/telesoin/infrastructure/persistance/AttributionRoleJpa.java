package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Un rôle personnalisé attribué à un compte (DYN-04). */
@Entity
@Table(name = "attribution_role")
@IdClass(AttributionRoleJpa.Cle.class)
public class AttributionRoleJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "compte", length = 128)
    private String compte;

    @Id
    @Column(name = "role_id")
    private UUID roleId;

    protected AttributionRoleJpa() {
    }

    AttributionRoleJpa(String etablissement, String compte, UUID roleId) {
        this.etablissement = etablissement;
        this.compte = compte;
        this.roleId = roleId;
    }

    String compte() { return compte; }
    UUID roleId() { return roleId; }

    /** Clé composite : une attribution par établissement, compte et rôle. */
    public static class Cle implements Serializable {
        private String etablissement;
        private String compte;
        private UUID roleId;

        public Cle() {
        }

        public Cle(String etablissement, String compte, UUID roleId) {
            this.etablissement = etablissement;
            this.compte = compte;
            this.roleId = roleId;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(compte, cle.compte) && Objects.equals(roleId, cle.roleId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, compte, roleId);
        }
    }
}
