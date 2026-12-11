package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.util.function.Function;

/**
 * L'écart d'arrivée tenu pour « à l'heure » sur la route exécutée d'une équipe (critère 6.6, ADR-0070) : celui du lieu
 * de l'équipe — unité, puis territoire, puis établissement (US-613, ADR-0214).
 */
@FunctionalInterface
public interface ToleranceDEcartDeRoute {

    Duration pour(ContexteAutorisation contexte, IdentifiantEquipe equipe);

    /** La même tolérance pour toutes les équipes d'un établissement. */
    static ToleranceDEcartDeRoute partout(Function<IdentifiantEtablissement, Duration> tolerance) {
        return (contexte, equipe) -> tolerance.apply(contexte.etablissement());
    }
}
