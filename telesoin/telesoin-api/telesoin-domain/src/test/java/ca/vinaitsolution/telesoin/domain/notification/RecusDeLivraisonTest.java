package ca.vinaitsolution.telesoin.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reçus de livraison de la passerelle mobile : attendus à l'acceptation, relus, consignés (critère 6.5, ADR-0109). */
@DisplayName("Reçus de livraison (critère 6.5, ADR-0109)")
class RecusDeLivraisonTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant ACCEPTE = Instant.parse("2026-11-24T14:00:00Z");
    private static final RecuAttendu ATTENDU = new RecuAttendu("ticket-1", "ExponentPushToken[a]");
    private static final RecuARelire RECU = new RecuARelire(new UUID(1, 1), ICI, ATTENDU, ACCEPTE);

    @Test
    @DisplayName("une livraison acceptée laisse un reçu à relire par appareil; un échec ou un canal sans reçu, aucun")
    void consignationDesRecus() {
        NotificationPoussee notification = NotificationsPousseesTest.notification(Canal.MOBILE);
        EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification);

        EnvoiDeNotification.Consignation livree = envoi.consigner(new ResultatDeLivraison.Livree("ok",
                List.of(ATTENDU, new RecuAttendu("ticket-2", "ExponentPushToken[b]"))), ACCEPTE,
                PolitiqueDeReprise.PAR_DEFAUT);

        assertThat(livree.recus()).extracting(RecuARelire::envoi, RecuARelire::etablissement, RecuARelire::ticket,
                RecuARelire::jeton, RecuARelire::accepteLe).containsExactly(
                org.assertj.core.groups.Tuple.tuple(notification.identifiant(), ICI, "ticket-1", "ExponentPushToken[a]",
                        ACCEPTE),
                org.assertj.core.groups.Tuple.tuple(notification.identifiant(), ICI, "ticket-2", "ExponentPushToken[b]",
                        ACCEPTE));
        assertThat(envoi.consigner(new ResultatDeLivraison.Livree("ok"), ACCEPTE, PolitiqueDeReprise.PAR_DEFAUT)
                .recus()).isEmpty();
        assertThat(envoi.consigner(new ResultatDeLivraison.EchecTemporaire("429"), ACCEPTE,
                PolitiqueDeReprise.PAR_DEFAUT).recus()).isEmpty();
        assertThat(new ResultatDeLivraison.Livree("ok", null).recus()).isEmpty();
        assertThat(new EnvoiDeNotification.Consignation(envoi, null, null).recus()).isEmpty();
    }

    @Test
    @DisplayName("un reçu se relit un quart d'heure après l'acceptation")
    void delaiDeRelecture() {
        assertThat(RecuARelire.accepteAuPlusTard(ACCEPTE.plus(Duration.ofMinutes(15)))).isEqualTo(ACCEPTE);
        assertThat(RECU.ticket()).isEqualTo("ticket-1");
        assertThat(RECU.jeton()).isEqualTo("ExponentPushToken[a]");
    }

    @Test
    @DisplayName("remis, refusé, appareil inconnu : l'issue et le détail du journal; seul l'appareil inconnu retire "
            + "le jeton")
    void relecture() {
        Instant maintenant = ACCEPTE.plus(Duration.ofMinutes(20));

        ReleveDuRecu remis = RECU.relever(Optional.of(new EtatDuRecu.Remis()), maintenant).orElseThrow();
        ReleveDuRecu refuse = RECU.relever(Optional.of(new EtatDuRecu.Refuse("InvalidCredentials")), maintenant)
                .orElseThrow();
        ReleveDuRecu perime = RECU.relever(Optional.of(new EtatDuRecu.Refuse(" DeviceNotRegistered ")), maintenant)
                .orElseThrow();

        assertThat(remis.issue()).isEqualTo(ReleveDuRecu.Issue.RECU_REMIS);
        assertThat(remis.retireLeJeton()).isFalse();
        assertThat(remis.le()).isEqualTo(maintenant);
        assertThat(remis.recu()).isEqualTo(RECU);
        assertThat(refuse.issue()).isEqualTo(ReleveDuRecu.Issue.RECU_REFUSE);
        assertThat(refuse.detail()).contains("InvalidCredentials");
        assertThat(refuse.retireLeJeton()).isFalse();
        assertThat(perime.issue()).isEqualTo(ReleveDuRecu.Issue.RECU_APPAREIL_PERIME);
        assertThat(perime.detail()).contains("DeviceNotRegistered", "jeton retiré");
        assertThat(perime.retireLeJeton()).isTrue();
        assertThat(new EtatDuRecu.Refuse(null).erreur()).isEqualTo("ErreurNonPrecisee");
        assertThat(new EtatDuRecu.Refuse(" ").appareilInconnu()).isFalse();
    }

    @Test
    @DisplayName("un reçu absent s'attend tant que la passerelle le garde; au-delà d'un jour, il est indisponible")
    void recuAbsent() {
        assertThat(RECU.relever(Optional.empty(), ACCEPTE.plus(Duration.ofHours(23)))).isEmpty();
        assertThat(RECU.relever(Optional.empty(), ACCEPTE.plus(Duration.ofHours(24)))).hasValueSatisfying(releve -> {
            assertThat(releve.issue()).isEqualTo(ReleveDuRecu.Issue.RECU_INDISPONIBLE);
            assertThat(releve.retireLeJeton()).isFalse();
            assertThat(releve.detail()).contains("indisponible");
        });
    }

    @Test
    @DisplayName("invariantes : ticket borné, jeton, reçu complet, relecture complète")
    void invariantes() {
        assertThatThrownBy(() -> new RecuAttendu(null, "j")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuAttendu(" ", "j")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuAttendu("x".repeat(101), "j")).isInstanceOf(RegleMetierViolee.class);
        assertThat(new RecuAttendu("x".repeat(100), "j").ticket()).hasSize(100);
        assertThatThrownBy(() -> new RecuAttendu("t", null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuAttendu("t", "")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuARelire(null, ICI, ATTENDU, ACCEPTE)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuARelire(new UUID(1, 1), null, ATTENDU, ACCEPTE))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuARelire(new UUID(1, 1), ICI, null, ACCEPTE))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new RecuARelire(new UUID(1, 1), ICI, ATTENDU, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveDuRecu(null, ACCEPTE, ReleveDuRecu.Issue.RECU_REMIS, "d"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveDuRecu(RECU, null, ReleveDuRecu.Issue.RECU_REMIS, "d"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveDuRecu(RECU, ACCEPTE, null, "d")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveDuRecu(RECU, ACCEPTE, ReleveDuRecu.Issue.RECU_REMIS, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveDuRecu(RECU, ACCEPTE, ReleveDuRecu.Issue.RECU_REMIS, " "))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
