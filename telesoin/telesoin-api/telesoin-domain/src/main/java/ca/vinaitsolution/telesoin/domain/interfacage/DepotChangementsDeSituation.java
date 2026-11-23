package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les changements de situation et leurs décisions, en ajout seul (critère 5.4, ADR-0063). */
public interface DepotChangementsDeSituation {

    void signaler(ChangementDeSituation changement);

    /** Consigne la décision d'un changement; une seule par changement. */
    void decider(ChangementDeSituation decide);

    Optional<ChangementDeSituation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Ceux qui attendent une décision, le plus ancien d'abord; puis les décidés récents, au besoin. */
    List<ChangementDeSituation> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite);
}
