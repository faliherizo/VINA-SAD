package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Port des fils d'échanges, de leurs messages et de ce qui les accompagne (ADR-0182), en ajout seul : une
 * participation se clôt une fois, un message ajoute des versions et se supprime une fois, un accusé s'inscrit une fois,
 * une réaction s'inscrit geste par geste. Les lectures se font dans l'établissement du contexte, jamais au-delà.
 *
 * <p>Contrat commun à toutes les implémentations (tests de contrat) : ce qui s'écrit se relit à l'identique; un fil
 * d'équipe est unique pour son équipe; les messages d'un fil se rendent dans l'ordre d'envoi.
 */
public interface DepotEchanges {

    /** Inscrit un fil et ses participations initiales. */
    void creer(Fil fil);

    /** Inscrit une participation de plus au fil. */
    void ajouter(UUID fil, IdentifiantEtablissement etablissement, Participation participation);

    /** Inscrit la fin d'une participation, une fois. */
    void clore(UUID fil, IdentifiantEtablissement etablissement, Participation close);

    void archiver(Fil archive, String par);

    Optional<Fil> fil(ContexteAutorisation contexte, UUID identifiant);

    /** Le fil de cette équipe, s'il a déjà été ouvert. */
    Optional<Fil> filDEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe);

    /** Les fils transverses et à deux où ce compte a participé un jour, archivés compris. */
    List<Fil> filsDe(ContexteAutorisation contexte, String compte);

    void envoyer(MessageDEchange message);

    void modifier(MessageDEchange message, VersionDuTexte version);

    void supprimer(MessageDEchange message, Suppression suppression);

    /** Les messages du fil, dans l'ordre d'envoi, versions et pièces comprises. */
    List<MessageDEchange> messages(ContexteAutorisation contexte, UUID fil);

    Optional<MessageDEchange> message(ContexteAutorisation contexte, UUID identifiant);

    /** Inscrit l'accusé de réception, ou de lecture, d'un compte; sans effet s'il l'est déjà. */
    void accuser(Accuse accuse);

    /** Les accusés des messages de ces fils. */
    List<Accuse> accuses(ContexteAutorisation contexte, Set<UUID> fils);

    /** Inscrit un geste de réaction : posée, ou retirée. */
    void reagir(GesteDeReaction geste);

    /** Les réactions qui tiennent, sur les messages de ces fils. */
    List<ReactionPosee> reactions(ContexteAutorisation contexte, Set<UUID> fils);

    /** Un accusé : ce compte a reçu, ou lu, ce message, à cet instant. */
    record Accuse(IdentifiantEtablissement etablissement, UUID fil, UUID message, String compte, boolean lu,
                  Instant le) {
    }

    /** Un geste de réaction, inscrit tel quel : la réaction en vigueur est le dernier geste. */
    record GesteDeReaction(UUID identifiant, IdentifiantEtablissement etablissement, UUID fil, ReactionPosee reaction,
                           boolean posee, Instant le) {
    }
}
