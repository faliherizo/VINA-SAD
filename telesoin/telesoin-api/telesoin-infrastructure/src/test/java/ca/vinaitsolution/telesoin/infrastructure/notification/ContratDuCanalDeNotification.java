package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link CanalDeNotification} (ADR-0095), exécuté contre chaque implémentation — le canal dans
 * l'application et la passerelle Expo sur son simulateur : même comportement observable, erreurs comprises. Un refus
 * attendu se dit par un résultat, jamais par une exception, et rien ne quitte la plateforme hors le texte du sujet.
 */
public abstract class ContratDuCanalDeNotification {

    protected static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    protected static final String DESTINATAIRE = "inf.a";

    /** Le canal, son transport disponible, le destinataire joignable. */
    protected abstract CanalDeNotification canal();

    /** Le même canal, dont le transport est tombé. */
    protected abstract CanalDeNotification canalEnPanne();

    protected abstract Canal canalAttendu();

    /** Vrai si le canal laisse des reçus à relire quand il accepte (ADR-0109) : une passerelle, non la voie directe. */
    protected abstract boolean laisseDesRecus();

    /** Tout ce que le transport a reçu, tel qu'il l'a reçu. */
    protected abstract List<String> transmis();

    protected static NotificationPoussee notification(SujetDeNotification sujet, Canal canal) {
        return new NotificationPoussee(UUID.randomUUID(), ICI, DESTINATAIRE, sujet, canal,
                sujet.name() + ":origine:" + DESTINATAIRE, Instant.parse("2026-11-24T14:00:00Z"));
    }

    @Test
    @DisplayName("contrat : il dit son canal")
    void sonCanal() {
        assertThat(canal().canal()).isEqualTo(canalAttendu());
    }

    @Test
    @DisplayName("contrat : une notification acceptée est livrée, avec un détail pour le journal")
    void livree() {
        ResultatDeLivraison resultat = canal().livrer(notification(SujetDeNotification.TOURNEE_MODIFIEE,
                canalAttendu()));

        assertThat(resultat).isInstanceOf(ResultatDeLivraison.Livree.class);
        assertThat(resultat.detail()).isNotBlank().hasSizeLessThanOrEqualTo(500);
    }

    @Test
    @DisplayName("contrat : seul le texte du sujet et l'écran à ouvrir quittent la plateforme")
    void minimisation() {
        NotificationPoussee notification = notification(SujetDeNotification.INTERVENTION_A_PLANIFIER, canalAttendu());

        canal().livrer(notification);

        assertThat(transmis()).isNotEmpty().allSatisfy(contenu -> assertThat(contenu)
                .contains(notification.titre(), notification.corps(), notification.lien())
                .doesNotContain(notification.cleDIdempotence(), "origine"));
    }

    @Test
    @DisplayName("contrat : un transport tombé est un échec temporaire, jamais une exception")
    void panne() {
        assertThatCode(() -> {
            ResultatDeLivraison resultat = canalEnPanne().livrer(notification(SujetDeNotification.TOURNEE_MODIFIEE,
                    canalAttendu()));
            assertThat(resultat).isInstanceOf(ResultatDeLivraison.EchecTemporaire.class);
            assertThat(resultat.detail()).isNotBlank();
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("contrat (ADR-0109) : une livraison acceptée annonce ses reçus à relire — un ticket et un appareil "
            + "chacun —, et seule une passerelle en laisse")
    void recusAnnonces() {
        ResultatDeLivraison resultat = canal().livrer(notification(SujetDeNotification.TOURNEE_MODIFIEE,
                canalAttendu()));

        assertThat(resultat).isInstanceOfSatisfying(ResultatDeLivraison.Livree.class, livree -> {
            assertThat(livree.recus().isEmpty()).isEqualTo(!laisseDesRecus());
            assertThat(livree.recus()).allSatisfy(recu -> {
                assertThat(recu.ticket()).isNotBlank().doesNotContain(DESTINATAIRE);
                assertThat(recu.jeton()).isNotBlank();
            });
        });
    }
}
