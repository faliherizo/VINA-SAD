package ca.vinaitsolution.telesoin.application.volumetrie;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Optional;

/**
 * Les compteurs que la volumétrie lit dans des modules facultatifs (ADR-0166) : les alertes de la télésurveillance, le
 * parc des objets connectés. Vides quand le module n'est pas offert à l'établissement du contexte : la volumétrie du
 * soutien à domicile n'en dépend pas.
 */
public interface CompteursFacultatifs {

    /** Alertes encore ouvertes, dont celles de niveau prioritaire. */
    record Alertes(long ouvertes, long prioritaires) {
    }

    /** Le parc d'appareils, par état. */
    record Parc(long total, long actifs, long enReserve, long reattributions, long indisponibles) {
    }

    Optional<Alertes> alertes(ContexteAutorisation contexte);

    Optional<Parc> parc(ContexteAutorisation contexte);
}
