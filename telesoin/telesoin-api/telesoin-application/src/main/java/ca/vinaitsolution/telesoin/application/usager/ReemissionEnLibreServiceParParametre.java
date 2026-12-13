package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;

/**
 * La réémission en libre-service, lue dans le paramètre {@value #PARAMETRE} du module « usager » (US-645, DYN-05,
 * ADR-0244) : faux par défaut, comme l'étude le retient (« option ultérieure, désactivée par défaut »).
 */
public final class ReemissionEnLibreServiceParParametre implements ReemissionEnLibreService {

    public static final String MODULE = "usager";
    public static final String PARAMETRE = "reemissionEnLibreService";

    private final ParametresDEtablissement parametres;

    public ReemissionEnLibreServiceParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.booleen(PARAMETRE, false);
    }

    @Override
    public boolean permise(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE).valeur(PARAMETRE).map(Boolean::parseBoolean).orElse(false);
    }
}
