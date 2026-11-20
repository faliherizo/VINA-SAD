package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des mandats confiés aux partenaires, de leurs messages et de leurs signalements (ADR-0047). */
public interface DepotMandats {

    void confier(Mandat mandat);

    /**
     * Inscrit la fin du mandat.
     *
     * @return faux s'il avait déjà pris fin; rien n'est alors écrit
     */
    boolean terminer(Mandat termine);

    Optional<Mandat> mandat(ContexteAutorisation contexte, UUID identifiant);

    /** Les mandats du partenaire, terminés compris, les plus récents d'abord. */
    List<Mandat> duPartenaire(ContexteAutorisation contexte, UUID partenaire);

    /** Les mandats que suivent les équipes de la portée — ou tout l'établissement —, les plus récents d'abord. */
    List<Mandat> desEquipes(ContexteAutorisation contexte, PorteeDeLecture portee);

    /** Le mandat né de cette orientation, s'il y en a un. */
    Optional<Mandat> deLOrientation(ContexteAutorisation contexte, UUID orientation);

    void ecrire(MessageDeMandat message);

    /** Les messages de ces mandats, dans l'ordre où ils ont été écrits. */
    List<MessageDeMandat> messages(ContexteAutorisation contexte, Collection<UUID> mandats);

    void signaler(Signalement signalement);

    /**
     * Inscrit la prise en charge du signalement.
     *
     * @return faux s'il était déjà pris en charge; rien n'est alors écrit
     */
    boolean prendreEnCharge(Signalement pris);

    Optional<Signalement> signalement(ContexteAutorisation contexte, UUID identifiant);

    /** Les signalements de ces mandats, les plus récents d'abord. */
    List<Signalement> signalements(ContexteAutorisation contexte, Collection<UUID> mandats);
}
