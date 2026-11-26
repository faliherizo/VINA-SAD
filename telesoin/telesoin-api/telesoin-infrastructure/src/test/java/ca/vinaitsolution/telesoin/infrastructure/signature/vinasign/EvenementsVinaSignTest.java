package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — webhooks de VinaSign : signature HMAC horodatée, rotation, types (ADR-0126)")
class EvenementsVinaSignTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-26T15:00:00Z");
    private static final byte[] CORPS = "{\"id\":\"e\"}".getBytes(StandardCharsets.UTF_8);
    private final EvenementsVinaSign evenements = new EvenementsVinaSign(List.of("ancien", " ", "nouveau"),
            Duration.ofMinutes(5), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    @Test
    @DisplayName("signé par l'un des deux secrets actifs, à moins de cinq minutes : authentique")
    void authentique() {
        long t = MAINTENANT.getEpochSecond();
        assertThat(evenements.authentique(EvenementsVinaSign.signer("ancien", t, CORPS), CORPS)).isTrue();
        assertThat(evenements.authentique(EvenementsVinaSign.signer("nouveau", t - 299, CORPS), CORPS)).isTrue();
        // Format de VinaSign (SignatureWebhook) : t=<secondes>,v1=<hex>.
        assertThat(EvenementsVinaSign.signer("ancien", t, CORPS)).matches("t=\\d+,v1=[0-9a-f]{64}");
    }

    @Test
    @DisplayName("autre secret, corps altéré, rejeu ancien, horodatage futur ou en-tête mal formé : refusé")
    void refuse() {
        long t = MAINTENANT.getEpochSecond();
        assertThat(evenements.authentique(EvenementsVinaSign.signer("autre", t, CORPS), CORPS)).isFalse();
        assertThat(evenements.authentique(EvenementsVinaSign.signer("ancien", t, CORPS), "{}".getBytes())).isFalse();
        assertThat(evenements.authentique(EvenementsVinaSign.signer("ancien", t - 301, CORPS), CORPS)).isFalse();
        assertThat(evenements.authentique(EvenementsVinaSign.signer("ancien", t + 301, CORPS), CORPS)).isFalse();
        assertThat(evenements.authentique("v1=abc", CORPS)).isFalse();
        assertThat(evenements.authentique(null, CORPS)).isFalse();
    }

    @Test
    @DisplayName("sans secret, aucun webhook n'est recevable")
    void sansSecret() {
        assertThatThrownBy(() -> new EvenementsVinaSign(List.of(" "), Duration.ofMinutes(5), Clock.systemUTC()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("types traduits : signé, refusé, expiré, annulé; les autres n'annoncent rien")
    void types() {
        assertThat(EvenementsVinaSign.statut("signer.signed")).contains(Statut.SIGNEE);
        assertThat(EvenementsVinaSign.statut("signer.declined")).contains(Statut.REFUSEE);
        assertThat(EvenementsVinaSign.statut("envelope.expired")).contains(Statut.EXPIREE);
        assertThat(EvenementsVinaSign.statut("envelope.cancelled")).contains(Statut.ANNULEE);
        assertThat(EvenementsVinaSign.statut("envelope.completed")).isEmpty();
    }

    @Test
    @DisplayName("un algorithme HMAC absent de la plateforme n'est pas un webhook refusé, c'est une panne dite")
    void algorithmeAbsent() {
        assertThatThrownBy(() -> EvenementsVinaSign.hmac("HmacInexistant", new byte[] {1}, 1, CORPS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("HmacInexistant");
    }
}
