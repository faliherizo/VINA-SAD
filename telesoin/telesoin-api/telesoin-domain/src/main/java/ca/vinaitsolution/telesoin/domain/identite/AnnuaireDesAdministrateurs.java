package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port de lecture des comptes d'administration d'un établissement, pour l'exploitation.
 *
 * <p>Il ne prend pas de contexte d'autorisation, et c'est voulu : il sert précisément à
 * l'exploitant, qui n'appartient pas à l'établissement lu. La règle d'accès est portée par le cas
 * d'utilisation, qui exige le rôle d'exploitant. Le port reste étroit — il ne livre que les comptes
 * porteurs du rôle d'administration — pour qu'aucun autre usage ne puisse s'y greffer et lister
 * le personnel soignant d'un établissement depuis la plateforme.
 */
public interface AnnuaireDesAdministrateurs {

    /** Comptes porteurs du rôle d'administration dans l'établissement, triés par nom affiché. */
    List<CompteUtilisateur> administrateursDe(IdentifiantEtablissement etablissement);
}
