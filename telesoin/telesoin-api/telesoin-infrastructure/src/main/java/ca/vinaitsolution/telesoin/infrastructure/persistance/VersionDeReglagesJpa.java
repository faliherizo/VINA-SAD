package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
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
 * Une version publiée des réglages d'un module (Liquibase 057; FONC-T05), en ajout seul : ses valeurs figées en JSON
 * ({@link JsonFige}). Le numéro est de la clé primaire : deux publications simultanées du même numéro, la base refuse
 * la seconde.
 */
@Entity
@Immutable
@Table(name = "reglage_module_version")
@IdClass(VersionDeReglagesJpa.Cle.class)
public class VersionDeReglagesJpa extends EntiteAIdentifiantAttribue<VersionDeReglagesJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "module_cle", length = 41)
    private String module;

    @Id
    @Column(name = "version")
    private int version;

    @Column(name = "valeurs", nullable = false, columnDefinition = "text")
    private String valeurs;

    @Column(name = "signe_par", length = 128, nullable = false)
    private String signePar;

    @Column(name = "signe_a", nullable = false)
    private Instant signeA;

    protected VersionDeReglagesJpa() {
    }

    static VersionDeReglagesJpa de(IdentifiantEtablissement etablissement, VersionDeReglages publiee, JsonFige json) {
        VersionDeReglagesJpa ligne = new VersionDeReglagesJpa();
        ligne.etablissement = etablissement.code();
        ligne.module = publiee.module().valeur();
        ligne.version = publiee.numero();
        ligne.valeurs = json.dictionnaire(publiee.valeurs());
        ligne.signePar = publiee.signature().par();
        ligne.signeA = publiee.signature().le();
        return ligne;
    }

    VersionDeReglages versDomaine(JsonFige json) {
        return new VersionDeReglages(new CleDeModule(module), version, json.lireDictionnaire(valeurs),
                new SignatureDeVersion(signePar, signeA));
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, module, version);
    }

    /** Clé composite : l'établissement, le module et le numéro de sa version. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String module;
        private int version;

        public Cle() {
        }

        Cle(String etablissement, String module, int version) {
            this.etablissement = etablissement;
            this.module = module;
            this.version = version;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(module, cle.module) && version == cle.version;
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, module, version);
        }
    }
}
