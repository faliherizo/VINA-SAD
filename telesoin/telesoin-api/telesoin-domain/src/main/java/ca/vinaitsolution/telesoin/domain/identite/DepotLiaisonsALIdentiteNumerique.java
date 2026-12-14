package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Liaisons des identités citoyennes aux comptes (US-649, ADR-0264) — port du domaine.
 *
 * <p>Sans contexte d'autorisation : la liaison s'écrit à l'activation et se lit à la connexion, avant qu'une session
 * existe. Chaque méthode reste bornée à l'établissement nommé.
 */
public interface DepotLiaisonsALIdentiteNumerique {

    /** La liaison de cette identité dans cet établissement. */
    Optional<LiaisonALIdentiteNumerique> duSujet(IdentifiantEtablissement etablissement, SujetInstitutionnel sujet);

    /** La liaison de ce compte avec cet émetteur, quel qu'en soit le sujet. */
    Optional<LiaisonALIdentiteNumerique> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                  String compte);

    /** Inscrit une liaison; une identité ou un compte déjà lié auprès du même émetteur est refusé par la base. */
    void lier(LiaisonALIdentiteNumerique liaison);
}
