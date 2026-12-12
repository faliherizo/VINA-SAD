package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;

/**
 * Le second facteur à l'activation, lu dans le paramètre {@value #PARAMETRE} du module « usager » (US-643, DYN-05,
 * ADR-0244), en vigueur au jour du calendrier de l'établissement : « propose » par défaut, ou « impose ».
 */
public final class SecondFacteurDeLUsagerParParametre implements SecondFacteurDeLUsager {

    public static final String MODULE = "usager";
    public static final String PARAMETRE = "secondFacteurDeLUsager";
    public static final String PROPOSE = "propose";
    public static final String IMPOSE = "impose";

    private final ParametresDEtablissement parametres;

    public SecondFacteurDeLUsagerParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.choix(PARAMETRE, PROPOSE, PROPOSE, IMPOSE);
    }

    @Override
    public boolean impose(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE).valeur(PARAMETRE).map(IMPOSE::equals).orElse(false);
    }
}
