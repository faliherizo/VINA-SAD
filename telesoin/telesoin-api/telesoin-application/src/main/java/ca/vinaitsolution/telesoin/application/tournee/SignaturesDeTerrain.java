package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;

/**
 * Port de conservation de l'attestation d'une note signée hors ligne (ADR-0171), appelé dans la transaction qui
 * consigne la note : la note et sa preuve vont ensemble, ou ni l'une ni l'autre.
 */
@FunctionalInterface
public interface SignaturesDeTerrain {

    AttestationConservee conserver(ContexteAutorisation contexte, IdentifiantUsager usager,
                                   AttestationDeSignatureHorsLigne attestation);
}
