package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des attestations de notes signées hors ligne (ADR-0171) : en ajout seul, une par note au plus.
 */
public interface DepotAttestationsDeSignatureHorsLigne {

    /**
     * Conserve l'attestation.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si la note en a déjà une
     */
    void conserver(AttestationDeSignatureHorsLigne attestation);

    /** L'attestation de la note, si elle a été signée hors ligne. */
    Optional<AttestationDeSignatureHorsLigne> deLaNote(IdentifiantEtablissement etablissement, UUID note);
}
