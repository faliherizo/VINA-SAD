package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Une signature personnelle confiée à un fournisseur (Liquibase 167, ADR-0126), désignée par son enveloppe. Elle
 * change d'état jusqu'à sa clôture : seuls l'état et l'instant de clôture se réécrivent.
 */
@Entity
@Table(name = "signature_personnelle")
@DynamicUpdate
public class SignaturePersonnelleJpa extends EntiteAIdentifiantAttribue<String> {

    @Id
    @Column(name = "enveloppe", length = 64)
    private String enveloppe;

    @Column(name = "fournisseur", length = 40, nullable = false, updatable = false)
    private String fournisseur;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "type_document", length = 60, nullable = false, updatable = false)
    private String typeDocument;

    @Column(name = "document", length = 120, nullable = false, updatable = false)
    private String document;

    @Enumerated(EnumType.STRING)
    @Column(name = "etape", length = 20, nullable = false, updatable = false)
    private Etape etape;

    @Column(name = "empreinte", length = 64, nullable = false, updatable = false)
    private String empreinte;

    @Column(name = "intervenant", length = 120, nullable = false, updatable = false)
    private String intervenant;

    @Column(name = "niveau", length = 30, nullable = false, updatable = false)
    private String niveau;

    @Column(name = "methodes", length = 120, nullable = false, updatable = false)
    private String methodes;

    @Column(name = "authentifiee_a", nullable = false, updatable = false)
    private Instant authentifieeA;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", length = 20, nullable = false)
    private SignaturePersonnelleEnCours.Etat etat;

    @Column(name = "ouverte_le", nullable = false, updatable = false)
    private Instant ouverteLe;

    @Column(name = "close_le")
    private Instant closeLe;

    protected SignaturePersonnelleJpa() {
    }

    static SignaturePersonnelleJpa de(SignaturePersonnelleEnCours signature) {
        SignaturePersonnelleEnCours.Demande demande = signature.demande();
        SignaturePersonnelleJpa ligne = new SignaturePersonnelleJpa();
        ligne.enveloppe = signature.enveloppe().identifiant();
        ligne.fournisseur = signature.fournisseur();
        ligne.etablissement = signature.etablissement().code();
        ligne.usagerId = signature.usager().valeur();
        ligne.typeDocument = demande.reference().type().code();
        ligne.document = demande.reference().identifiant();
        ligne.etape = demande.etape();
        ligne.empreinte = demande.empreinte().hex();
        ligne.intervenant = demande.intervenant();
        ligne.niveau = demande.niveau().code();
        ligne.methodes = demande.authentification().methodesEnTexte();
        ligne.authentifieeA = demande.authentification().authentifieeA();
        ligne.ouverteLe = signature.ouverteLe();
        ligne.changer(signature);
        return ligne;
    }

    /** Porte le nouvel état de la signature, et sa clôture s'il y a lieu. */
    void changer(SignaturePersonnelleEnCours signature) {
        etat = signature.etat();
        closeLe = signature.close().orElse(null);
    }

    SignaturePersonnelleEnCours versDomaine() {
        return new SignaturePersonnelleEnCours(new EnveloppeDeSignature(enveloppe), fournisseur,
                new IdentifiantEtablissement(etablissement), new IdentifiantUsager(usagerId),
                new SignaturePersonnelleEnCours.Demande(new DocumentSignable.Reference(new TypeDeDocument(typeDocument),
                        document), etape, new EmpreinteDuContenu(empreinte), intervenant,
                        new NiveauDeSignature(niveau), PreuveDAuthentification.lue(authentifieeA, methodes)),
                etat, ouverteLe, Optional.ofNullable(closeLe));
    }

    @Override
    public String getId() {
        return enveloppe;
    }
}
