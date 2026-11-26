package ca.vinaitsolution.telesoin.application.bdd.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.application.communication.TraceDesNotifications;
import ca.vinaitsolution.telesoin.application.notification.LivrerLesNotifications;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/** Étapes des transmissions de l'ordonnanceur au journal d'utilisation (Devis 16.13, US-474, CE-01 et CE-02). */
public class EtapesDesTransmissionsAuJournal {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-25T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();
    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();

    @Etantdonné("un avis à remettre dans l'application à {string}")
    public void avisDansLApplication(String destinataire) {
        deposer(destinataire, Canal.APPLICATION);
    }

    @Etantdonné("un avis à remettre sur mobile à {string}, canal absent de l'environnement")
    public void avisMobile(String destinataire) {
        deposer(destinataire, Canal.MOBILE);
    }

    @Quand("le relais livre ce qui est dû")
    public void livrer() {
        CanalDeNotification application = new CanalDeNotification() {
            @Override
            public Canal canal() {
                return Canal.APPLICATION;
            }

            @Override
            public ResultatDeLivraison livrer(NotificationPoussee notification) {
                return new ResultatDeLivraison.Livree("remise", List.of());
            }
        };
        new LivrerLesNotifications(new TraceDesNotifications(journal, HORLOGE).autourDe(boite), List.of(application),
                PolitiqueDeReprise.PAR_DEFAUT, HORLOGE).livrerCeQuiEstDu(10);
    }

    @Alors("le journal d'utilisation compte {int} transmission de l'ordonnanceur par le canal {string}")
    public void transmissions(int nombre, String canal) {
        assertThat(journal.contenu.stream().filter(entree -> entree.acte() == ActeJournalise.TRANSMETTRE_UNE_NOTIFICATION
                && "ordonnanceur".equals(entree.auteur()) && ("Canal " + canal).equals(entree.precision()))).hasSize(nombre);
    }

    private void deposer(String destinataire, Canal canal) {
        boite.deposer(List.of(new EnvoiDeNotification(new NotificationPoussee(UUID.randomUUID(), ICI, destinataire,
                SujetDeNotification.TOURNEE_MODIFIEE, canal, "essai:" + canal, MAINTENANT),
                EnvoiDeNotification.Etat.EN_ATTENTE, 0, MAINTENANT)));
    }
}
