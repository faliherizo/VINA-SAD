package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import java.util.Optional;

/**
 * L'adresse d'expédition des invitations, lue dans le paramètre {@value #PARAMETRE} du module « usager » (US-644,
 * DYN-05) : celle que l'établissement a fait reconnaître par son relais (SPF, DKIM). Vide, l'adresse de la plateforme.
 */
public final class ExpediteurDesInvitationsParParametre implements ExpediteurDesInvitations {

    public static final String PARAMETRE = "expediteurDesInvitations";

    private final ParametresDEtablissement parametres;

    public ExpediteurDesInvitationsParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.texteFacultatif(PARAMETRE);
    }

    @Override
    public Optional<String> de(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, DureeDesInvitationsParParametre.MODULE).valeur(PARAMETRE)
                .map(String::strip).filter(valeur -> !valeur.isEmpty());
    }
}
