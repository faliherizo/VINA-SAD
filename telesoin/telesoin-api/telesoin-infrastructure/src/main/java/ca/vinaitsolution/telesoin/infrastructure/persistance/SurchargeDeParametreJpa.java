package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import org.hibernate.annotations.Immutable;

/**
 * Une surcharge locale d'un paramètre de module, sur un territoire ou une unité (ADR-0024, Liquibase 071), en ajout
 * seul. Une valeur absente est un retour à l'héritage.
 */
@Entity
@Immutable
@Table(name = "parametre_localise")
@IdClass(SurchargeDeParametreJpa.Cle.class)
public class SurchargeDeParametreJpa extends EntiteAIdentifiantAttribue<SurchargeDeParametreJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "module_cle", length = 41)
    private String module;

    @Id
    @Column(name = "niveau", length = 16)
    private String niveau;

    @Id
    @Column(name = "code_lieu", length = 64)
    private String codeLieu;

    @Id
    @Column(name = "cle", length = 63)
    private String cle;

    @Id
    @Column(name = "saisie_a")
    private Instant saisieA;

    @Column(name = "valeur", length = 500)
    private String valeur;

    @Column(name = "effectif_du", nullable = false)
    private LocalDate effectifDu;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    protected SurchargeDeParametreJpa() {
    }

    static SurchargeDeParametreJpa de(IdentifiantEtablissement etablissement, SurchargeDeParametre surcharge) {
        SurchargeDeParametreJpa ligne = new SurchargeDeParametreJpa();
        ligne.etablissement = etablissement.code();
        ligne.module = surcharge.module().valeur();
        ligne.niveau = surcharge.cible().niveau();
        ligne.codeLieu = surcharge.cible().code();
        ligne.cle = surcharge.cle();
        ligne.saisieA = surcharge.saisieA();
        ligne.valeur = surcharge.valeur().orElse(null);
        ligne.effectifDu = surcharge.effectifDu();
        ligne.auteur = surcharge.auteur();
        return ligne;
    }

    SurchargeDeParametre versDomaine() {
        return new SurchargeDeParametre(new CibleDeSurcharge(niveau, codeLieu), new CleDeModule(module), cle,
                Optional.ofNullable(valeur), effectifDu, auteur, saisieA);
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, module, niveau, codeLieu, cle, saisieA);
    }

    /** Clé composite : l'établissement, le module, la cible (niveau et lieu), le paramètre et l'instant de saisie. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String module;
        private String niveau;
        private String codeLieu;
        private String cle;
        private Instant saisieA;

        public Cle() {
        }

        Cle(String etablissement, String module, String niveau, String codeLieu, String cle, Instant saisieA) {
            this.etablissement = etablissement;
            this.module = module;
            this.niveau = niveau;
            this.codeLieu = codeLieu;
            this.cle = cle;
            this.saisieA = saisieA;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle autreCle && Objects.equals(etablissement, autreCle.etablissement)
                    && Objects.equals(module, autreCle.module) && Objects.equals(niveau, autreCle.niveau)
                    && Objects.equals(codeLieu, autreCle.codeLieu) && Objects.equals(cle, autreCle.cle)
                    && Objects.equals(saisieA, autreCle.saisieA);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, module, niveau, codeLieu, cle, saisieA);
        }
    }
}
