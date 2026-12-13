package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import ca.vinaitsolution.telesoin.domain.communication.echanges.VersionDuTexte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fils d'échanges entre intervenants, messages, accusés et réactions (addenda 1, Q35; ADR-0182, Liquibase 224;
 * ADR-0229), en ajout seul : une clôture, un archivage, une suppression et un accusé s'inscrivent une fois dans leur
 * table, à clé primaire, le premier faisant foi; une version ou un geste de réaction s'ajoute; rien ne se réécrit.
 */
@Repository
public class DepotEchangesJpa implements DepotEchanges {

    private final FilsDEchangeRepository fils;
    private final ArchivagesDeFilsRepository archivages;
    private final ParticipationsAUnFilRepository participations;
    private final FinsDeParticipationRepository fins;
    private final MessagesDEchangeRepository messages;
    private final VersionsDeMessagesRepository versions;
    private final PiecesDEchangeRepository pieces;
    private final SuppressionsDeMessagesRepository suppressions;
    private final AccusesDeMessagesRepository accuses;
    private final ReactionsAUnEchangeRepository reactions;

    public DepotEchangesJpa(FilsDEchangeRepository fils, ArchivagesDeFilsRepository archivages,
                            ParticipationsAUnFilRepository participations, FinsDeParticipationRepository fins,
                            MessagesDEchangeRepository messages, VersionsDeMessagesRepository versions,
                            PiecesDEchangeRepository pieces, SuppressionsDeMessagesRepository suppressions,
                            AccusesDeMessagesRepository accuses, ReactionsAUnEchangeRepository reactions) {
        this.fils = fils;
        this.archivages = archivages;
        this.participations = participations;
        this.fins = fins;
        this.messages = messages;
        this.versions = versions;
        this.pieces = pieces;
        this.suppressions = suppressions;
        this.accuses = accuses;
        this.reactions = reactions;
    }

    /** Un fil déjà créé — même identifiant, ou même équipe — garde ses participations : rien n'est ajouté. */
    @Override
    @Transactional
    public void creer(Fil fil) {
        if (fils.creer(fil) == 1) {
            fil.participations().forEach(participation -> ajouter(fil.identifiant(), fil.etablissement(), participation));
        }
    }

    @Override
    @Transactional
    public void ajouter(UUID fil, IdentifiantEtablissement etablissement, Participation participation) {
        participations.saveAndFlush(ParticipationAUnFilJpa.de(fil, etablissement, participation));
        participation.jusqua().ifPresent(fin -> clore(fil, etablissement, participation));
    }

    @Override
    @Transactional
    public void clore(UUID fil, IdentifiantEtablissement etablissement, Participation close) {
        fins.clore(fil, etablissement.code(), close);
    }

    @Override
    @Transactional
    public void archiver(Fil archive, String par) {
        archivages.archiver(archive, par);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Fil> fil(ContexteAutorisation contexte, UUID identifiant) {
        return reconstituer(contexte, fils.fil(contexte.etablissement().code(), identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Fil> filDEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return reconstituer(contexte, fils.filDEquipe(contexte.etablissement().code(), equipe.valeur())).stream()
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Fil> filsDe(ContexteAutorisation contexte, String compte) {
        return reconstituer(contexte, fils.filsDe(contexte.etablissement().code(), compte));
    }

    private List<Fil> reconstituer(ContexteAutorisation contexte, List<FilsDEchangeRepository.FilLu> lus) {
        if (lus.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<Participation>> parFil = participations.desFils(contexte.etablissement().code(),
                        lus.stream().map(lu -> lu.fil().identifiant()).toList()).stream()
                .collect(Collectors.groupingBy(lue -> lue.participation().fil(), Collectors.mapping(
                        lue -> lue.participation().versDomaine(lue.jusqua()), Collectors.toList())));
        return lus.stream().map(lu -> Fil.reconstituer(lu.fil().etat(),
                parFil.getOrDefault(lu.fil().identifiant(), List.of()), Optional.ofNullable(lu.archiveLe()))).toList();
    }

    @Override
    @Transactional
    public void envoyer(MessageDEchange message) {
        messages.saveAndFlush(MessageDEchangeJpa.de(message));
        message.versions().forEach(version -> modifier(message, version));
        for (PieceDEchange piece : message.pieces()) {
            pieces.saveAndFlush(PieceDEchangeJpa.de(message, piece));
        }
        message.suppression().ifPresent(suppression -> supprimer(message, suppression));
    }

    @Override
    @Transactional
    public void modifier(MessageDEchange message, VersionDuTexte version) {
        versions.saveAndFlush(VersionDeMessageDEchangeJpa.de(message, version));
    }

    @Override
    @Transactional
    public void supprimer(MessageDEchange message, Suppression suppression) {
        suppressions.supprimer(message, suppression);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDEchange> messages(ContexteAutorisation contexte, UUID fil) {
        return reconstituerLesMessages(contexte, messages.duFil(contexte.etablissement().code(), fil));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageDEchange> message(ContexteAutorisation contexte, UUID identifiant) {
        return reconstituerLesMessages(contexte, messages.message(contexte.etablissement().code(), identifiant))
                .stream().findFirst();
    }

    private List<MessageDEchange> reconstituerLesMessages(ContexteAutorisation contexte,
                                                          List<MessagesDEchangeRepository.MessageLu> lus) {
        if (lus.isEmpty()) {
            return List.of();
        }
        String etablissement = contexte.etablissement().code();
        List<UUID> cles = lus.stream().map(lu -> lu.message().getId()).toList();
        Map<UUID, List<VersionDuTexte>> versionsParMessage = versions
                .findByEtablissementAndMessageInOrderByNumeroAsc(etablissement, cles).stream()
                .collect(Collectors.groupingBy(VersionDeMessageDEchangeJpa::message,
                        Collectors.mapping(VersionDeMessageDEchangeJpa::versDomaine, Collectors.toList())));
        Map<UUID, List<PieceDEchange>> piecesParMessage = pieces
                .findByEtablissementAndMessageInOrderByNomAscIdentifiantAsc(etablissement, cles).stream()
                .collect(Collectors.groupingBy(PieceDEchangeJpa::message,
                        Collectors.mapping(PieceDEchangeJpa::versDomaine, Collectors.toList())));
        return lus.stream().map(lu -> MessageDEchange.reconstituer(lu.message().identite(), lu.message().adresse(),
                versionsParMessage.getOrDefault(lu.message().getId(), List.of()),
                piecesParMessage.getOrDefault(lu.message().getId(), List.of()),
                Optional.ofNullable(lu.suppression()).map(SuppressionDeMessageDEchangeJpa::versDomaine))).toList();
    }

    @Override
    @Transactional
    public void accuser(Accuse accuse) {
        accuses.accuser(accuse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Accuse> accuses(ContexteAutorisation contexte, Set<UUID> desFils) {
        if (desFils.isEmpty()) {
            return List.of();
        }
        return accuses.findByEtablissementAndFilIn(contexte.etablissement().code(), desFils).stream()
                .map(AccuseDeMessageDEchangeJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void reagir(GesteDeReaction geste) {
        reactions.saveAndFlush(ReactionAUnEchangeJpa.de(geste));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReactionPosee> reactions(ContexteAutorisation contexte, Set<UUID> desFils) {
        if (desFils.isEmpty()) {
            return List.of();
        }
        return reactions.enVigueur(contexte.etablissement().code(), desFils).stream()
                .map(ReactionAUnEchangeJpa::versDomaine).toList();
    }
}
