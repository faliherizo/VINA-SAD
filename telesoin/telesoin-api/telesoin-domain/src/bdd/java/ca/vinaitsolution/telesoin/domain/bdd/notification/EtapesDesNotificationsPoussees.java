package ca.vinaitsolution.telesoin.domain.bdd.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.TentativeDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Étapes des notifications poussées de la planification (critères 6.5 et 6.7, US-446, ADR-0095). */
public class EtapesDesNotificationsPoussees {

    private static final Instant MAINTENANT = Instant.parse("2026-11-24T14:00:00Z");

    private PolitiqueDeReprise reprise;
    private NotificationPoussee notification;
    private EnvoiDeNotification envoi;
    private final List<TentativeDeLivraison> journal = new ArrayList<>();
    private final List<Long> delais = new ArrayList<>();

    private NotificationPoussee composer(String destinataire) {
        return new NotificationPoussee(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(), destinataire,
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "TOURNEE_MODIFIEE:avis:1:" + destinataire,
                MAINTENANT);
    }

    @Etantdonné("une reprise après {int} secondes, plafonnée à {int} minutes, en {int} tentatives au plus")
    public void reprise(int secondes, int minutes, int tentatives) {
        reprise = new PolitiqueDeReprise(Duration.ofSeconds(secondes), Duration.ofMinutes(minutes), tentatives);
    }

    @Quand("la notification « tournée modifiée » est composée pour {string}")
    public void composee(String destinataire) {
        notification = composer(destinataire);
    }

    @Alors("son titre est {string}")
    public void titre(String titre) {
        assertThat(notification.titre()).isEqualTo(titre);
    }

    @Alors("son corps est {string}")
    public void corps(String corps) {
        assertThat(notification.corps()).isEqualTo(corps);
    }

    @Alors("elle ouvre l'écran {string}")
    public void lien(String lien) {
        assertThat(notification.lien()).isEqualTo(lien);
    }

    @Alors("elle ne contient aucun chiffre")
    public void aucunChiffre() {
        assertThat(notification.titre() + notification.corps() + notification.lien()).doesNotContainPattern("\\d");
    }

    @Etantdonné("une notification déposée dans la boîte d'envoi")
    public void deposee() {
        envoi = EnvoiDeNotification.deposer(composer("inf.a"));
    }

    @Quand("le canal répond {string}")
    public void repond(String reponse) {
        repondPlusieursFois(reponse, 1);
    }

    @Quand("le canal répond {string} {int} fois")
    public void repondPlusieursFois(String reponse, int fois) {
        Instant instant = MAINTENANT;
        for (int rang = 0; rang < fois; rang++) {
            EnvoiDeNotification.Consignation consignation = envoi.consigner(resultat(reponse), instant, reprise);
            envoi = consignation.envoi();
            journal.add(consignation.tentative());
            delais.add(Duration.between(instant, envoi.prochaineTentative()).toSeconds());
            instant = envoi.prochaineTentative();
        }
    }

    private static ResultatDeLivraison resultat(String reponse) {
        return switch (reponse) {
            case "livrée" -> new ResultatDeLivraison.Livree("accepté");
            case "échec temporaire" -> new ResultatDeLivraison.EchecTemporaire("statut 429");
            default -> new ResultatDeLivraison.EchecDefinitif("DeviceNotRegistered");
        };
    }

    @Alors("l'envoi est {string}")
    public void etat(String etat) {
        assertThat(envoi.etat()).isEqualTo(EnvoiDeNotification.Etat.valueOf(etat));
    }

    @Alors("le journal des livraisons compte {int} tentative(s)")
    public void journal(int tentatives) {
        assertThat(journal).hasSize(tentatives).extracting(TentativeDeLivraison::numero)
                .isEqualTo(java.util.stream.IntStream.rangeClosed(1, tentatives).boxed().toList());
    }

    @Alors("les reprises ont été prévues après {int}, {int} et {int} secondes")
    public void delais(int premier, int second, int troisieme) {
        assertThat(delais).containsExactly((long) premier, (long) second, (long) troisieme);
    }
}
