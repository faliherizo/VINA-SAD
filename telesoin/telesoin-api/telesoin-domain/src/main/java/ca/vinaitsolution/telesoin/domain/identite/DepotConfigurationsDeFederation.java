package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Fournisseurs d'identités déclarés par les établissements — port du domaine. */
public interface DepotConfigurationsDeFederation {

    Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement);

    /** Les fournisseurs actifs, qu'offre l'écran de connexion. */
    List<ConfigurationDeFederation> actives();

    void enregistrer(ConfigurationDeFederation configuration);
}
