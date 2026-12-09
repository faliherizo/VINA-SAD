package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.communication.Conversation;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ma messagerie : les fils que je peux lire, et ce qui m'y attend.
 *
 * <p>Elle répond à une question que la plateforme ne savait pas poser : <strong>ai-je des messages
 * à lire ?</strong> Jusqu'ici, un fil ne se découvrait qu'en ouvrant le dossier de la personne
 * concernée. Une infirmière qui n'ouvrait pas ce dossier ce jour-là ne voyait rien ; l'usager, lui,
 * concluait qu'on ne lui répondait pas — et cessait d'écrire.
 *
 * <p>Le <strong>filtrage par titre</strong> est fait ici, jamais en base : l'usager ne voit que son
 * fil, le proche aidant ceux que le consentement lui ouvre, l'intervenante ceux de son
 * établissement. Faire porter cette règle à une requête SQL la rendrait invisible à la relecture, et
 * impossible à éprouver sans base de données.
 *
 * <p><strong>Portée</strong> (FONC-T01) — seule part du filtrage confiée à la requête. Tout fil est
 * rattaché à un usager; un professionnel le lit au titre de la consultation du dossier. Tenue d'un
 * rôle limité à l'équipe, cette consultation ne porte que sur les usagers suivis par ses équipes
 * actives, et la liste est bornée en base avant la limite : filtrée après, elle tairait des fils
 * que la personne peut ouvrir, et ses compteurs de non-lus mentiraient d'autant.
 */
public class ConsulterMaMessagerie {

    private static final int CONVERSATIONS_MAXIMUM = 50;

    private final DepotCommunication depotCommunication;
    private final DepotConsentements depotConsentements;
    private final DepotUsagers depotUsagers;
    private final NomsDesAuteurs nomsDesAuteurs;
    private final PorteeDesEquipes portee;
    private final Clock horloge;
    private final MessagerieAvecLUsager avecLUsager;

    /** Les dépôts lus, regroupés pour que le constructeur reste lisible. */
    public record Sources(DepotCommunication communication, DepotConsentements consentements,
                          DepotUsagers usagers, NomsDesAuteurs nomsDesAuteurs) {
    }

    public ConsulterMaMessagerie(Sources sources, PorteeDesEquipes portee, Clock horloge,
                                 MessagerieAvecLUsager avecLUsager) {
        this.depotCommunication = sources.communication();
        this.depotConsentements = sources.consentements();
        this.depotUsagers = sources.usagers();
        this.nomsDesAuteurs = sources.nomsDesAuteurs();
        this.portee = portee;
        this.horloge = horloge;
        this.avecLUsager = avecLUsager;
    }

    /** {@code dernierAuteur} est l'identifiant de l'auteur; {@code nomDernierAuteur}, ce qui s'en lit. */
    public record VueConversation(String usager, String nomAffichage, int messagesNonLus,
                                  Instant dernierMessageA, String dernierAuteur, String nomDernierAuteur,
                                  String apercu) {
    }

    /** Ce que porte l'indicateur de l'en-tête : un compte, et de quoi savoir où aller. */
    public record Resume(int messagesNonLus, int conversationsAvecDuNonLu,
                         List<VueConversation> conversations) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_MESSAGES)
    public Resume executer(ContexteAutorisation contexte) {
        // Le magasinier, l'administration des comptes et l'extraction n'ont pas de correspondance :
        // leur ouvrir une messagerie vide poserait la question de savoir pourquoi elle l'est.
        if (!contexte.possedePermission("communication.messages.echanger", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_USAGER, Role.ROLE_TS_PROCHE, Role.ROLE_TS_MILIEU_VIE)) {
            throw new AccesRefuse("refus.application.communication.aucune-messagerie-rattachee-profil",
                    "Aucune messagerie n'est rattachée à ce profil.");
        }
        avecLUsager.exigerPour(contexte);

        List<Conversation> conversations =
                depotCommunication.conversations(contexte, contexte.identifiantUtilisateur(),
                        portee.de(contexte, "dossier-sante.dossier.consulter"), CONVERSATIONS_MAXIMUM);

        List<Conversation> lisibles = conversations.stream()
                .filter(conversation -> peutLire(contexte, conversation.usager()))
                .toList();

        Map<IdentifiantUsager, String> noms = nommer(contexte, lisibles);
        Map<String, String> auteurs = nommerLesAuteurs(contexte, lisibles);

        List<VueConversation> vues = lisibles.stream()
                .map(conversation -> new VueConversation(
                        conversation.usager().toString(),
                        noms.getOrDefault(conversation.usager(), "Personne suivie"),
                        conversation.messagesNonLus(),
                        conversation.dernierMessageA(),
                        conversation.dernierAuteur(),
                        NomsDesAuteurs.nomOuIdentifiant(auteurs, conversation.dernierAuteur()),
                        conversation.apercu()))
                .toList();

        return new Resume(
                vues.stream().mapToInt(VueConversation::messagesNonLus).sum(),
                (int) vues.stream().filter(vue -> vue.messagesNonLus() > 0).count(),
                vues);
    }

    /**
     * Ai-je un titre pour lire ce fil ?
     *
     * <p>Le pilotage clinique y figure : il lit les fils pour mesurer la charge de son service, ce
     * que la plateforme lui accorde déjà sur le dossier. Il n'y écrit pas, et l'écran ne lui offre
     * pas de rédiger — le serveur le refuserait de toute façon.
     *
     * <p>Le professionnel est qualifié par la permission qui ouvre le dossier, comme au fil lui-même;
     * à portée d'équipe, la requête n'a rendu que les fils de ses équipes.
     */
    private boolean peutLire(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (contexte.possede(Role.ROLE_TS_USAGER)) {
            return contexte.identifiantUtilisateur().equals(usager.toString());
        }
        if (contexte.possedePermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE)) {
            return true;
        }
        Instant maintenant = horloge.instant();
        return depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()).stream()
                .filter(consentement -> consentement.usager().equals(usager))
                .filter(consentement -> consentement.etablissement().equals(contexte.etablissement()))
                .anyMatch(consentement -> consentement.autoriseLaConsultationA(maintenant));
    }

    /**
     * Nomme les fils en une seule interrogation du registre.
     *
     * <p>Une messagerie qui affiche « 11111111-1111-… » n'est pas une messagerie. Et un nom lu par
     * ligne produirait cinquante allers-retours pour afficher un écran.
     */
    private Map<IdentifiantUsager, String> nommer(ContexteAutorisation contexte,
                                                  List<Conversation> conversations) {
        Set<IdentifiantUsager> identifiants = conversations.stream()
                .map(Conversation::usager)
                .collect(Collectors.toSet());
        if (identifiants.isEmpty()) {
            return Map.of();
        }
        return depotUsagers.parIdentifiants(contexte, identifiants).stream()
                .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage,
                        (un, autre) -> un));
    }

    /** Les derniers auteurs, nommés en une fois comme les fils. */
    private Map<String, String> nommerLesAuteurs(ContexteAutorisation contexte,
                                                 List<Conversation> conversations) {
        Set<String> auteurs = conversations.stream()
                .map(Conversation::dernierAuteur)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return auteurs.isEmpty() ? Map.of() : nomsDesAuteurs.nommer(contexte, auteurs);
    }
}
