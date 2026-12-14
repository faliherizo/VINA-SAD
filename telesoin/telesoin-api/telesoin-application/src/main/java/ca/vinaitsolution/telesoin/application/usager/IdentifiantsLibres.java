package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.AucunIdentifiantLibre;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantDeConnexionAttribue;

/**
 * L'identifiant de connexion non nominatif qu'une activation attribue (US-643, ADR-0244), par mot de passe ou par
 * l'identité numérique (US-649) : tiré de l'aléa, jamais déjà pris.
 */
final class IdentifiantsLibres {

    /** Tirages d'un identifiant libre avant d'abandonner : à 50 bits, un seul suffit toujours. */
    static final int TIRAGES = 3;

    private final DepotComptes comptes;
    private final AleaDesInvitations alea;

    IdentifiantsLibres(DepotComptes comptes, AleaDesInvitations alea) {
        this.comptes = comptes;
        this.alea = alea;
    }

    /** @throws AucunIdentifiantLibre si chaque tirage tombe sur un identifiant déjà pris */
    IdentifiantDeConnexionAttribue tirer() {
        for (int tirage = 0; tirage < TIRAGES; tirage++) {
            IdentifiantDeConnexionAttribue identifiant = IdentifiantDeConnexionAttribue.tirer(alea);
            if (!comptes.identifiantDeConnexionPris(identifiant.valeur())) {
                return identifiant;
            }
        }
        throw new AucunIdentifiantLibre();
    }
}
