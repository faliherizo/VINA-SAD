package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import java.time.Instant;

/**
 * Ce qu'une attestation de note signée hors ligne laisse au journal (ADR-0171) : la note, l'empreinte et les deux
 * instants — jamais le texte de la note, qui est un renseignement de santé.
 */
public record AttestationConservee(String note, String empreinte, Instant signeeA, Instant recueA)
        implements PrecisionAuJournal {

    static AttestationConservee de(AttestationDeSignatureHorsLigne attestation) {
        return new AttestationConservee(attestation.note().toString(), attestation.signature().empreinte().hex(),
                attestation.signature().signeeA(), attestation.recueA());
    }

    @Override
    public String precisionAuJournal() {
        return "note " + note + " · empreinte SHA-256 " + empreinte + " · signée à " + signeeA
                + " selon l'appareil · reçue à " + recueA;
    }
}
