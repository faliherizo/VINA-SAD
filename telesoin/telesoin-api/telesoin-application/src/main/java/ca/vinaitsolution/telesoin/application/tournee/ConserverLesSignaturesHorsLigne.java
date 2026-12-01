package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;

/**
 * Conserve au dossier l'attestation d'une note signée hors ligne, et la journalise (addenda 1, Q24; critères 4.8 et
 * 6.9 du Devis, ADR-0171).
 *
 * <p>Appelé par la synchronisation, après la vérification de la note et sa consignation, dans la même transaction.
 * Il vérifie encore ce qui ne dépend que de lui : la personne transmet sa propre signature, dans son
 * établissement — une attestation au nom d'un autre ne s'écrit jamais, d'où qu'elle vienne.
 */
public class ConserverLesSignaturesHorsLigne implements SignaturesDeTerrain {

    private final DepotAttestationsDeSignatureHorsLigne depot;

    public ConserverLesSignaturesHorsLigne(DepotAttestationsDeSignatureHorsLigne depot) {
        this.depot = depot;
    }

    @Override
    @Journalise(ActeJournalise.CONSERVER_UNE_SIGNATURE_HORS_LIGNE)
    public AttestationConservee conserver(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          AttestationDeSignatureHorsLigne attestation) {
        contexte.exigerPermission(SynchroniserLesSaisies.SYNCHRONISER, Role.ROLE_TS_INTERVENANT);
        if (!attestation.signature().signataire().equals(contexte.identifiantUtilisateur())
                || !attestation.etablissement().equals(contexte.etablissement())
                || !attestation.usager().equals(usager)) {
            throw new AccesRefuse("refus.application.tournee.attestation-d-un-autre",
                    "Une attestation de signature hors ligne ne se conserve qu'au nom de son signataire, dans son "
                            + "établissement.");
        }
        depot.conserver(attestation);
        return AttestationConservee.de(attestation);
    }
}
