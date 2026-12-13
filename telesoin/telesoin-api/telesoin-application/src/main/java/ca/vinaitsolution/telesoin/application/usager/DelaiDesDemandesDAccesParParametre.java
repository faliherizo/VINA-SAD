package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDesDemandesDAcces;

/**
 * Le délai de conservation d'une demande d'accès, lu dans le paramètre {@value #PARAMETRE} du module « usager » (US-650,
 * DYN-05, ADR-0244), en jours, en vigueur au jour du calendrier de l'établissement. 30 jours par défaut.
 */
public final class DelaiDesDemandesDAccesParParametre implements DelaisDesDemandesDAcces {

    public static final String MODULE = "usager";
    public static final String PARAMETRE = "delaiDesDemandesDAccesEnJours";

    private final ParametresDEtablissement parametres;

    public DelaiDesDemandesDAccesParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.entier(PARAMETRE, DelaiDesDemandesDAcces.JOURS_MINIMUM,
                DelaiDesDemandesDAcces.JOURS_MAXIMUM, DelaiDesDemandesDAcces.JOURS_PAR_DEFAUT);
    }

    @Override
    public DelaiDesDemandesDAcces retenu(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE).valeur(PARAMETRE).map(Integer::parseInt)
                .map(DelaiDesDemandesDAcces::new).orElseGet(DelaiDesDemandesDAcces::parDefaut);
    }
}
