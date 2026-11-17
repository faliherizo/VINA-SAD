package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * État de fédération tiré du générateur cryptographique du système.
 *
 * <p>256 bits : l'état doit être imprévisible pour un tiers, sans quoi celui-ci pourrait faire
 * aboutir chez nous une autorisation obtenue ailleurs. C'est la même exigence que pour un
 * identifiant de session, et le même coût — nul.
 */
public class GenerateurDEtatSecurise implements GenerateurDEtat {

    private static final int OCTETS = 32;

    private final SecureRandom alea = new SecureRandom();

    @Override
    public String etat() {
        byte[] tirage = new byte[OCTETS];
        alea.nextBytes(tirage);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tirage);
    }
}
