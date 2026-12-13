package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'attestation d'une note signée hors ligne (ADR-0171, Liquibase 208), en ajout seul. Une note en a au plus une : la
 * contrainte d'unicité de la base le garantit.
 */
@Entity
@Immutable
@Table(name = "signature_de_note_hors_ligne")
public class AttestationDeSignatureHorsLigneJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "note_id", nullable = false)
    private UUID note;

    @Column(name = "identifiant_client", nullable = false)
    private UUID identifiantClient;

    @Column(name = "signataire", length = 128, nullable = false)
    private String signataire;

    @Column(name = "signee_a", nullable = false)
    private Instant signeeA;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "recue_a", nullable = false)
    private Instant recueA;

    protected AttestationDeSignatureHorsLigneJpa() {
    }

    static AttestationDeSignatureHorsLigneJpa de(AttestationDeSignatureHorsLigne attestation) {
        SignatureHorsLigne signature = attestation.signature();
        AttestationDeSignatureHorsLigneJpa ligne = new AttestationDeSignatureHorsLigneJpa();
        ligne.identifiant = attestation.identifiant();
        ligne.etablissement = attestation.etablissement().code();
        ligne.usagerId = attestation.usager().valeur();
        ligne.note = attestation.note();
        ligne.identifiantClient = attestation.identifiantClient();
        ligne.signataire = signature.signataire();
        ligne.signeeA = signature.signeeA();
        ligne.empreinte = signature.empreinte().hex();
        ligne.recueA = attestation.recueA();
        return ligne;
    }

    AttestationDeSignatureHorsLigne versDomaine() {
        return new AttestationDeSignatureHorsLigne(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), note, identifiantClient,
                SignatureHorsLigne.de(signataire, signeeA, empreinte), recueA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
