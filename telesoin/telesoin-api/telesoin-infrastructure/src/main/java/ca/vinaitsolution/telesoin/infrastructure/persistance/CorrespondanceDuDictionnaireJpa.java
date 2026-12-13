package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une correspondance d'une fiche du dictionnaire avec le code d'une nomenclature externe (critère 11.4, Liquibase 081 et
 * 250). Elle s'inscrit une fois; ensuite seules sa fin de validité et son retrait changent : ce qui a été transmis sous
 * un code doit pouvoir se relire.
 */
@Entity
@Table(name = "dictionnaire_correspondance")
public class CorrespondanceDuDictionnaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "entree_id", nullable = false, updatable = false)
    private UUID entreeId;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "nomenclature_valeur_id", nullable = false, updatable = false)
    private UUID nomenclatureValeurId;

    @Column(name = "code", length = 60, nullable = false, updatable = false)
    private String code;

    @Column(name = "libelle", length = 200, updatable = false)
    private String libelle;

    @Column(name = "valide_du", nullable = false, updatable = false)
    private LocalDate valideDu;

    @Column(name = "valide_au")
    private LocalDate valideAu;

    @Column(name = "ajoutee_par", length = 128, nullable = false, updatable = false)
    private String ajouteePar;

    @Column(name = "ajoutee_a", nullable = false, updatable = false)
    private Instant ajouteeA;

    @Column(name = "retiree_par", length = 128)
    private String retireePar;

    @Column(name = "retiree_a")
    private Instant retireeA;

    protected CorrespondanceDuDictionnaireJpa() {
    }

    static CorrespondanceDuDictionnaireJpa de(UUID entree, IdentifiantEtablissement etablissement,
                                              Correspondance correspondance) {
        CorrespondanceDuDictionnaireJpa ligne = new CorrespondanceDuDictionnaireJpa();
        ligne.identifiant = correspondance.identifiant();
        ligne.entreeId = entree;
        ligne.etablissement = etablissement.code();
        ligne.nomenclatureValeurId = correspondance.nomenclature().valeur();
        ligne.code = correspondance.code();
        ligne.libelle = correspondance.libelle();
        ligne.valideDu = correspondance.validite().du();
        ligne.ajouteePar = correspondance.ajouteePar();
        ligne.ajouteeA = correspondance.ajouteeA();
        ligne.cloturer(correspondance);
        return ligne;
    }

    /** La fin de validité et le retrait, seuls à changer après l'inscription. */
    void cloturer(Correspondance correspondance) {
        Correspondance.Retrait retrait = correspondance.retrait();
        this.valideAu = correspondance.validite().au();
        this.retireePar = retrait == null ? null : retrait.par();
        this.retireeA = retrait == null ? null : retrait.a();
    }

    UUID entree() {
        return entreeId;
    }

    Correspondance versDomaine() {
        return new Correspondance(identifiant, new IdentifiantValeur(nomenclatureValeurId), code, libelle,
                new PeriodeDeValidite(valideDu, valideAu), ajouteePar, ajouteeA,
                retireePar == null ? null : new Correspondance.Retrait(retireePar, retireeA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
