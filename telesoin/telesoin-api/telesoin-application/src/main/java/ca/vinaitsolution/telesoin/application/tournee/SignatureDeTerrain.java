package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import java.time.Instant;

/**
 * La signature d'une note, telle que l'appareil la transmet avec elle (addenda 1, Q24; ADR-0171) : le compte qui a
 * signé, l'instant de l'appareil et l'empreinte SHA-256 du contenu canonique, en hexadécimal minuscule.
 */
public record SignatureDeTerrain(String signataire, Instant signeeA, String empreinte) {

    /** La signature au domaine; une empreinte mal formée est refusée sous sa clé. */
    public SignatureHorsLigne versLeDomaine() {
        return SignatureHorsLigne.de(signataire, signeeA, empreinte);
    }
}
