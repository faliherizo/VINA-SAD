package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;

/**
 * Les mécanismes d'exploitation autonome activés par l'établissement, lus dans les paramètres du module « rapports »
 * en vigueur au jour de son calendrier (critère 11.3, ADR-0098; DYN-05). Un paramètre absent vaut « non » : rien ne
 * s'ouvre sans que l'établissement l'ait choisi.
 */
public class ActivationAnalytiqueDeLEtablissement implements ActivationsAnalytiques {

    private final ParametresDEtablissement parametres;

    public ActivationAnalytiqueDeLEtablissement(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    @Override
    public ActivationAnalytique de(IdentifiantEtablissement etablissement) {
        return lire(parametres.enVigueur(etablissement, ActivationAnalytique.MODULE));
    }

    static ActivationAnalytique lire(ConfigurationDeModule configuration) {
        return new ActivationAnalytique(oui(configuration, ActivationAnalytique.ACCES_EN_LECTURE),
                oui(configuration, ActivationAnalytique.FLUX_ODATA), oui(configuration, ActivationAnalytique.CONSTRUCTEUR));
    }

    private static boolean oui(ConfigurationDeModule configuration, String cle) {
        return configuration.valeur(cle).map(Boolean::parseBoolean).orElse(false);
    }
}
