package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Port des comptes d'accès. */
public interface DepotComptes {

    /**
     * Retrouve un compte par son identifiant de connexion, sans contexte d'autorisation.
     *
     * <p>C'est le seul port de la plateforme qui n'en prend pas, et il faut dire pourquoi :
     * l'ouverture de session <em>précède</em> l'existence d'un contexte. Exiger celui-ci rendrait
     * l'authentification impossible.
     *
     * <p>L'identifiant de connexion est donc <strong>unique sur toute la plateforme</strong>, non
     * par établissement : sans quoi il faudrait demander son établissement à l'utilisateur avant de
     * savoir qui il est — ce que personne ne sait faire de mémoire.
     */
    Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant);

    /**
     * Vrai si cet identifiant de connexion est déjà pris, <strong>dans n'importe quel établissement</strong> : il est
     * unique sur toute la plateforme. Ne rend qu'un booléen, sans rien du compte trouvé : la base cloisonnée ne montre
     * pas les comptes des autres établissements, mais leur identifiant reste réservé (ADR-0090).
     */
    default boolean identifiantDeConnexionPris(String identifiant) {
        return parIdentifiantDeConnexion(identifiant).isPresent();
    }

    /** Comptes d'un établissement — lecture d'administration, cloisonnée comme le reste. */
    List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                             IdentifiantEtablissement etablissement);

    void enregistrer(CompteUtilisateur compte);
}
