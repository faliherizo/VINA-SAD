package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import java.security.SecureRandom;

/**
 * L'aléa des invitations au portail (US-642, ADR-0244) : {@link SecureRandom}, jamais {@code Random}, dont quelques
 * tirages observés suffisent à prévoir les suivants — et donc le jeton d'une invitation voisine.
 */
public class AleaCryptographiqueDesInvitations implements AleaDesInvitations {

    private final SecureRandom aleatoire = new SecureRandom();

    @Override
    public byte[] octets(int nombre) {
        byte[] octets = new byte[nombre];
        aleatoire.nextBytes(octets);
        return octets;
    }
}
