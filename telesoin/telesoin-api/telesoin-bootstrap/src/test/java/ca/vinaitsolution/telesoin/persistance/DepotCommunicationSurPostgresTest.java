package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.Conversation;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.communication.Message.RoleAuteur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("Messagerie et envois sur PostgreSQL")
class DepotCommunicationSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotCommunication depot;
    @Autowired
    private DepotEpisodesSuivi episodes;

    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;
    private final IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = contexteDe(etablissement);
    }

    private static ContexteAutorisation contexteDe(IdentifiantEtablissement e) {
        return new ContexteAutorisation("inf.essai", e, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private Message message(IdentifiantUsager pour, String auteur, int minutes, Instant luA) {
        // L'usager écrit en usager : le compte de l'équipe ne retient que l'autre côté du fil (US-633).
        RoleAuteur titre = auteur.startsWith("louise") ? RoleAuteur.USAGER : RoleAuteur.INTERVENANT;
        return new Message(UUID.randomUUID(), pour, etablissement, auteur, titre,
                "Bonjour " + minutes, t0.plus(Duration.ofMinutes(minutes)), luA);
    }

    @Test
    @DisplayName("un message se relit à l'identique et sa lecture se met à jour")
    void allerRetourEtLecture() {
        Message envoye = message(usager, "inf.tremblay", 0, null);
        depot.enregistrerMessage(envoye);
        Instant lu = t0.plus(Duration.ofMinutes(5));
        depot.enregistrerMessage(new Message(envoye.identifiant(), usager, etablissement,
                "inf.tremblay", RoleAuteur.INTERVENANT, envoye.contenu(), envoye.envoyeA(), lu));

        Message relu = depot.message(contexte, envoye.identifiant()).orElseThrow();
        assertThat(relu.contenu()).isEqualTo("Bonjour 0");
        assertThat(relu.roleAuteur()).isEqualTo(RoleAuteur.INTERVENANT);
        assertThat(relu.envoyeA()).isEqualTo(envoye.envoyeA());
        assertThat(relu.luA()).isEqualTo(lu);
    }

    @Test
    @DisplayName("un autre établissement ne lit ni le message ni le fil")
    void cloisonnement() {
        Message envoye = message(usager, "inf.tremblay", 0, null);
        depot.enregistrerMessage(envoye);
        ContexteAutorisation autre = contexteDe(nouvelEtablissement());

        assertThat(depot.message(autre, envoye.identifiant())).isEmpty();
        assertThat(depot.fil(autre, usager, new Pagination(0, 10)).elements()).isEmpty();
        assertThat(depot.messagesNonLus(autre, usager)).isEmpty();
    }

    @Test
    @DisplayName("le fil est paginé du plus récent au plus ancien, avec le total")
    void filPagine() {
        for (int i = 0; i < 3; i++) {
            depot.enregistrerMessage(message(usager, "inf.tremblay", i, null));
        }

        var premiere = depot.fil(contexte, usager, new Pagination(0, 2));

        assertThat(premiere.total()).isEqualTo(3);
        assertThat(premiere.elements()).extracting(Message::contenu)
                .containsExactly("Bonjour 2", "Bonjour 1");
    }

    @Test
    @DisplayName("seuls les messages sans date de lecture sont non lus")
    void nonLus() {
        depot.enregistrerMessage(message(usager, "inf.tremblay", 0, t0.plusSeconds(60)));
        depot.enregistrerMessage(message(usager, "inf.tremblay", 1, null));

        assertThat(depot.messagesNonLus(contexte, usager)).extracting(Message::contenu)
                .containsExactly("Bonjour 1");
    }

    @Test
    @DisplayName("les conversations comptent les non-lus des autres et montrent le dernier message")
    void conversations() {
        IdentifiantUsager autreUsager = new IdentifiantUsager(UUID.randomUUID());
        depot.enregistrerMessage(message(usager, "louise.tremblay", 0, null));
        depot.enregistrerMessage(message(usager, "inf.tremblay", 1, null));
        depot.enregistrerMessage(message(autreUsager, "inf.tremblay", 10, null));

        var fils = depot.conversations(contexte, "inf.tremblay", PorteeDeLecture.toutLEtablissement(), 50);

        // Le fil le plus récemment actif vient en premier.
        assertThat(fils).extracting(Conversation::usager).containsExactly(autreUsager, usager);
        Conversation conversation = fils.get(1);
        // Le message de l'intervenant lui-même ne compte pas comme non lu pour lui.
        assertThat(conversation.messagesNonLus()).isEqualTo(1);
        assertThat(conversation.dernierAuteur()).isEqualTo("inf.tremblay");
        assertThat(conversation.apercu()).isEqualTo("Bonjour 1");
        assertThat(depot.conversations(contexte, "inf.tremblay", PorteeDeLecture.toutLEtablissement(), 1)).hasSize(1);
    }

    /** Un usager suivi par cette équipe — ou sans équipe responsable — dont le fil a un message. */
    private IdentifiantUsager filPour(IdentifiantEquipe equipe, int minutes) {
        IdentifiantUsager suivi = new IdentifiantUsager(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(suivi, etablissement, "MPOC-STD", 1, equipe),
                t0.minus(Duration.ofDays(5)), "pilote"));
        depot.enregistrerMessage(message(suivi, "louise.tremblay", minutes, null));
        return suivi;
    }

    @Test
    @DisplayName("FONC-T01 — les conversations ne retiennent, dans la requête, que les usagers de ses équipes")
    void conversationsALaPorteeDEquipe() {
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantUsager deLEst = filPour(est, 0);
        IdentifiantUsager deLOuest = filPour(ouest, 5);
        IdentifiantUsager sansEquipe = filPour(null, 10);
        IdentifiantUsager clos = filPour(est, 15);
        EpisodeSuivi episodeClos = episodes.episodeOuvertDe(contexte, clos).orElseThrow();
        episodeClos.clore(EtatSuivi.TERMINE_COMME_PREVU, "Fin du suivi", "pilote", t0);
        episodes.enregistrer(episodeClos);

        assertThat(depot.conversations(contexte, "inf.tremblay", PorteeDeLecture.equipes(Set.of(est)), 50))
                .extracting(Conversation::usager).containsExactly(deLEst);
        // La limite s'applique après la portée : les fils plus récents d'autres équipes ne l'épuisent pas.
        assertThat(depot.conversations(contexte, "inf.tremblay", PorteeDeLecture.equipes(Set.of(est)), 1))
                .extracting(Conversation::usager).containsExactly(deLEst);
        assertThat(depot.conversations(contexte, "inf.tremblay", PorteeDeLecture.equipes(Set.of()), 50)).isEmpty();
        assertThat(depot.conversations(contexte, "inf.tremblay", PorteeDeLecture.toutLEtablissement(), 50))
                .extracting(Conversation::usager).containsExactly(clos, sansEquipe, deLOuest, deLEst);
    }

    @Test
    @DisplayName("seules les occurrences rappelées avec succès depuis la date donnée sont rendues")
    void occurrencesRappelees() {
        UUID remise = UUID.randomUUID();
        UUID echouee = UUID.randomUUID();
        UUID ancienne = UUID.randomUUID();
        depot.consignerEnvoi(envoi(remise, t0, true));
        depot.consignerEnvoi(envoi(echouee, t0, false));
        depot.consignerEnvoi(envoi(ancienne, t0.minus(Duration.ofDays(2)), true));
        depot.consignerEnvoi(new EnvoiNotification(UUID.randomUUID(), usager, etablissement,
                CanalCommunication.COURRIEL, "louise@example.ca", "Message libre", false, t0, true));

        assertThat(depot.occurrencesDejaRappelees(usager, t0.minus(Duration.ofHours(1))))
                .containsExactly(remise);
    }

    private EnvoiNotification envoi(UUID occurrence, Instant emisA, boolean remis) {
        return new EnvoiNotification(UUID.randomUUID(), usager, etablissement,
                CanalCommunication.COURRIEL, "louise@example.ca", "Une mesure est attendue", false,
                emisA, remis, occurrence);
    }
}
