package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les faits reçus d'I-CLSC proposés à l'équipe, et leurs décisions, en ajout seul (critère 19.8, ADR-0112). */
public interface DepotFaitsICLSC {

    /** Propose le fait; faux s'il est déjà connu (même clé dans l'établissement) : rien n'est proposé deux fois. */
    boolean proposer(FaitICLSCPropose fait);

    /** Consigne la décision d'un fait; une seule par fait. */
    void decider(FaitICLSCPropose decide);

    Optional<FaitICLSCPropose> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Ceux qui attendent une décision, le plus ancien d'abord; puis les décidés récents, au besoin. */
    List<FaitICLSCPropose> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite);
}
