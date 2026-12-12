package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.usager.PresentationDesFusions;

/**
 * La présentation des dossiers fusionnés lue dans le paramètre {@value #PARAMETRE} du module « usager » (critère 19.7,
 * US-637, DYN-05, ADR-0243), en vigueur au jour du calendrier de l'établissement : la changer vaut dès sa date d'effet,
 * sans redémarrage. « redirection » par défaut — un établissement qui n'a rien fixé est mené au dossier conservé.
 */
public final class PresentationDesFusionsParParametre implements PresentationsDesFusions {

    public static final String MODULE = "usager";
    public static final String PARAMETRE = "presentationDesDossiersFusionnes";

    private final ParametresDEtablissement parametres;

    public PresentationDesFusionsParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /** Le paramètre que le module « usager » déclare. */
    public static ChampDeConfiguration champ() {
        return ChampDeConfiguration.choix(PARAMETRE, PresentationDesFusions.REDIRECTION.code(),
                PresentationDesFusions.codes().toArray(String[]::new));
    }

    @Override
    public PresentationDesFusions retenue(IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE).valeur(PARAMETRE).map(PresentationDesFusions::deCode)
                .orElse(PresentationDesFusions.REDIRECTION);
    }
}
