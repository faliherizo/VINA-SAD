package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Notifications de l'ordonnanceur au journal d'utilisation (Devis 16.13, US-474)")
class TraceDesNotificationsTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-25T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
    private final TraceDesNotifications trace = new TraceDesNotifications(journal, HORLOGE);

    private static EnvoiDeNotification envoi(EnvoiDeNotification.Etat etat) {
        return new EnvoiDeNotification(new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a",
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "cle-" + etat, MAINTENANT), etat, 1, MAINTENANT);
    }

    @Test
    @DisplayName("un envoi consigné comme livré est une transmission au journal; en attente ou abandonné, non")
    void boite() {
        NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();
        BoiteDEnvoi tracee = trace.autourDe(boite);

        assertThat(tracee.deposer(List.of(envoi(EnvoiDeNotification.Etat.EN_ATTENTE)))).isOne();
        assertThat(tracee.dus(MAINTENANT, 5)).hasSize(1);
        for (EnvoiDeNotification.Etat etat : EnvoiDeNotification.Etat.values()) {
            tracee.consigner(new EnvoiDeNotification.Consignation(envoi(etat), null, null));
        }

        assertThat(journal.contenu).singleElement().satisfies(entree -> {
            assertThat(entree.acte()).isEqualTo(ActeJournalise.TRANSMETTRE_UNE_NOTIFICATION);
            assertThat(entree.auteur()).isEqualTo("ordonnanceur");
            assertThat(entree.precision()).isEqualTo("Canal MOBILE");
            assertThat(entree.etablissement()).isEqualTo(ICI);
        });
    }

    @Test
    @DisplayName("un rappel remis est une transmission sur l'usager; non remis, non; un journal en panne ne défait rien")
    void passerelle() {
        IdentifiantUsager usager = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
        CanalCommunication canal = CanalCommunication.values()[0];
        EnvoiNotification rappel = new EnvoiNotification(UUID.randomUUID(), usager, ICI, canal,
                "louise@exemple.invalid", "Rappel", false, MAINTENANT, false, UUID.randomUUID());
        Deque<PasserelleDEnvoi.ResultatEnvoi> resultats = new ArrayDeque<>(List.of(
                PasserelleDEnvoi.ResultatEnvoi.aboutit(), new PasserelleDEnvoi.ResultatEnvoi(false, "boîte pleine"),
                PasserelleDEnvoi.ResultatEnvoi.aboutit()));
        PasserelleDEnvoi tracee = trace.autourDe(new PasserelleDEnvoi() {
            @Override
            public CanalCommunication canal() {
                return canal;
            }

            @Override
            public ResultatEnvoi envoyer(EnvoiNotification envoi) {
                return resultats.pop();
            }

            @Override
            public boolean estDisponible() {
                return true;
            }
        });

        assertThat(tracee.envoyer(rappel).remis()).isTrue();
        assertThat(tracee.envoyer(rappel).remis()).isFalse();
        DepotJournal indisponible = (DepotJournal) Proxy.newProxyInstance(DepotJournal.class.getClassLoader(),
                new Class<?>[] {DepotJournal.class}, (objet, methode, arguments) -> {
                    throw new IllegalStateException("journal indisponible");
                });
        TraceDesNotifications enPanne = new TraceDesNotifications(indisponible, HORLOGE);
        assertThat(enPanne.autourDe(tracee).envoyer(rappel).remis()).isTrue();

        assertThat(journal.contenu).hasSize(2).allSatisfy(entree -> {
            assertThat(entree.usagerConcerne()).isEqualTo(usager);
            assertThat(entree.precision()).doesNotContain("louise");
        });
        assertThat(tracee.estDisponible()).isTrue();
        assertThat(tracee.canal()).isEqualTo(canal);
    }
}
