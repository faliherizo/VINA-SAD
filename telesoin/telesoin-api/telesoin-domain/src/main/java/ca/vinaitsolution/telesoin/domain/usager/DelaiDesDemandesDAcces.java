package ca.vinaitsolution.telesoin.domain.usager;

import java.time.Duration;

/**
 * Combien de temps une demande d'accès reste dans la file avant d'être épurée (US-650, DYN-05) : de 1 à 365 jours,
 * 30 par défaut. Passé ce délai, elle n'est plus traitée : une demande oubliée ne garde pas indéfiniment le nom, la
 * date de naissance et le courriel qu'un inconnu a pu saisir.
 */
public record DelaiDesDemandesDAcces(int jours) {

    public static final int JOURS_MINIMUM = 1;
    public static final int JOURS_MAXIMUM = 365;
    public static final int JOURS_PAR_DEFAUT = 30;

    public DelaiDesDemandesDAcces {
        if (jours < JOURS_MINIMUM || jours > JOURS_MAXIMUM) {
            throw DemandeDAccesInvalide.delai();
        }
    }

    public static DelaiDesDemandesDAcces parDefaut() {
        return new DelaiDesDemandesDAcces(JOURS_PAR_DEFAUT);
    }

    public Duration duree() {
        return Duration.ofDays(jours);
    }
}
