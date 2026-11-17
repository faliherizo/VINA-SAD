package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Optional;

/**
 * Réglage des rappels d'un établissement.
 *
 * <p>Une seule ligne par établissement : le réglage est une décision d'organisation du service, non
 * une donnée d'usager. L'absence de ligne signifie « le défaut », jamais « pas de rappels ».
 */
public interface DepotReglageDesRappels {

    void enregistrer(ReglageDesRappels reglage);

    Optional<ReglageDesRappels> reglageDe(ContexteAutorisation contexte);
}
