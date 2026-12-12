package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.Conversation;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.communication.Message.RoleAuteur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du compte de non-lus de la messagerie (US-633), joué sur chaque SGBD : un fil ne compte pour un lecteur que
 * les messages non lus de <strong>l'autre côté</strong> — pour l'équipe, ceux de l'usager et de son proche; pour eux,
 * ceux de l'équipe. Le message d'une collègue n'est jamais « à lire » pour l'équipe : son drapeau dit que l'usager l'a
 * lu.
 */
public interface ContratDesMessagesDeLAutreCote extends BaseDuContratJpa {

    DepotCommunication depotDeLaMessagerie();

    private DepotCommunication depot() {
        return sousLaPortee(DepotCommunication.class, depotDeLaMessagerie());
    }

    private static ContexteAutorisation lecteur(String qui, IdentifiantEtablissement etablissement, Role role) {
        return new ContexteAutorisation(qui, etablissement, Set.of(), EnumSet.of(role));
    }

    private Message ecrit(IdentifiantUsager usager, IdentifiantEtablissement etablissement, String auteur,
                          RoleAuteur titre, int minutes) {
        Message message = new Message(UUID.randomUUID(), usager, etablissement, auteur, titre, "Bonjour " + minutes,
                Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(minutes * 60L), null);
        depot().enregistrerMessage(message);
        return message;
    }

    private int nonLusPour(ContexteAutorisation lecteur) {
        return depot().conversations(lecteur, lecteur.identifiantUtilisateur(), PorteeDeLecture.toutLEtablissement(), 50)
                .stream().mapToInt(Conversation::messagesNonLus).sum();
    }

    @Test
    @DisplayName("l'équipe ne compte que l'usager et son proche; l'usager ne compte que l'équipe")
    default void seulLAutreCoteSeCompte() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ecrit(usager, ici, usager.toString(), RoleAuteur.USAGER, 0);
        ecrit(usager, ici, "proche.1", RoleAuteur.PROCHE_AIDANT, 1);
        ecrit(usager, ici, "inf.cote", RoleAuteur.INTERVENANT, 2);
        ecrit(usager, ici, "inf.tremblay", RoleAuteur.INTERVENANT, 3);

        assertThat(nonLusPour(lecteur("inf.tremblay", ici, Role.ROLE_TS_INTERVENANT)))
                .as("le message de la collègue n'est pas à lire pour l'équipe").isEqualTo(2);
        assertThat(nonLusPour(lecteur(usager.toString(), ici, Role.ROLE_TS_USAGER)))
                .as("l'usager lit les deux messages de l'équipe, ni le sien ni celui du proche").isEqualTo(2);
        assertThat(nonLusPour(lecteur("proche.1", ici, Role.ROLE_TS_PROCHE))).isEqualTo(2);
    }

    @Test
    @DisplayName("un message lu de l'autre côté ne se compte plus, et rien ne franchit l'établissement")
    default void luEtCloisonne() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        Message message = ecrit(usager, ici, usager.toString(), RoleAuteur.USAGER, 0);
        ContexteAutorisation infirmiere = lecteur("inf.tremblay", ici, Role.ROLE_TS_INTERVENANT);
        assertThat(nonLusPour(infirmiere)).isEqualTo(1);

        depot().enregistrerMessage(message.marquerLu(Instant.now().truncatedTo(ChronoUnit.MICROS)));

        assertThat(nonLusPour(infirmiere)).isZero();
        assertThat(nonLusPour(lecteur("inf.ailleurs", etablissementNeuf(), Role.ROLE_TS_INTERVENANT))).isZero();
    }
}
