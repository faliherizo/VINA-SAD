package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Adresse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.NatureDuFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import ca.vinaitsolution.telesoin.domain.communication.echanges.VersionDuTexte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Les fils d'échanges en mémoire (ADR-0182), fidèles au contrat du port ({@code ContratDuDepotDesEchanges}) : ce qui
 * s'écrit se relit à l'identique, copié; une clôture, un archivage, une suppression et un accusé ne s'inscrivent
 * qu'une fois; un fil d'équipe est unique; rien ne franchit l'établissement.
 */
public class EchangesEnMemoire implements DepotEchanges {

    private record LigneDeFil(Fil.Etat etat, List<Participation> participations, Optional<Instant> archiveLe) {
    }

    private record LigneDeMessage(MessageDEchange.Identite identite, Adresse adresse, List<VersionDuTexte> versions,
                                  List<PieceDEchange> pieces, Optional<Suppression> suppression) {
    }

    private record CleDAccuse(UUID message, String compte, boolean lu) {
    }

    private final Map<UUID, LigneDeFil> fils = new LinkedHashMap<>();
    private final Map<UUID, LigneDeMessage> messages = new LinkedHashMap<>();
    private final Map<CleDAccuse, Accuse> accuses = new LinkedHashMap<>();
    private final List<GesteDeReaction> gestes = new ArrayList<>();

    @Override
    public void creer(Fil fil) {
        boolean equipeDejaOuverte = fil.equipe().isPresent() && fils.values().stream()
                .anyMatch(ligne -> ligne.etat().etablissement().equals(fil.etablissement())
                        && ligne.etat().equipe().equals(fil.equipe()));
        if (!equipeDejaOuverte) {
            fils.put(fil.identifiant(), new LigneDeFil(fil.etat(), new ArrayList<>(fil.participations()),
                    fil.archiveLe()));
        }
    }

    @Override
    public void ajouter(UUID fil, IdentifiantEtablissement etablissement, Participation participation) {
        fils.get(fil).participations().add(participation);
    }

    @Override
    public void clore(UUID fil, IdentifiantEtablissement etablissement, Participation close) {
        List<Participation> participations = fils.get(fil).participations();
        participations.replaceAll(participation -> participation.identifiant().equals(close.identifiant())
                && participation.jusqua().isEmpty() ? close : participation);
    }

    @Override
    public void archiver(Fil archive, String par) {
        LigneDeFil ligne = fils.get(archive.identifiant());
        if (ligne.archiveLe().isEmpty()) {
            fils.put(archive.identifiant(), new LigneDeFil(ligne.etat(), ligne.participations(), archive.archiveLe()));
        }
    }

    @Override
    public Optional<Fil> fil(ContexteAutorisation contexte, UUID identifiant) {
        return Optional.ofNullable(fils.get(identifiant))
                .filter(ligne -> ligne.etat().etablissement().equals(contexte.etablissement()))
                .map(EchangesEnMemoire::fil);
    }

    @Override
    public Optional<Fil> filDEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return fils.values().stream().filter(ligne -> ligne.etat().etablissement().equals(contexte.etablissement()))
                .filter(ligne -> ligne.etat().equipe().equals(Optional.of(equipe)))
                .findFirst().map(EchangesEnMemoire::fil);
    }

    @Override
    public List<Fil> filsDe(ContexteAutorisation contexte, String compte) {
        return fils.values().stream().filter(ligne -> ligne.etat().etablissement().equals(contexte.etablissement()))
                .filter(ligne -> ligne.etat().nature() != NatureDuFil.EQUIPE)
                .filter(ligne -> ligne.participations().stream().anyMatch(p -> p.compte().equals(compte)))
                .map(EchangesEnMemoire::fil).toList();
    }

    private static Fil fil(LigneDeFil ligne) {
        return Fil.reconstituer(ligne.etat(), List.copyOf(ligne.participations()), ligne.archiveLe());
    }

    @Override
    public void envoyer(MessageDEchange message) {
        messages.put(message.identifiant(), new LigneDeMessage(message.identite(), message.adresse(),
                new ArrayList<>(message.versions()), message.pieces(), message.suppression()));
    }

    @Override
    public void modifier(MessageDEchange message, VersionDuTexte version) {
        messages.get(message.identifiant()).versions().add(version);
    }

    @Override
    public void supprimer(MessageDEchange message, Suppression suppression) {
        LigneDeMessage ligne = messages.get(message.identifiant());
        if (ligne.suppression().isEmpty()) {
            messages.put(message.identifiant(), new LigneDeMessage(ligne.identite(), ligne.adresse(), ligne.versions(),
                    ligne.pieces(), Optional.of(suppression)));
        }
    }

    @Override
    public List<MessageDEchange> messages(ContexteAutorisation contexte, UUID fil) {
        return messages.values().stream().filter(ligne -> ligne.identite().fil().equals(fil))
                .filter(ligne -> ligne.identite().etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparing(ligne -> ligne.identite().envoyeLe()))
                .map(EchangesEnMemoire::message).toList();
    }

    @Override
    public Optional<MessageDEchange> message(ContexteAutorisation contexte, UUID identifiant) {
        return Optional.ofNullable(messages.get(identifiant))
                .filter(ligne -> ligne.identite().etablissement().equals(contexte.etablissement()))
                .map(EchangesEnMemoire::message);
    }

    private static MessageDEchange message(LigneDeMessage ligne) {
        return MessageDEchange.reconstituer(ligne.identite(), ligne.adresse(), List.copyOf(ligne.versions()),
                ligne.pieces(), ligne.suppression());
    }

    @Override
    public void accuser(Accuse accuse) {
        accuses.putIfAbsent(new CleDAccuse(accuse.message(), accuse.compte(), accuse.lu()), accuse);
    }

    @Override
    public List<Accuse> accuses(ContexteAutorisation contexte, Set<UUID> fils) {
        return accuses.values().stream().filter(accuse -> fils.contains(accuse.fil()))
                .filter(accuse -> accuse.etablissement().equals(contexte.etablissement())).toList();
    }

    @Override
    public void reagir(GesteDeReaction geste) {
        gestes.add(geste);
    }

    @Override
    public List<ReactionPosee> reactions(ContexteAutorisation contexte, Set<UUID> fils) {
        Map<ReactionPosee, Boolean> enVigueur = new LinkedHashMap<>();
        gestes.stream().filter(geste -> fils.contains(geste.fil()))
                .filter(geste -> geste.etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparing(GesteDeReaction::le))
                .forEach(geste -> enVigueur.put(geste.reaction(), geste.posee()));
        return enVigueur.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
    }
}
