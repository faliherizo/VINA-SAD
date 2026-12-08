package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.partage.InscriptionsDesUsagers;
import java.time.Clock;

/**
 * Portées d'essai pour les cas d'utilisation du dossier.
 *
 * <p>Sans équipe ni épisode : les essais qui ne portent pas sur la portée d'équipe construisent des
 * contextes aux permissions non résolues ou d'établissement, pour lesquels la portée ne lit rien —
 * seul le titre d'accès au dossier, et donc les consentements, décide.
 *
 * <p>Inscriptions (C-2026-006) : {@link #duDossier(DepotConsentements, Clock)} tient tout usager pour
 * inscrit dans l'établissement de la session, parce que ces essais ne portent pas sur lui; un essai qui
 * éprouve le refus d'une écriture hors de l'établissement passe ses propres inscriptions.
 */
public final class PorteesDEssai {

    /** Tout usager est inscrit dans l'établissement de toute session : l'établissement n'est pas l'objet de l'essai. */
    public static final InscriptionsDesUsagers TOUS_INSCRITS = (contexte, usager) -> true;

    private PorteesDEssai() {
    }

    public static PorteeDuDossier duDossier(DepotConsentements consentements, Clock horloge) {
        return duDossier(consentements, TOUS_INSCRITS, horloge);
    }

    public static PorteeDuDossier duDossier(DepotConsentements consentements, InscriptionsDesUsagers inscriptions,
                                            Clock horloge) {
        return new PorteeDuDossier(new PorteeDesEquipes(new DepotsEnMemoire.Organisation()),
                new PorteeDuDossier.Registres(new DepotsEnMemoire.Episodes(), consentements, inscriptions),
                (contexte, usager) -> { }, horloge);
    }
}
