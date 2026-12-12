package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les doublons d'usagers et leurs décisions, en ajout seul (critère 19.7, ADR-0065). */
public interface DepotDoublonsDUsagers {

    void signaler(DoublonDUsagers doublon);

    /** Ajoute au doublon sa dernière décision. */
    void decider(DoublonDUsagers doublon);

    Optional<DoublonDUsagers> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Les doublons qui nomment ces deux dossiers, dans un sens ou dans l'autre. */
    List<DoublonDUsagers> entre(ContexteAutorisation contexte, IdentifiantUsager un, IdentifiantUsager autre);

    /**
     * Les doublons qui nomment ce dossier, conservé ou versé, toutes décisions comprises (US-637, ADR-0243) : de quoi
     * dire, à l'ouverture d'un dossier, s'il a été fusionné et dans lequel.
     */
    List<DoublonDUsagers> quiNomment(ContexteAutorisation contexte, IdentifiantUsager dossier);

    /** Les plus récents : à décider seulement, ou tous. */
    List<DoublonDUsagers> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite);
}
