package ca.vinaitsolution.telesoin.domain.clientexterne;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Identifiant d'un client chez l'émetteur de jetons ({@code client_id}, RFC 6749) : c'est par lui que la plateforme
 * reconnaît, dans un jeton, quel système l'appelle. Unique sur toute la plateforme : un même client ne parle jamais
 * au nom de deux établissements.
 */
public record IdentifiantDeClient(String valeur) {

    static final int LONGUEUR_MAXIMALE = 255;

    /* Les caractères qu'un émetteur admet dans un client_id usuel; ni espace ni caractère de commande. */
    private static final Pattern ADMIS = Pattern.compile("[A-Za-z0-9._:@/-]+");

    public IdentifiantDeClient {
        valeur = valeur == null ? "" : valeur.strip();
        if (valeur.isEmpty() || valeur.length() > LONGUEUR_MAXIMALE || !ADMIS.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.clientexterne.identifiant-client-compte-1-caracteres-lettres-chiffres",
                    "L'identifiant de client compte de 1 à {{longueurMaximale}} caractères : lettres, chiffres et . _ : @ / - seulement.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
    }

    @Override
    public String toString() {
        return valeur;
    }
}
