package ca.vinaitsolution.telesoin.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Relire les reçus de la passerelle mobile et retirer les appareils inconnus (critère 6.5, ADR-0109), sur doubles. */
@DisplayName("Relire les reçus de la passerelle mobile (critère 6.5, ADR-0109)")
class RelireLesRecusTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant ACCEPTE = Instant.parse("2026-11-24T14:00:00Z");
    private static final String REMIS = "ExponentPushToken[remis]";
    private static final String DESINSTALLE = "ExponentPushToken[desinstalle]";
    private static final String REFUSE = "ExponentPushToken[refuse]";
    private static final String EN_RETARD = "ExponentPushToken[en-retard]";

    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();
    private final NotificationsEnMemoire.Jetons jetons = new NotificationsEnMemoire.Jetons();
    private final List<List<String>> demandes = new ArrayList<>();

    @BeforeEach
    void accepter() {
        for (String jeton : List.of(REMIS, DESINSTALLE, REFUSE, EN_RETARD)) {
            jetons.enregistrer(new JetonDAppareil(ICI, "inf.a", jeton, JetonDAppareil.Plateforme.IOS, ACCEPTE));
        }
        NotificationPoussee notification = new NotificationPoussee(new UUID(7, 1), ICI, "inf.a",
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "TOURNEE_MODIFIEE:essai:inf.a", ACCEPTE);
        boite.deposer(List.of(EnvoiDeNotification.deposer(notification)));
        boite.consigner(boite.tous().getFirst().consigner(new ResultatDeLivraison.Livree("4 acceptés", List.of(
                new RecuAttendu("t-remis", REMIS), new RecuAttendu("t-desinstalle", DESINSTALLE),
                new RecuAttendu("t-refuse", REFUSE), new RecuAttendu("t-en-retard", EN_RETARD))), ACCEPTE,
                PolitiqueDeReprise.PAR_DEFAUT));
    }

    private RelireLesRecus relire(Duration apres, PasserelleDesRecus passerelle) {
        return new RelireLesRecus(boite, passerelle, jetons, Clock.fixed(ACCEPTE.plus(apres), ZoneOffset.UTC));
    }

    private PasserelleDesRecus passerelle(Map<String, EtatDuRecu> etats) {
        return tickets -> {
            demandes.add(tickets);
            return Optional.of(etats);
        };
    }

    @Test
    @DisplayName("avant un quart d'heure, rien n'est demandé à la passerelle")
    void tropTot() {
        assertThat(relire(Duration.ofMinutes(14), passerelle(Map.of())).relire(100)).isZero();

        assertThat(demandes).isEmpty();
        assertThat(boite.releves).isEmpty();
    }

    @Test
    @DisplayName("remis, refusé, appareil inconnu consignés; le jeton inconnu retiré; le reçu pas prêt attend")
    void relecture() {
        int consignes = relire(Duration.ofMinutes(20), passerelle(Map.of("t-remis", new EtatDuRecu.Remis(),
                "t-desinstalle", new EtatDuRecu.Refuse("DeviceNotRegistered"),
                "t-refuse", new EtatDuRecu.Refuse("InvalidCredentials")))).relire(100);

        assertThat(consignes).isEqualTo(3);
        assertThat(demandes).singleElement().asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                .containsExactly("t-remis", "t-desinstalle", "t-refuse", "t-en-retard");
        assertThat(boite.releves).extracting(releve -> releve.recu().ticket(), ReleveDuRecu::issue).containsExactly(
                tuple("t-remis", ReleveDuRecu.Issue.RECU_REMIS),
                tuple("t-desinstalle", ReleveDuRecu.Issue.RECU_APPAREIL_PERIME),
                tuple("t-refuse", ReleveDuRecu.Issue.RECU_REFUSE));
        assertThat(jetons.deLUtilisateur(ICI, "inf.a")).extracting(JetonDAppareil::jeton)
                .containsExactly(REMIS, REFUSE, EN_RETARD);

        assertThat(relire(Duration.ofHours(25), passerelle(Map.of())).relire(100)).as("au-delà d'un jour")
                .isEqualTo(1);
        assertThat(boite.releves.getLast().issue()).isEqualTo(ReleveDuRecu.Issue.RECU_INDISPONIBLE);
        assertThat(relire(Duration.ofHours(26), passerelle(Map.of())).relire(100)).as("plus rien à relire").isZero();
    }

    @Test
    @DisplayName("une passerelle injoignable ne consigne rien : la relecture se reprend au passage suivant")
    void passerelleInjoignable() {
        assertThat(relire(Duration.ofHours(30), tickets -> Optional.empty()).relire(100)).isZero();

        assertThat(boite.releves).isEmpty();
        assertThat(boite.aRelire(ACCEPTE, 100)).hasSize(4);
        assertThat(relire(Duration.ofMinutes(20), passerelle(Map.of())).relire(2)).as("lot borné").isZero();
        assertThat(demandes).singleElement().asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                .hasSize(2);
    }
}
