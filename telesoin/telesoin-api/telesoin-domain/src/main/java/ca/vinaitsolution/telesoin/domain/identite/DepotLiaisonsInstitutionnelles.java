package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Port des liaisons entre sujets institutionnels et comptes (ADR-0158).
 *
 * <p>Sans contexte d'autorisation, comme {@link DepotComptes#parIdentifiantDeConnexion(String)} : la liaison se lit et
 * s'écrit pendant la connexion, avant qu'un contexte existe. Chaque méthode reste bornée à l'établissement nommé.
 */
public interface DepotLiaisonsInstitutionnelles {

    /** La liaison en vigueur de ce sujet dans cet établissement. */
    Optional<LiaisonInstitutionnelle> duSujet(IdentifiantEtablissement etablissement, SujetInstitutionnel sujet);

    /** La liaison en vigueur de ce compte avec cet émetteur, quel qu'en soit le sujet. */
    Optional<LiaisonInstitutionnelle> duCompte(IdentifiantEtablissement etablissement, String emetteur, String compte);

    /** Inscrit une liaison; un sujet ou un compte déjà lié auprès du même émetteur est refusé par la base. */
    void lier(LiaisonInstitutionnelle liaison);
}
