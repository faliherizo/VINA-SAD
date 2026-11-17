package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Empreintes de mot de passe, par BCrypt.
 *
 * <p>BCrypt plutôt qu'un condensat simple : il est lent par construction et sale automatiquement,
 * ce qui rend inutilisable une table précalculée. Le facteur de coût est explicite — il devra
 * augmenter à mesure que le matériel progresse, et le laisser implicite ferait vieillir la
 * protection sans que personne ne s'en aperçoive.
 *
 * <p>Adaptateur, non domaine : l'algorithme se remplacera un jour, et seule cette classe changera.
 */
@Component
public class EmpreinteBCrypt implements EmpreinteMotDePasse {

    /** Douze tours : environ 250 ms sur le matériel de 2026, ce qui reste tenable à la connexion. */
    private static final int COUT = 12;

    private final BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder(COUT);

    @Override
    public String calculer(String motDePasseEnClair) {
        return encodeur.encode(motDePasseEnClair);
    }

    @Override
    public boolean correspond(String motDePasseEnClair, String empreinte) {
        if (motDePasseEnClair == null || empreinte == null) {
            return false;
        }
        try {
            return encodeur.matches(motDePasseEnClair, empreinte);
        } catch (IllegalArgumentException empreinteMalFormee) {
            // Une empreinte illisible n'authentifie personne, et ne doit pas faire tomber la
            // requête : le refus ordinaire s'applique.
            return false;
        }
    }
}
