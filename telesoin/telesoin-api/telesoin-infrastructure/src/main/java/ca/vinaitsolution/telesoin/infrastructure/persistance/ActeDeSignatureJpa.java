package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.Issue;
import ca.vinaitsolution.telesoin.domain.signature.Signataire;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un acte de signature d'un document : signature, cosignature ou approbation, accordée ou refusée (Liquibase 087 et
 * 212, ADR-0041, ADR-0173), en ajout seul. L'index unique (document, ordre) refuse deux décisions concurrentes au même
 * ordre du dossier.
 */
@Entity
@Immutable
@Table(name = "acte_de_signature")
public class ActeDeSignatureJpa extends EntiteAIdentifiantAttribue<UUID> {

    /**
     * L'ordre des actes d'un dossier : par leur ordre, ou, pour les actes d'avant les circuits (sans ordre), par
     * l'étape — signature, cosignature, approbation —; puis par l'instant.
     */
    static final Comparator<ActeDeSignatureJpa> DANS_LE_DOSSIER = Comparator
            .comparingInt((ActeDeSignatureJpa acte) -> acte.ordre != null ? acte.ordre : acte.etape.ordinal())
            .thenComparing(acte -> acte.survenuLe);

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "document_signe", nullable = false)
    private UUID documentSigne;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "etape", length = 16, nullable = false)
    private Etape etape;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16, nullable = false)
    private Issue issue;

    @Column(name = "signataire", length = 128, nullable = false)
    private String signataire;

    @Column(name = "nom", length = 200, nullable = false)
    private String nom;

    @Column(name = "qualite", length = 400, nullable = false)
    private String qualite;

    @Column(name = "libelle_qualite", length = 1000, nullable = false)
    private String libelleQualite;

    @Column(name = "profession", length = 300)
    private String profession;

    @Column(name = "survenu_le", nullable = false)
    private Instant survenuLe;

    @Column(name = "motif", length = 1000)
    private String motif;

    @Column(name = "ordre")
    private Integer ordre;

    protected ActeDeSignatureJpa() {
    }

    /** Le dernier acte du dossier, à son ordre. */
    static ActeDeSignatureJpa dernierDe(DossierDeSignature dossier) {
        DossierDeSignature.Signe document = dossier.document();
        ActeDeSignature acte = dossier.dernierActe();
        Signataire signataire = acte.signataire();
        ActeDeSignatureJpa ligne = new ActeDeSignatureJpa();
        ligne.identifiant = acte.identifiant();
        ligne.documentSigne = document.identifiant();
        ligne.etablissement = document.etablissement().code();
        ligne.usagerId = document.usager().valeur();
        ligne.etape = acte.etape();
        ligne.issue = acte.issue();
        ligne.signataire = signataire.identifiant();
        ligne.nom = signataire.nom();
        ligne.qualite = signataire.qualite().code();
        ligne.libelleQualite = signataire.qualite().libelle();
        ligne.profession = signataire.profession().orElse(null);
        ligne.survenuLe = acte.le();
        ligne.motif = acte.motif().orElse(null);
        ligne.ordre = dossier.ordreDuDernierActe();
        return ligne;
    }

    ActeDeSignature versDomaine() {
        return new ActeDeSignature(identifiant, etape, issue, new Signataire(signataire, nom,
                new Intervenant.Role(qualite, libelleQualite), Optional.ofNullable(profession)), survenuLe,
                Optional.ofNullable(motif));
    }

    UUID document() {
        return documentSigne;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
