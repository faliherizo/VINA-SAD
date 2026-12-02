package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

/**
 * Jeton d'accès au serveur média : ce qu'il accorde, et ce qu'il fait quand il ne peut pas être
 * signé.
 *
 * <p>Le serveur média ne prend aucune décision d'autorisation : il croit le jeton. Tout ce que le
 * jeton accorde est donc accordé, et ces essais lisent le jeton tel que LiveKit le lira.
 */
@DisplayName("Jeton d'accès média LiveKit")
class EmetteurJetonLiveKitTest {

    private static final String SECRET = "un-secret-de-serveur-media-de-trente-deux-octets";
    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");

    private final EmetteurJetonLiveKit emetteur = new EmetteurJetonLiveKit("cle-api", SECRET,
            "wss://media.exemple.quebec", Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static SessionAppel appel() {
        return SessionAppel.ouvrir(new SessionAppel.Ouverture(new IdentifiantUsager(UUID.randomUUID()),
                IdentifiantEtablissement.capitaleNationale(), new IdentifiantValeur(UUID.randomUUID()),
                true, "inf.tremblay", null), MAINTENANT);
    }

    @Test
    @DisplayName("signe un jeton d'une seule salle, de cinq minutes, sans droit d'enregistrer")
    void jetonDUneSeuleSalleSansEnregistrement() throws Exception {
        SessionAppel appel = appel();

        JetonAccesMedia jeton = emetteur.emettre(appel, "inf.tremblay", false);

        SignedJWT lu = SignedJWT.parse(jeton.jeton());
        // Vérifiable avec le secret partagé : c'est la seule chose que le serveur média contrôle.
        assertThat(lu.verify(new MACVerifier(SECRET.getBytes(StandardCharsets.UTF_8)))).isTrue();
        assertThat(lu.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS256);
        assertThat(lu.getJWTClaimsSet().getExpirationTime().toInstant())
                .isEqualTo(MAINTENANT.plus(EmetteurJetonLiveKit.DUREE_DE_VIE));
        @SuppressWarnings("unchecked")
        Map<String, Object> video = (Map<String, Object>) lu.getJWTClaimsSet().getClaim("video");
        assertThat(video).containsEntry("room", appel.nomDeSalle())
                .containsEntry("canPublish", false)
                .doesNotContainKey("roomRecord");
        assertThat(jeton.nomDeSalle()).isEqualTo(appel.nomDeSalle());
        assertThat(jeton.expireA()).isEqualTo(MAINTENANT.plus(EmetteurJetonLiveKit.DUREE_DE_VIE));
    }

    @Test
    @DisplayName("ADR-0182 : un appel de fil reçoit un jeton de sa seule salle opaque, de cinq minutes")
    void jetonDUneSalleDeFil() throws Exception {
        JetonAccesMedia jeton = emetteur.emettrePourLaSalle("echange-1", "inf.tremblay", true);

        SignedJWT lu = SignedJWT.parse(jeton.jeton());
        assertThat(lu.verify(new MACVerifier(SECRET.getBytes(StandardCharsets.UTF_8)))).isTrue();
        @SuppressWarnings("unchecked")
        Map<String, Object> video = (Map<String, Object>) lu.getJWTClaimsSet().getClaim("video");
        assertThat(video).containsEntry("room", "echange-1").containsEntry("canPublish", true)
                .doesNotContainKey("roomRecord");
        assertThat(jeton.nomDeSalle()).isEqualTo("echange-1");
        assertThatThrownBy(() -> emetteur.emettrePourLaSalle(null, "inf.tremblay", true))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("une signature impossible ne rend aucun jeton, et l'échec garde sa cause")
    void signatureImpossible() {
        /*
         * Le constructeur exige déjà un secret de 32 octets, ce qui écarte le refus de longueur de
         * la bibliothèque : ce chemin reste celui d'une plateforme privée de HMAC-SHA256 ou d'une
         * bibliothèque défaillante. La décision vérifiée est qu'il n'en sort jamais un jeton non
         * signé ni une chaîne vide que l'interface tenterait de présenter au serveur média.
         */
        JOSEException panne = new JOSEException("HMAC-SHA256 indisponible");
        try (MockedConstruction<MACSigner> signataires = Mockito.mockConstruction(MACSigner.class,
                (signataire, contexte) -> {
                    when(signataire.supportedJWSAlgorithms()).thenReturn(Set.of(JWSAlgorithm.HS256));
                    when(signataire.sign(any(), any())).thenThrow(panne);
                })) {

            assertThatThrownBy(() -> emetteur.emettre(appel(), "inf.tremblay", true))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Échec de la signature du jeton d'accès média.")
                    .hasCause(panne);
            assertThat(signataires.constructed()).hasSize(1);
        }
    }
}
