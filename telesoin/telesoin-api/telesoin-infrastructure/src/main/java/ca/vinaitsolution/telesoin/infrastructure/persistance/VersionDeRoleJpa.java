package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version publiée d'un rôle d'établissement (Liquibase 057; FONC-T05), en ajout seul : ses permissions figées en
 * JSON ({@link JsonFige}). Le numéro, attribué sous le verrou des rôles de l'établissement, est de la clé primaire.
 */
@Entity
@Immutable
@Table(name = "role_version")
@IdClass(VersionDeRoleJpa.Cle.class)
public class VersionDeRoleJpa extends EntiteAIdentifiantAttribue<VersionDeRoleJpa.Cle> {

    @Id
    @Column(name = "role_id")
    private UUID role;

    @Id
    @Column(name = "version")
    private int version;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "code", length = 40, nullable = false)
    private String code;

    @Column(name = "libelle", length = 120, nullable = false)
    private String libelle;

    @Column(name = "permissions", nullable = false, columnDefinition = "text")
    private String permissions;

    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "portee", length = 20, nullable = false)
    private String portee;

    @Column(name = "signe_par", length = 128, nullable = false)
    private String signePar;

    @Column(name = "signe_a", nullable = false)
    private Instant signeA;

    protected VersionDeRoleJpa() {
    }

    static VersionDeRoleJpa de(IdentifiantEtablissement etablissement, VersionDeRole publiee, JsonFige json) {
        VersionDeRoleJpa ligne = new VersionDeRoleJpa();
        ligne.role = publiee.role().valeur();
        ligne.version = publiee.numero();
        ligne.etablissement = etablissement.code();
        ligne.code = publiee.code();
        ligne.libelle = publiee.libelle();
        ligne.permissions = json.liste(publiee.permissions());
        ligne.actif = publiee.actif();
        ligne.portee = publiee.portee().name();
        ligne.signePar = publiee.signature().par();
        ligne.signeA = publiee.signature().le();
        return ligne;
    }

    VersionDeRole versDomaine(JsonFige json) {
        return new VersionDeRole(new IdentifiantRole(role), version, code, libelle,
                new TreeSet<>(json.lireListe(permissions)), actif, PorteeDuRole.valueOf(portee),
                new SignatureDeVersion(signePar, signeA));
    }

    @Override
    public Cle getId() {
        return new Cle(role, version);
    }

    /** Clé composite : le rôle et le numéro de sa version. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID role;
        private int version;

        public Cle() {
        }

        Cle(UUID role, int version) {
            this.role = role;
            this.version = version;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(role, cle.role) && version == cle.version;
        }

        @Override
        public int hashCode() {
            return Objects.hash(role, version);
        }
    }
}
