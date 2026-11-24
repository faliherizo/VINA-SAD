package ca.vinaitsolution.telesoin.application.notification;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.PreferencesDeDiffusion;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Les canaux de chaque sujet, lus aux paramètres en vigueur de l'établissement (module « plateforme », ADR-0095);
 * un paramètre jamais fixé vaut le choix par défaut du sujet.
 */
public class PreferencesDeDiffusionDeLEtablissement implements PreferencesDeDiffusion {

    public static final String MODULE = "plateforme";

    private final ParametresDEtablissement parametres;

    public PreferencesDeDiffusionDeLEtablissement(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    @Override
    public boolean diffuse(IdentifiantEtablissement etablissement, SujetDeNotification sujet, Canal canal) {
        return parametres.enVigueur(etablissement, MODULE).valeur(sujet.parametre(canal)).map(Boolean::parseBoolean)
                .orElseGet(() -> sujet.diffuseParDefaut(canal));
    }
}
