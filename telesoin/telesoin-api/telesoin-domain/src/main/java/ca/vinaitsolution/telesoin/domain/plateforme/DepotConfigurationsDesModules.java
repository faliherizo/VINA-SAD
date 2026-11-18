package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.Map;

/**
 * Port des configurations de modules par établissement (DYN-SA-05) et de leurs versions publiées
 * (FONC-T05).
 *
 * <p>Rend les valeurs <em>saisies</em>, brutes : le schéma courant du module les complète et les
 * revalide à la lecture — un défaut ajouté par une nouvelle version s'applique ainsi sans migration.
 */
public interface DepotConfigurationsDesModules {

    Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module);

    /**
     * Remplace les réglages du module et, dans la même écriture, publie une {@link VersionDeReglages}
     * signée si la dernière ne les décrit plus.
     */
    void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration,
                     SignatureDeVersion signature);

    /** Les versions publiées des réglages du module, de la première à la dernière. */
    List<VersionDeReglages> versions(IdentifiantEtablissement etablissement, CleDeModule module);
}
