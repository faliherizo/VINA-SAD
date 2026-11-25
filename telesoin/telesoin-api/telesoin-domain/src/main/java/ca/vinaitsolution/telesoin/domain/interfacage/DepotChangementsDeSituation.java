package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les changements de situation et leurs décisions, en ajout seul (critère 5.4, ADR-0063). */
public interface DepotChangementsDeSituation {

    void signaler(ChangementDeSituation changement);

    /** Consigne la décision d'un changement; une seule par changement. */
    void decider(ChangementDeSituation decide);

    /** Consigne l'annulation d'un changement par sa source; une seule par changement. */
    void annuler(ChangementDeSituation annule);

    /** Consigne la prise en acte d'une annulation; une seule par changement. */
    void prendreActe(ChangementDeSituation pris);

    /** Les changements non annulés que cette source a dits de cet usager par cet événement, le plus récent d'abord. */
    List<ChangementDeSituation> annulables(ContexteAutorisation contexte, IdentifiantUsager usager, String source,
                                           String evenement);

    Optional<ChangementDeSituation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Ceux qui attendent une décision, le plus ancien d'abord; puis les décidés récents, au besoin. */
    List<ChangementDeSituation> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite);
}
