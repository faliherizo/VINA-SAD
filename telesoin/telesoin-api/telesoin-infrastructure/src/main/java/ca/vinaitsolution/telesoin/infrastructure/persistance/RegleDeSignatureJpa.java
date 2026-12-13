package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version de règle de signature — une ligne de la matrice des signatures — (Liquibase 087 et 212, ADR-0041,
 * ADR-0173), en ajout seul : l'index unique (établissement, type, déclinaison, version) refuse deux publications
 * concurrentes au même rang. Les colonnes des rôles d'avant les circuits (087) ne sont plus écrites.
 */
@Entity
@Immutable
@Table(name = "regle_de_signature")
public class RegleDeSignatureJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "type_document", length = 40, nullable = false)
    private String typeDocument;

    @Column(name = "declinaison", length = 40, nullable = false)
    private String declinaison;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "en_vigueur_le", nullable = false)
    private LocalDate enVigueurLe;

    @Column(name = "signature_requise", nullable = false)
    private boolean signatureRequise;

    @Column(name = "publiee_par", length = 128, nullable = false)
    private String publieePar;

    @Column(name = "publiee_le", nullable = false)
    private Instant publieeLe;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected RegleDeSignatureJpa() {
    }

    static RegleDeSignatureJpa de(RegleDeSignature regle) {
        RegleDeSignatureJpa ligne = new RegleDeSignatureJpa();
        ligne.identifiant = regle.identifiant();
        ligne.etablissement = regle.etablissement().code();
        ligne.typeDocument = regle.type().code();
        ligne.declinaison = regle.declinaison().code();
        ligne.version = regle.version();
        ligne.enVigueurLe = regle.enVigueurLe();
        ligne.signatureRequise = regle.exigences().signatureRequise();
        ligne.publieePar = regle.publication().par();
        ligne.publieeLe = regle.publication().le();
        ligne.motif = regle.publication().motif();
        return ligne;
    }

    /** La version, avec les étapes de son circuit. */
    RegleDeSignature versDomaine(List<EtapeDuCircuit> etapes) {
        return new RegleDeSignature(identifiant, new IdentifiantEtablissement(etablissement),
                new TypeDeDocument(typeDocument), new Declinaison(declinaison), version, enVigueurLe,
                new ExigencesDeSignature(signatureRequise, etapes),
                new RegleDeSignature.Publication(publieePar, publieeLe, motif));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
