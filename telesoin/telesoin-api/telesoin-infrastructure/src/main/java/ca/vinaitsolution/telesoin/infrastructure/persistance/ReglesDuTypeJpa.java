package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.hibernate.annotations.Immutable;

/**
 * Une version des règles d'un type de prestataire (critère 8.3; ADR-0141, Liquibase 191), en ajout seul : un numéro
 * par type et par établissement, que la clé primaire garde. Les règles sont figées en JSON trié
 * ({@link DepotReglesDesTypesJpa#figer}) : elles se relisent telles qu'elles ont été publiées.
 */
@Entity
@Immutable
@Table(name = "regles_type_partenaire")
@IdClass(ReglesDuTypeJpa.Cle.class)
public class ReglesDuTypeJpa extends EntiteAIdentifiantAttribue<ReglesDuTypeJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "type_valeur_id")
    private UUID type;

    @Id
    @Column(name = "version")
    private int version;

    @Column(name = "regles", nullable = false, columnDefinition = "text")
    private String regles;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "signe_par", length = 128, nullable = false)
    private String signePar;

    @Column(name = "signe_le", nullable = false)
    private Instant signeLe;

    protected ReglesDuTypeJpa() {
    }

    /** La version, ses règles figées en ce texte. */
    static ReglesDuTypeJpa de(VersionDesReglesDuType publiee, String figees) {
        ReglesDuTypeJpa ligne = new ReglesDuTypeJpa();
        ligne.etablissement = publiee.etablissement().code();
        ligne.type = publiee.type().valeur();
        ligne.version = publiee.numero();
        ligne.regles = figees;
        ligne.motif = publiee.signature().motif();
        ligne.signePar = publiee.signature().par();
        ligne.signeLe = publiee.signature().le();
        return ligne;
    }

    /** La version relue, ses règles dégelées par cette lecture. */
    VersionDesReglesDuType versDomaine(Function<String, ReglesDuTypeDePartenaire> degeler) {
        return new VersionDesReglesDuType(new IdentifiantEtablissement(etablissement), new IdentifiantValeur(type),
                version, degeler.apply(regles), new VersionDesReglesDuType.Signature(signePar, signeLe, motif));
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, type, version);
    }

    /** Clé composite : l'établissement, le type et le numéro de version. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private UUID type;
        private int version;

        public Cle() {
        }

        public Cle(String etablissement, UUID type, int version) {
            this.etablissement = etablissement;
            this.type = type;
            this.version = version;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(type, cle.type) && version == cle.version;
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, type, version);
        }
    }
}
