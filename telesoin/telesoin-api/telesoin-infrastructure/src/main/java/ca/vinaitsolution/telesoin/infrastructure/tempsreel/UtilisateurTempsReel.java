package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.security.Principal;

/**
 * Principal d'une connexion temps réel : l'utilisateur authentifié à la poignée de main.
 *
 * <p>Son nom est l'identifiant de l'utilisateur, et c'est lui qui route les files individuelles :
 * sans principal nommé ainsi, un refus adressé à son auteur ne trouverait pas de destinataire.
 *
 * @param utilisateur     l'identité, son établissement et ses rôles, tels que la session les porte
 * @param issuDUneSession vrai si l'identité vient d'une session ouverte — elle désigne alors un compte,
 *                        relu à chaque trame; faux pour une identité d'en-têtes de développement
 */
record UtilisateurTempsReel(UtilisateurTelesoin utilisateur, boolean issuDUneSession) implements Principal {

    @Override
    public String getName() {
        return utilisateur.identifiant();
    }

    /**
     * Retrouve l'identité d'une trame, ou refuse.
     *
     * <p>Une trame sans ce principal n'a pas traversé la poignée de main authentifiée : elle n'a
     * aucune identité à faire valoir, et rien ne doit être décidé pour elle.
     */
    static UtilisateurTempsReel de(Principal principal) {
        if (principal instanceof UtilisateurTempsReel utilisateur) {
            return utilisateur;
        }
        throw new AccesRefuse("Connexion temps réel sans identité authentifiée.");
    }
}
