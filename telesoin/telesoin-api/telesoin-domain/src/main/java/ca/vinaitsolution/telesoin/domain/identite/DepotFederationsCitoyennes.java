package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/**
 * Fournisseurs d'identité citoyenne déclarés par les établissements (US-649, ADR-0264) — port du domaine.
 *
 * <p>Sans contexte d'autorisation, comme {@link DepotConfigurationsDeFederation} : la configuration se lit avant qu'une
 * session existe, à l'activation et à la connexion; chaque méthode reste bornée à l'établissement nommé.
 */
public interface DepotFederationsCitoyennes {

    Optional<FederationCitoyenne> de(IdentifiantEtablissement etablissement);

    /** Les fournisseurs actifs, qu'offrent l'écran de connexion et l'écran d'activation, par établissement. */
    List<FederationCitoyenne> actives();

    /** Remplace la configuration de l'établissement, ou l'inscrit. */
    void enregistrer(FederationCitoyenne federation);
}
