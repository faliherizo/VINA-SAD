package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un document signé, son contenu et la règle figés à la signature (Liquibase 087 et 212, ADR-0041, ADR-0173), en
 * ajout seul : l'index unique (établissement, type, document) refuse de signer deux fois le même document. Les
 * colonnes des rôles d'avant les circuits (087) ne sont plus écrites.
 */
@Entity
@Immutable
@Table(name = "document_signe")
public class DocumentSigneJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "type_document", length = 40, nullable = false)
    private String typeDocument;

    @Column(name = "document", length = 80, nullable = false)
    private String document;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "titre", length = 300, nullable = false)
    private String titre;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "regle_version", nullable = false)
    private int regleVersion;

    @Column(name = "signature_requise", nullable = false)
    private boolean signatureRequise;

    protected DocumentSigneJpa() {
    }

    static DocumentSigneJpa de(DossierDeSignature dossier) {
        DossierDeSignature.Signe signe = dossier.document();
        DocumentSigneJpa ligne = new DocumentSigneJpa();
        ligne.identifiant = signe.identifiant();
        ligne.etablissement = signe.etablissement().code();
        ligne.usagerId = signe.usager().valeur();
        ligne.typeDocument = signe.reference().type().code();
        ligne.document = signe.reference().identifiant();
        ligne.auteur = signe.auteur();
        ligne.titre = signe.titre();
        ligne.empreinte = signe.empreinte().hex();
        ligne.regleVersion = dossier.regle().version();
        ligne.signatureRequise = dossier.regle().exigences().signatureRequise();
        return ligne;
    }

    DossierDeSignature.Signe signe() {
        return new DossierDeSignature.Signe(identifiant, new DocumentSignable.Reference(new TypeDeDocument(typeDocument),
                document), new IdentifiantEtablissement(etablissement), new IdentifiantUsager(usagerId), auteur, titre,
                new EmpreinteDuContenu(empreinte));
    }

    DossierDeSignature.RegleAppliquee regle(List<EtapeDuCircuit> etapes) {
        return new DossierDeSignature.RegleAppliquee(regleVersion, new ExigencesDeSignature(signatureRequise, etapes));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
