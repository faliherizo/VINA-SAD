package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Messagerie sécurisée entre l'équipe clinique, l'usager et ses proches (section 10.6 de l'avis).
 *
 * <p>Interne à la plateforme (décision AD-20) : aucun message ne part par un canal externe. L'accès
 * d'un tiers est régi par le <strong>même mécanisme de consentement</strong> que le reste du dossier,
 * plutôt que par une règle propre à la messagerie — une règle d'accès dupliquée finit toujours par
 * diverger de l'originale.
 *
 * <p><strong>Portée</strong> (FONC-T01). Tout fil est rattaché à un usager : c'est une donnée de son
 * dossier, et il se lit sous le titre qui ouvre le dossier. À portée d'équipe, le fil d'un usager
 * qu'aucune équipe active de la personne ne suit ne s'ouvre pas. Écrire au dossier d'autrui est un
 * acte de soin, décidé par {@code communication.messages.ecrire-au-dossier} et porté de même;
 * l'usager et le proche consenti écrivent à leur propre titre.
 */
public class EchangerDesMessages {

    private final DepotCommunication depotCommunication;
    private final DepotEpisodesSuivi depotEpisodes;
    private final PorteeDuDossier portee;
    private final Clock horloge;
    private final MessagerieAvecLUsager avecLUsager;
    private final NomsDesAuteurs nomsDesAuteurs;

    /** Ce que le cas lit, regroupé pour que le constructeur reste lisible. */
    public record Sources(DepotCommunication communication, DepotEpisodesSuivi episodes,
                          NomsDesAuteurs nomsDesAuteurs) {
    }

    public EchangerDesMessages(Sources sources, PorteeDuDossier portee, Clock horloge,
                               MessagerieAvecLUsager avecLUsager) {
        this.depotCommunication = sources.communication();
        this.depotEpisodes = sources.episodes();
        this.nomsDesAuteurs = sources.nomsDesAuteurs();
        this.portee = portee;
        this.horloge = horloge;
        this.avecLUsager = avecLUsager;
    }

    /** {@code auteur} reste l'identifiant, qui sert à reconnaître ses propres messages; {@code nomAuteur} se lit. */
    public record VueMessage(String identifiant, String auteur, String nomAuteur, String roleAuteur,
                             String libelleRoleAuteur, String contenu, Instant envoyeA, boolean lu) {
    }

    @Journalise(ActeJournalise.ENVOYER_UN_MESSAGE)
    public UUID envoyer(ContexteAutorisation contexte, IdentifiantUsager usager, String contenu) {
        avecLUsager.exigerPour(contexte);
        Instant maintenant = horloge.instant();

        // Écrire, non consulter : un pilote clinique lit ce fil pour mesurer la charge de son
        // service, il n'a pas de relation clinique avec l'usager. La règle vivait jusqu'ici dans
        // l'écran, qui masquait la zone de rédaction — c'est-à-dire nulle part.
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.ECRIRE_UN_MESSAGE);

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.communication.aucun-suivi-ouvert-messagerie-rattachee-episode",
                        "Aucun suivi ouvert : la messagerie est rattachée à un épisode."));

        Message message = Message.envoyer(usager, episode.etablissement(),
                contexte.identifiantUtilisateur(), roleDe(contexte), contenu, maintenant);

        depotCommunication.enregistrerMessage(message);
        return message.identifiant();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_MESSAGES)
    public Page<VueMessage> fil(ContexteAutorisation contexte, IdentifiantUsager usager,
                                Pagination pagination) {
        avecLUsager.exigerPour(contexte);
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);

        Page<Message> page = depotCommunication.fil(contexte, usager, pagination);
        Set<String> auteurs = page.elements().stream().map(Message::auteur).collect(Collectors.toSet());
        Map<String, String> noms = auteurs.isEmpty() ? Map.of() : nomsDesAuteurs.nommer(contexte, auteurs);
        return page.transformer(message -> versVue(message, noms));
    }

    /**
     * La vue du message que cette personne vient d'envoyer, pour l'annoncer au fil ouvert (US-633).
     *
     * <p>Écrire n'est pas consulter : un rôle peut écrire au dossier sans en lire le fil (portée des actes de soin). Relire
     * le fil avec ses droits refusait donc l'envoi qu'on venait d'accepter, et l'aurait consigné comme une consultation.
     * Seul son propre message lui est rendu; celui d'un autre reste à lire par {@link #fil}.
     *
     * @return la vue; vide si le message est introuvable ou n'est pas de cette personne
     */
    public Optional<VueMessage> vueDuMessageEnvoye(ContexteAutorisation contexte, UUID identifiantMessage) {
        return depotCommunication.message(contexte, identifiantMessage)
                .filter(message -> message.auteur().equals(contexte.identifiantUtilisateur()))
                .map(message -> versVue(message, nomsDesAuteurs.nommer(contexte, Set.of(message.auteur()))));
    }

    /** Une lecture consignée : le fil où elle a eu lieu, et l'auteur à qui elle sert d'accusé (US-633). */
    public record LectureConsignee(IdentifiantUsager usager, String auteur) {
    }

    /**
     * Consigne la lecture d'un message, si ce lecteur est de l'autre côté du fil.
     *
     * <p>L'auteur, une collègue de l'équipe ou le proche de l'usager ne lèvent pas le drapeau : il dit que l'autre côté
     * a lu (US-633). Leur lecture est sans effet, et non un refus — l'écran qui affiche le fil n'a pas à trier.
     *
     * @return la lecture consignée; vide quand le message était déjà lu ou que ce lecteur ne compte pas
     */
    public Optional<LectureConsignee> marquerLu(ContexteAutorisation contexte, UUID identifiantMessage) {
        avecLUsager.exigerPour(contexte);
        Message message = depotCommunication.message(contexte, identifiantMessage)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.communication.message-introuvable",
                        "Message introuvable."));

        portee.exigerLAcces(contexte, message.usager(), AccesAuDossier.Action.CONSULTER);

        if (message.estLu() || !message.seLitDuCoteDe(roleDe(contexte))) {
            return Optional.empty();
        }
        depotCommunication.enregistrerMessage(message.marquerLu(horloge.instant()));
        return Optional.of(new LectureConsignee(message.usager(), message.auteur()));
    }

    /** Le rôle de l'auteur est déduit du contexte, jamais reçu du client. */
    private Message.RoleAuteur roleDe(ContexteAutorisation contexte) {
        return Message.RoleAuteur.de(contexte);
    }

    private static VueMessage versVue(Message message, Map<String, String> noms) {
        return new VueMessage(message.identifiant().toString(), message.auteur(),
                NomsDesAuteurs.nomOuIdentifiant(noms, message.auteur()), message.roleAuteur().name(), message.roleAuteur().libelle(), message.contenu(),
                message.envoyeA(), message.estLu());
    }
}
