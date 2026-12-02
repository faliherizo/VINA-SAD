package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges.Noms;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.DestinationDuMessage;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.ModificationDuMessage;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAcheminementDuMessage;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAppelDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueInviteDAppelDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueMessageDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueParticipantDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VuePieceDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueReactionDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Acheminement;
import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges.Accuse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.LectureDesEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Ce que les échanges montrent d'un fil, d'un message, d'un appel (ADR-0182) : la visibilité est déjà jugée. */
final class PresentationDesEchanges {

    private PresentationDesEchanges() {
    }

    /** Ce qui accompagne les messages d'un fil : accusés et réactions, pour un lecteur. */
    record Entourage(String lecteur, Collection<Accuse> accuses, Collection<ReactionPosee> reactions, Noms noms) {
    }

    /** Le nom d'un fil pour ce lecteur : celui du groupe, ou l'autre personne d'un fil à deux. */
    static String nomDuFil(Fil fil, String lecteur, Noms noms) {
        return fil.nom().orElseGet(() -> fil.participations().stream().map(Participation::compte)
                .filter(compte -> !compte.equals(lecteur)).findFirst().map(noms::de).orElse(""));
    }

    /** Les personnes du fil : une ligne par compte, sa dernière participation, active ou non. */
    static List<VueParticipantDEchange> participants(Fil fil, Instant maintenant, Noms noms) {
        Map<String, Participation> dernieres = new LinkedHashMap<>();
        fil.participations().forEach(participation -> dernieres.put(participation.compte(), participation));
        return dernieres.values().stream().map(participation -> new VueParticipantDEchange(participation.compte(),
                noms.de(participation.compte()), participation.role().name(),
                participation.estPartenaire() ? noms.partenaireDe(participation.compte()) : null,
                participation.estActiveA(maintenant))).toList();
    }

    static VueMessageDEchange message(Fil fil, MessageDEchange message, Entourage entourage) {
        boolean supprime = message.estSupprime();
        Suppression suppression = message.suppression().orElse(null);
        ModificationDuMessage modification = new ModificationDuMessage(message.estModifie() && !supprime,
                message.modifieLe().orElse(null), message.versions().size(), supprime,
                suppression == null ? null : suppression.par(),
                suppression == null ? null : entourage.noms().de(suppression.par()),
                suppression == null ? null : suppression.le());
        String prive = message.adresse().priveA().orElse(null);
        DestinationDuMessage destination = new DestinationDuMessage(prive, entourage.noms().de(prive),
                message.adresse().repondA().map(UUID::toString).orElse(null));
        return new VueMessageDEchange(message.identifiant().toString(), fil.identifiant().toString(), message.auteur(),
                entourage.noms().de(message.auteur()), supprime ? null : message.texte(), message.envoyeLe(),
                modification, destination, supprime ? List.of() : pieces(message),
                supprime ? List.of() : reactions(message, entourage), acheminement(fil, message, entourage));
    }

    private static List<VuePieceDEchange> pieces(MessageDEchange message) {
        return message.pieces().stream().map(piece -> new VuePieceDEchange(piece.identifiant().toString(), piece.nom(),
                piece.format().typeDuContenu(), piece.taille(), piece.analyse().name())).toList();
    }

    private static List<VueReactionDEchange> reactions(MessageDEchange message, Entourage entourage) {
        return LectureDesEchanges.compterReactions(message.identifiant(), entourage.reactions(), entourage.lecteur())
                .stream().map(compte -> new VueReactionDEchange(compte.reaction().code(), compte.nombre(), compte.parMoi()))
                .toList();
    }

    /** L'acheminement n'est servi qu'à l'auteur : les autres n'ont pas à savoir qui a lu quoi. */
    private static VueAcheminementDuMessage acheminement(Fil fil, MessageDEchange message, Entourage entourage) {
        if (!message.auteur().equals(entourage.lecteur())) {
            return null;
        }
        Acheminement acheminement = LectureDesEchanges.acheminement(fil, message,
                comptes(entourage.accuses(), message.identifiant(), false),
                comptes(entourage.accuses(), message.identifiant(), true));
        return new VueAcheminementDuMessage(acheminement.destinataires(), acheminement.recus(), acheminement.lus());
    }

    private static Set<String> comptes(Collection<Accuse> accuses, UUID message, boolean lus) {
        return accuses.stream().filter(accuse -> accuse.message().equals(message) && (!lus || accuse.lu()))
                .map(Accuse::compte).collect(Collectors.toSet());
    }

    /** Les messages que ce compte a lus. */
    static Set<UUID> lusPar(Collection<Accuse> accuses, String compte) {
        return accuses.stream().filter(accuse -> accuse.lu() && accuse.compte().equals(compte))
                .map(Accuse::message).collect(Collectors.toSet());
    }

    /** Les messages dont ce compte a un accusé, reçu ou lu. */
    static Set<UUID> accusesPar(Collection<Accuse> accuses, String compte) {
        return accuses.stream().filter(accuse -> accuse.compte().equals(compte))
                .map(Accuse::message).collect(Collectors.toSet());
    }

    static VueAppelDeFil appel(AppelDeFil appel, String lecteur, Instant maintenant, Noms noms) {
        return new VueAppelDeFil(appel.identifiant().toString(), appel.fil().toString(), appel.lancement().lancePar(),
                noms.de(appel.lancement().lancePar()), appel.lancement().avecVideo(), appel.etat().name(),
                appel.lancement().lanceLe(), appel.debuteLe().orElse(null), appel.termineLe().orElse(null),
                appel.presents(), appel.invite(lecteur).map(invite -> invite.etat().name()).orElse(null),
                appel.sonnePour(lecteur, maintenant), appel.invites().stream().map(invite -> new VueInviteDAppelDeFil(
                        invite.compte(), noms.de(invite.compte()), invite.etat().name())).toList());
    }
}
