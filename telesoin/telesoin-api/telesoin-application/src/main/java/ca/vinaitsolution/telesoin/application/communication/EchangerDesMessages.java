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
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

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

    public EchangerDesMessages(DepotCommunication depotCommunication, DepotEpisodesSuivi depotEpisodes,
                               PorteeDuDossier portee, Clock horloge, MessagerieAvecLUsager avecLUsager) {
        this.depotCommunication = depotCommunication;
        this.depotEpisodes = depotEpisodes;
        this.portee = portee;
        this.horloge = horloge;
        this.avecLUsager = avecLUsager;
    }

    public record VueMessage(String identifiant, String auteur, String roleAuteur,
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
                .orElseThrow(() -> new RessourceIntrouvable(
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

        return depotCommunication.fil(contexte, usager, pagination).transformer(this::versVue);
    }

    public void marquerLu(ContexteAutorisation contexte, UUID identifiantMessage) {
        avecLUsager.exigerPour(contexte);
        Message message = depotCommunication.message(contexte, identifiantMessage)
                .orElseThrow(() -> new RessourceIntrouvable("Message introuvable."));

        portee.exigerLAcces(contexte, message.usager(), AccesAuDossier.Action.CONSULTER);

        depotCommunication.enregistrerMessage(message.marquerLu(horloge.instant()));
    }

    /** Le rôle de l'auteur est déduit du contexte, jamais reçu du client. */
    private Message.RoleAuteur roleDe(ContexteAutorisation contexte) {
        if (contexte.possede(Role.ROLE_TS_USAGER)) {
            return Message.RoleAuteur.USAGER;
        }
        if (contexte.possede(Role.ROLE_TS_PROCHE)) {
            return Message.RoleAuteur.PROCHE_AIDANT;
        }
        if (contexte.possede(Role.ROLE_TS_MILIEU_VIE)) {
            return Message.RoleAuteur.PERSONNEL_MILIEU_VIE;
        }
        return Message.RoleAuteur.INTERVENANT;
    }

    private VueMessage versVue(Message message) {
        return new VueMessage(message.identifiant().toString(), message.auteur(),
                message.roleAuteur().name(), message.roleAuteur().libelle(), message.contenu(),
                message.envoyeA(), message.estLu());
    }
}
