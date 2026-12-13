package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Défi anti-robot de la demande d'accès au portail : preuve de travail signée, à usage unique (US-650)")
class DefiAntiRobotTest {

    private static final byte[] CLE = "une clé d'essai de trente-deux octets!!".getBytes(StandardCharsets.UTF_8);
    private static final Duration VALIDITE = Duration.ofMinutes(10);

    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-12-12T15:00:00Z"));
    private final DefiAntiRobot defi = new DefiAntiRobot(CLE, new DefiAntiRobot.Regles(8, VALIDITE),
            new CompteurDeTentativesEnMemoire(horloge), horloge);

    /** Ce que fait le navigateur : chercher la première preuve qui donne assez de bits nuls. */
    private static String resoudre(DefiAntiRobot.Defi servi) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        for (long preuve = 0; ; preuve++) {
            byte[] empreinte = sha.digest((servi.defi() + ":" + preuve).getBytes(StandardCharsets.UTF_8));
            if (DefiAntiRobot.bitsNulsEnTete(empreinte) >= servi.difficulte()) {
                return Long.toString(preuve);
            }
        }
    }

    /** Une preuve qui n'atteint pas la difficulté. */
    private static String fausse(DefiAntiRobot.Defi servi) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        for (long preuve = 0; ; preuve++) {
            byte[] empreinte = sha.digest((servi.defi() + ":" + preuve).getBytes(StandardCharsets.UTF_8));
            if (DefiAntiRobot.bitsNulsEnTete(empreinte) < servi.difficulte()) {
                return Long.toString(preuve);
            }
        }
    }

    @Test
    @DisplayName("un défi résolu passe une fois; rejoué, il est refusé")
    void resoluPuisRejoue() throws Exception {
        DefiAntiRobot.Defi servi = defi.emettre();
        String preuve = resoudre(servi);

        assertThat(servi.difficulte()).isEqualTo(8);
        assertThat(servi.defi().split("\\.")).hasSize(3);
        assertThat(defi.admet(servi.defi(), preuve, null)).isTrue();
        assertThat(defi.admet(servi.defi(), preuve, "")).isFalse();
    }

    @Test
    @DisplayName("le champ piège rempli refuse, même avec une preuve juste; vide ou blanc, il ne compte pas")
    void piege() throws Exception {
        DefiAntiRobot.Defi servi = defi.emettre();
        String preuve = resoudre(servi);

        assertThat(defi.admet(servi.defi(), preuve, "https://robot.invalid")).isFalse();
        assertThat(defi.admet(servi.defi(), preuve, "  ")).isTrue();
    }

    @Test
    @DisplayName("une preuve insuffisante est refusée, et ne consomme pas le défi")
    void preuveInsuffisante() throws Exception {
        DefiAntiRobot.Defi servi = defi.emettre();

        assertThat(defi.admet(servi.defi(), fausse(servi), null)).isFalse();
        assertThat(defi.admet(servi.defi(), resoudre(servi), null)).isTrue();
    }

    @Test
    @DisplayName("échu après sa validité; émis dans le futur, refusé aussi")
    void validite() throws Exception {
        DefiAntiRobot.Defi servi = defi.emettre();
        String preuve = resoudre(servi);
        horloge.avancer(VALIDITE);

        assertThat(defi.admet(servi.defi(), preuve, null)).isFalse();

        HorlogeReglable passe = new HorlogeReglable(Instant.parse("2026-12-12T14:00:00Z"));
        DefiAntiRobot avant = new DefiAntiRobot(CLE, new DefiAntiRobot.Regles(8, VALIDITE),
                new CompteurDeTentativesEnMemoire(passe), passe);
        DefiAntiRobot.Defi futur = new DefiAntiRobot(CLE, new DefiAntiRobot.Regles(8, VALIDITE),
                new CompteurDeTentativesEnMemoire(horloge), horloge).emettre();
        assertThat(avant.admet(futur.defi(), resoudre(futur), null)).isFalse();
    }

    @Test
    @DisplayName("signé d'une autre clé, ou signature altérée : refusé")
    void signature() throws Exception {
        DefiAntiRobot autre = new DefiAntiRobot("une autre clé, de trente-deux octets!".getBytes(StandardCharsets.UTF_8),
                new DefiAntiRobot.Regles(8, VALIDITE), new CompteurDeTentativesEnMemoire(horloge), horloge);
        DefiAntiRobot.Defi etranger = autre.emettre();
        DefiAntiRobot.Defi servi = defi.emettre();
        String altere = servi.defi().substring(0, servi.defi().length() - 2) + "AA";
        DefiAntiRobot.Defi falsifie = new DefiAntiRobot.Defi(altere, 8);

        assertThat(defi.admet(etranger.defi(), resoudre(etranger), null)).isFalse();
        assertThat(defi.admet(altere, resoudre(falsifie), null)).isFalse();
    }

    @ParameterizedTest(name = "défi « {0} », preuve « {1} »")
    @CsvSource(value = {"NUL,0", "a.b.c,NUL", "a.b.c,abc", "a.b.c,123456789012345678901", "a.b,0", "a.b.c.d,0",
            "pas-un-instant.b.c,0"}, nullValues = "NUL")
    @DisplayName("mal formé : refusé sans lever")
    void malForme(String defiRecu, String preuve) {
        assertThat(defi.admet(defiRecu, preuve, null)).isFalse();
    }

    @Test
    @DisplayName("un instant mal formé sous une signature juste est refusé")
    void instantMalForme() throws Exception {
        String corps = "pas-un-instant.alea";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(CLE, "HmacSHA256"));
        String signe = corps + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(corps.getBytes(StandardCharsets.US_ASCII)));

        assertThat(defi.admet(signe, resoudre(new DefiAntiRobot.Defi(signe, 8)), null)).isFalse();
    }

    @Test
    @DisplayName("les bits nuls en tête se comptent par octet, puis dans le premier octet non nul")
    void bitsNuls() {
        assertThat(DefiAntiRobot.bitsNulsEnTete(new byte[] {(byte) 0x80})).isZero();
        assertThat(DefiAntiRobot.bitsNulsEnTete(new byte[] {0, 0x01})).isEqualTo(15);
        assertThat(DefiAntiRobot.bitsNulsEnTete(new byte[] {0, 0})).isEqualTo(16);
    }

    @Test
    @DisplayName("un algorithme cryptographique absent de la JVM est une panne, non un refus silencieux")
    void algorithmeAbsent() {
        assertThatThrownBy(() -> DefiAntiRobot.calculer(() -> {
            throw new java.security.NoSuchAlgorithmException("absent");
        })).isInstanceOf(IllegalStateException.class).hasMessageContaining("indisponible");
    }

    @ParameterizedTest(name = "difficulté {0}")
    @CsvSource({"-1", "33"})
    @DisplayName("les règles bornent la difficulté de 0 à 32 bits")
    void difficulteBornee(int difficulte) {
        assertThatThrownBy(() -> new DefiAntiRobot.Regles(difficulte, VALIDITE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("les règles exigent une validité positive")
    void validitePositive() {
        assertThatThrownBy(() -> new DefiAntiRobot.Regles(8, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DefiAntiRobot.Regles(8, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DefiAntiRobot.Regles(8, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new DefiAntiRobot.Regles(0, Duration.ofSeconds(1)).difficulte()).isZero();
        assertThat(new DefiAntiRobot.Regles(32, Duration.ofSeconds(1)).difficulte()).isEqualTo(32);
    }
}
