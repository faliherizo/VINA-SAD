package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** DYN-SA-05 — une configuration ne respecte pas le schéma déclaré par son module. */
public class ConfigurationInvalide extends RegleMetierViolee {
    public ConfigurationInvalide(String message) {
        super(message);
    }
}
