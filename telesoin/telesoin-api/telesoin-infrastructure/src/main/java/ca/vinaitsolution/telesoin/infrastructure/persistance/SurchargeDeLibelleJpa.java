package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une surcharge de libellé saisie par un établissement (critère 1.2, ADR-0087, Liquibase 127), en ajout seul. Le
 * rang, attribué par la base, départage deux saisies du même instant; une valeur absente est un retour au libellé
 * livré.
 */
@Entity
@Immutable
@Table(name = "surcharge_de_libelle")
public class SurchargeDeLibelleJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "rang", insertable = false, updatable = false)
    private Long rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "cle", length = 160, nullable = false)
    private String cle;

    @Column(name = "langue", length = 2, nullable = false)
    private String langue;

    @Column(name = "valeur", length = 1000)
    private String valeur;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "saisie_a", nullable = false)
    private Instant saisieA;

    protected SurchargeDeLibelleJpa() {
    }

    static SurchargeDeLibelleJpa de(UUID identifiant, IdentifiantEtablissement etablissement,
                                    SurchargeDeLibelle surcharge) {
        SurchargeDeLibelleJpa ligne = new SurchargeDeLibelleJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = etablissement.code();
        ligne.cle = surcharge.cle().valeur();
        ligne.langue = surcharge.langue().code();
        ligne.valeur = surcharge.valeur().orElse(null);
        ligne.auteur = surcharge.auteur();
        ligne.saisieA = surcharge.saisieA();
        return ligne;
    }

    SurchargeDeLibelle versDomaine() {
        return new SurchargeDeLibelle(new CleDeLibelle(cle), new LangueDeLibelle(langue), Optional.ofNullable(valeur),
                auteur, saisieA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
