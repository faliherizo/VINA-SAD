package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import java.time.Clock;

/**
 * Portées d'essai pour les cas d'utilisation du dossier.
 *
 * <p>Sans équipe ni épisode : les essais qui ne portent pas sur la portée d'équipe construisent des
 * contextes aux permissions non résolues ou d'établissement, pour lesquels la portée ne lit rien —
 * seul le titre d'accès au dossier, et donc les consentements, décide.
 */
public final class PorteesDEssai {

    private PorteesDEssai() {
    }

    public static PorteeDuDossier duDossier(DepotConsentements consentements, Clock horloge) {
        return new PorteeDuDossier(new PorteeDesEquipes(new DepotsEnMemoire.Organisation()),
                new DepotsEnMemoire.Episodes(), consentements, horloge);
    }
}
