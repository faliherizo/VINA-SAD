package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;

/**
 * Port des configurations de modules par établissement (DYN-SA-05).
 *
 * <p>Rend les valeurs <em>saisies</em>, brutes : le schéma courant du module les complète et les
 * revalide à la lecture — un défaut ajouté par une nouvelle version s'applique ainsi sans migration.
 */
public interface DepotConfigurationsDesModules {

    Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module);

    void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration);
}
