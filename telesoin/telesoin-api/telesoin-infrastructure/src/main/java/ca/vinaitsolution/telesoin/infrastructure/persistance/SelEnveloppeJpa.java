package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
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
 * Une version enveloppée du sel de pseudonymisation (Devis 16.10, ADR-0101, Liquibase 142), en ajout seul. La base ne
 * contient que l'enveloppe : le sel ne se lit qu'au coffre, par la clé maîtresse de l'établissement.
 */
@Entity
@Immutable
@Table(name = "sel_de_pseudonymisation")
@IdClass(SelEnveloppeJpa.Cle.class)
public class SelEnveloppeJpa extends EntiteAIdentifiantAttribue<SelEnveloppeJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "version")
    private int version;

    @Column(name = "version_de_cle", length = 500, nullable = false)
    private String versionDeCle;

    // Pas de « @Lob » : comme la photo du profil, une longueur explicite se valide sur bytea et sur varbinary(max).
    @Column(name = "sel_enveloppe", length = 1024 * 1024, nullable = false)
    private byte[] selEnveloppe;

    @Column(name = "cree_par", length = 128, nullable = false)
    private String creePar;

    @Column(name = "cree_a", nullable = false)
    private Instant creeA;

    protected SelEnveloppeJpa() {
    }

    static SelEnveloppeJpa de(SelEnveloppe sel) {
        SelEnveloppeJpa ligne = new SelEnveloppeJpa();
        ligne.etablissement = sel.etablissement().code();
        ligne.version = sel.version();
        ligne.versionDeCle = sel.sel().versionDeCle();
        ligne.selEnveloppe = sel.sel().octets();
        ligne.creePar = sel.par();
        ligne.creeA = sel.creeA();
        return ligne;
    }

    SelEnveloppe versDomaine() {
        return new SelEnveloppe(new IdentifiantEtablissement(etablissement), version,
                new CleEnveloppee(versionDeCle, selEnveloppe), creePar, creeA);
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, version);
    }

    /** Clé composite : l'établissement et le numéro de version du sel. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private int version;

        public Cle() {
        }

        Cle(String etablissement, int version) {
            this.etablissement = etablissement;
            this.version = version;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && version == cle.version;
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, version);
        }
    }
}
