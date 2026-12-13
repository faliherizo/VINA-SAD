package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La preuve d'une signature personnelle, rattachée à l'acte qu'elle prouve (Liquibase 167, ADR-0126), en ajout seul :
 * la base refuse de la modifier ou de l'effacer hors d'une destruction sur instruction.
 */
@Entity
@Immutable
@Table(name = "preuve_de_signature_personnelle")
public class PreuveDeSignaturePersonnelleJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "acte_de_signature")
    private UUID acteDeSignature;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "fournisseur", length = 40, nullable = false)
    private String fournisseur;

    @Column(name = "enveloppe", length = 64, nullable = false)
    private String enveloppe;

    @Column(name = "signataire_fournisseur", length = 120, nullable = false)
    private String signataireFournisseur;

    @Column(name = "niveau", length = 30, nullable = false)
    private String niveau;

    @Column(name = "methodes", length = 120, nullable = false)
    private String methodes;

    @Column(name = "authentifiee_a", nullable = false)
    private Instant authentifieeA;

    @Column(name = "signee_le", nullable = false)
    private Instant signeeLe;

    protected PreuveDeSignaturePersonnelleJpa() {
    }

    /** La preuve du dernier acte du dossier. */
    static PreuveDeSignaturePersonnelleJpa de(DossierDeSignature dossier, PreuveDeSignaturePersonnelle preuve) {
        PreuveDeSignaturePersonnelleJpa ligne = new PreuveDeSignaturePersonnelleJpa();
        ligne.acteDeSignature = dossier.dernierActe().identifiant();
        ligne.etablissement = dossier.document().etablissement().code();
        ligne.usagerId = dossier.document().usager().valeur();
        ligne.fournisseur = preuve.fournisseur();
        ligne.enveloppe = preuve.enveloppe().identifiant();
        ligne.signataireFournisseur = preuve.signataire();
        ligne.niveau = preuve.niveau().code();
        ligne.methodes = preuve.authentification().methodesEnTexte();
        ligne.authentifieeA = preuve.authentification().authentifieeA();
        ligne.signeeLe = preuve.signeeLe();
        return ligne;
    }

    PreuveDeSignaturePersonnelle versDomaine() {
        return new PreuveDeSignaturePersonnelle(fournisseur, new EnveloppeDeSignature(enveloppe), signataireFournisseur,
                new NiveauDeSignature(niveau), PreuveDAuthentification.lue(authentifieeA, methodes), signeeLe);
    }

    @Override
    public UUID getId() {
        return acteDeSignature;
    }
}
