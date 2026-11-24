package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link BoiteDEnvoi} et {@link NotificationsRecues} (ADR-0095), exécuté contre le double en
 * mémoire et contre PostgreSQL : idempotence du dépôt, envois dus dans l'ordre, consignation, lecture des livrées.
 */
public abstract class ContratDeLaBoiteDEnvoi {

    /* La base garde la microseconde : les instants du contrat n'en portent pas davantage. */
    private static final Instant T0 = Instant.now().truncatedTo(ChronoUnit.SECONDS).plusSeconds(3_600_000);

    protected abstract BoiteDEnvoi boite();

    protected abstract NotificationsRecues recues();

    /** Deux établissements distincts, connus de la plateforme. */
    protected abstract IdentifiantEtablissement ici();

    protected abstract IdentifiantEtablissement ailleurs();

    private String unique() {
        return UUID.randomUUID().toString();
    }

    private NotificationPoussee notification(IdentifiantEtablissement etablissement, String destinataire, String cle,
                                             Canal canal, Instant le) {
        return new NotificationPoussee(UUID.randomUUID(), etablissement, destinataire,
                SujetDeNotification.TOURNEE_MODIFIEE, canal, cle, le);
    }

    private List<UUID> dusDe(Instant maintenant, Set<UUID> parmi) {
        return boite().dus(maintenant, 10_000).stream().map(envoi -> envoi.notification().identifiant())
                .filter(parmi::contains).toList();
    }

    @Test
    @DisplayName("contrat : un dépôt répété (établissement, clé, canal) est ignoré; un autre canal ou établissement passe")
    void idempotence() {
        String cle = unique();
        String qui = unique();
        assertThat(boite().deposer(List.of(EnvoiDeNotification.deposer(notification(ici(), qui, cle, Canal.MOBILE,
                T0))))).isEqualTo(1);

        int ajoutes = boite().deposer(List.of(
                EnvoiDeNotification.deposer(notification(ici(), qui, cle, Canal.MOBILE, T0)),
                EnvoiDeNotification.deposer(notification(ici(), qui, cle, Canal.APPLICATION, T0)),
                EnvoiDeNotification.deposer(notification(ailleurs(), qui, cle, Canal.MOBILE, T0))));

        assertThat(ajoutes).isEqualTo(2);
    }

    @Test
    @DisplayName("contrat : sont dus les envois en attente échus, les plus anciens d'abord, dans la limite")
    void dus() {
        NotificationPoussee premier = notification(ici(), unique(), unique(), Canal.MOBILE, T0);
        NotificationPoussee second = notification(ailleurs(), unique(), unique(), Canal.MOBILE, T0.plusSeconds(1));
        NotificationPoussee futur = notification(ici(), unique(), unique(), Canal.MOBILE, T0.plusSeconds(60));
        boite().deposer(List.of(EnvoiDeNotification.deposer(second), EnvoiDeNotification.deposer(premier),
                EnvoiDeNotification.deposer(futur)));
        Set<UUID> miens = Set.of(premier.identifiant(), second.identifiant(), futur.identifiant());

        assertThat(dusDe(T0.plusSeconds(5), miens)).containsExactly(premier.identifiant(), second.identifiant());
        assertThat(boite().dus(T0.plusSeconds(5), 1)).hasSize(1);
        assertThat(boite().dus(T0.plusSeconds(5), 10_000)).as("relu tel que déposé")
                .contains(EnvoiDeNotification.deposer(premier), EnvoiDeNotification.deposer(second));
    }

    @Test
    @DisplayName("contrat : la consignation change l'état et la prochaine tentative; livré ou abandonné n'est plus dû")
    void consignation() {
        NotificationPoussee repris = notification(ici(), unique(), unique(), Canal.MOBILE, T0);
        NotificationPoussee livre = notification(ici(), unique(), unique(), Canal.APPLICATION, T0);
        EnvoiDeNotification envoiRepris = EnvoiDeNotification.deposer(repris);
        boite().deposer(List.of(envoiRepris, EnvoiDeNotification.deposer(livre)));
        Set<UUID> miens = Set.of(repris.identifiant(), livre.identifiant());

        EnvoiDeNotification.Consignation reprise = envoiRepris.consigner(
                new ResultatDeLivraison.EchecTemporaire("statut 503"), T0, PolitiqueDeReprise.PAR_DEFAUT);
        boite().consigner(reprise);
        boite().consigner(EnvoiDeNotification.deposer(livre).consigner(new ResultatDeLivraison.Livree("x".repeat(600)),
                T0, PolitiqueDeReprise.PAR_DEFAUT));

        assertThat(dusDe(T0.plusSeconds(29), miens)).isEmpty();
        assertThat(boite().dus(T0.plusSeconds(30), 10_000)).filteredOn(envoi -> miens.contains(
                envoi.notification().identifiant())).singleElement().isEqualTo(reprise.envoi());
    }

    @Test
    @DisplayName("contrat : on ne lit que les siennes, livrées par ce canal, depuis l'instant, les plus récentes d'abord")
    void livrees() {
        String qui = unique();
        NotificationPoussee ancienne = notification(ici(), qui, unique(), Canal.APPLICATION, T0);
        NotificationPoussee recente = notification(ici(), qui, unique(), Canal.APPLICATION, T0.plusSeconds(10));
        NotificationPoussee trop = notification(ici(), qui, unique(), Canal.APPLICATION, T0.minusSeconds(10));
        NotificationPoussee mobile = notification(ici(), qui, unique(), Canal.MOBILE, T0.plusSeconds(10));
        NotificationPoussee autre = notification(ici(), unique(), unique(), Canal.APPLICATION, T0.plusSeconds(10));
        NotificationPoussee ailleursAussi = notification(ailleurs(), qui, unique(), Canal.APPLICATION, T0);
        NotificationPoussee enAttente = notification(ici(), qui, unique(), Canal.APPLICATION, T0.plusSeconds(10));
        for (NotificationPoussee livree : List.of(ancienne, recente, trop, mobile, autre, ailleursAussi)) {
            boite().deposer(List.of(EnvoiDeNotification.deposer(livree)));
            boite().consigner(EnvoiDeNotification.deposer(livree).consigner(new ResultatDeLivraison.Livree("ok"),
                    T0, PolitiqueDeReprise.PAR_DEFAUT));
        }
        boite().deposer(List.of(EnvoiDeNotification.deposer(enAttente)));
        ContexteAutorisation contexte = new ContexteAutorisation(qui, ici(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));

        assertThat(recues().livrees(contexte, qui, Canal.APPLICATION, T0)).containsExactly(recente, ancienne);
    }
}
