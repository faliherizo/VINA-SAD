package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Une incompatibilité de permissions d'un établissement (critère 18.8; ADR-0082, Liquibase 123). Une règle levée reçoit
 * sa levée, par {@link IncompatibilitesDePermissionsRepository#lever}, et reste inscrite : aucune ligne ne s'efface.
 */
@Entity
@Table(name = "incompatibilite_permissions")
public class IncompatibiliteDePermissionsJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "premiere", length = 80, nullable = false, updatable = false)
    private String premiere;

    @Column(name = "seconde", length = 80, nullable = false, updatable = false)
    private String seconde;

    @Column(name = "motif", length = 500, nullable = false, updatable = false)
    private String motif;

    @Column(name = "declaree_par", length = 128, nullable = false, updatable = false)
    private String declareePar;

    @Column(name = "declaree_le", nullable = false, updatable = false)
    private Instant declareeLe;

    @Column(name = "levee_par", length = 128)
    private String leveePar;

    @Column(name = "levee_le")
    private Instant leveeLe;

    protected IncompatibiliteDePermissionsJpa() {
    }

    static IncompatibiliteDePermissionsJpa de(IncompatibiliteDePermissions regle) {
        IncompatibiliteDePermissionsJpa ligne = new IncompatibiliteDePermissionsJpa();
        ligne.identifiant = regle.identifiant();
        ligne.etablissement = regle.etablissement().code();
        ligne.premiere = regle.premiere();
        ligne.seconde = regle.seconde();
        ligne.motif = regle.motif();
        ligne.declareePar = regle.declaration().par();
        ligne.declareeLe = regle.declaration().le();
        return ligne;
    }

    IncompatibiliteDePermissions versDomaine() {
        return new IncompatibiliteDePermissions(identifiant, new IdentifiantEtablissement(etablissement), premiere,
                seconde, motif, new SignatureDeVersion(declareePar, declareeLe));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
