package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDeSuspensionApresLeSuivi;

/**
 * Le délai de suspension du compte de l'usager après la clôture de son dernier épisode, lu dans le paramètre
 * {@value #PARAMETRE} du module « usager » (US-645, DYN-05, ADR-0244), en jours. 30 jours par défaut.
 */
public final class DelaiDeSuspensionApresLeSuiviParParametre implements DelaisDeSuspensionApresLeSuivi {

    public static final String MODULE = "usager";
    public static final String PARAMETRE = "delaiDeSuspensionApresLeSuiviEnJours";

    private final ParametresDEtablissement parametres;

    public DelaiDeSuspensionApresLeSuiviParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.entier(PARAMETRE, DelaiDeSuspensionApresLeSuivi.JOURS_MINIMUM,
                DelaiDeSuspensionApresLeSuivi.JOURS_MAXIMUM, DelaiDeSuspensionApresLeSuivi.JOURS_PAR_DEFAUT);
    }

    @Override
    public DelaiDeSuspensionApresLeSuivi retenu(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE).valeur(PARAMETRE).map(Integer::parseInt)
                .map(DelaiDeSuspensionApresLeSuivi::new).orElseGet(DelaiDeSuspensionApresLeSuivi::parDefaut);
    }
}
