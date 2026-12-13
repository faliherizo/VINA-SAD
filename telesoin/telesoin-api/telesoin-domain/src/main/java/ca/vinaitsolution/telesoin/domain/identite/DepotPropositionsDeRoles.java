package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des rôles proposés par les groupes du fournisseur (ADR-0249).
 *
 * <p>Sans contexte d'autorisation : la proposition s'inscrit pendant la connexion. Chaque méthode reste bornée à
 * l'établissement nommé.
 */
public interface DepotPropositionsDeRoles {

    /** Les propositions en attente de l'établissement, des plus anciennes aux plus récentes. */
    List<PropositionDeRole> enAttente(IdentifiantEtablissement etablissement);

    Optional<PropositionDeRole> parIdentifiant(IdentifiantEtablissement etablissement, UUID identifiant);

    /** Inscrit une proposition nouvelle, ou la décision d'une proposition existante. */
    void enregistrer(PropositionDeRole proposition);
}
