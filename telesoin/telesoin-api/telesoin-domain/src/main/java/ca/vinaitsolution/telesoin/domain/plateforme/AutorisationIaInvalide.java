package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une autorisation d'utiliser l'IA, ou une décision de l'organisme à son sujet, est incomplète ou incohérente. */
public class AutorisationIaInvalide extends RegleMetierViolee {
    public AutorisationIaInvalide(String message) {
        super(message);
    }
}
