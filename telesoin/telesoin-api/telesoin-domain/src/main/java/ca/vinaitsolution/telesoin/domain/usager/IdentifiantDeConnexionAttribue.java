package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * L'identifiant de connexion qu'attribue l'activation (US-643, ADR-0244) : non nominatif, tiré de l'aléa, de la forme
 * « u7kq-3mpx-9w ». Ni le courriel ni le nom : l'identifiant est unique sur toute la plateforme, et un identifiant
 * choisi déjà pris ailleurs révélerait à un établissement qu'une personne a un compte dans un autre.
 *
 * <p>Dix signes d'un alphabet de 32, sans 0, 1, i ni o : 50 bits, lus et recopiés sans ambiguïté.
 */
public record IdentifiantDeConnexionAttribue(String valeur) {

    static final String ALPHABET = "abcdefghjklmnpqrstuvwxyz23456789";
    private static final int SIGNES = 10;
    private static final Pattern FORME = Pattern.compile("[a-z2-9]{4}-[a-z2-9]{4}-[a-z2-9]{2}");

    public IdentifiantDeConnexionAttribue {
        if (valeur == null || !FORME.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.usager.identifiant-attribue-mal-forme",
                    "Un identifiant de connexion attribué a la forme « xxxx-xxxx-xx ».");
        }
    }

    /** Un identifiant neuf : chaque octet choisit un signe par ses cinq bits de poids faible, sans biais. */
    public static IdentifiantDeConnexionAttribue tirer(AleaDesInvitations alea) {
        byte[] octets = alea.octets(SIGNES);
        StringBuilder signes = new StringBuilder(SIGNES + 2);
        for (int rang = 0; rang < SIGNES; rang++) {
            if (rang == 4 || rang == 8) {
                signes.append('-');
            }
            signes.append(ALPHABET.charAt(octets[rang] & (ALPHABET.length() - 1)));
        }
        return new IdentifiantDeConnexionAttribue(signes.toString());
    }
}
