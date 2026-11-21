package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Accès au relais média (Devis 23.5, 23.10, ADR-0048) : ce qu'il exige, ce qu'il garantit, et ce
 * qu'il ne laisse jamais paraître.
 */
@DisplayName("Accès au relais média")
class AccesRelaisMediaTest {

    private static final Instant T0 = Instant.parse("2026-11-20T14:00:00Z");
    private static final String RELAIS_443 = "turns:relais.exemple.quebec:443?transport=tcp";

    private static AccesRelaisMedia acces(List<String> adresses) {
        return new AccesRelaisMedia(adresses, "1763650800:inf.tremblay", "c2VjcmV0", T0);
    }

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        @DisplayName("refuse un accès sans adresse")
        void sansAdresse() {
            assertThatThrownBy(() -> acces(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> acces(List.of())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins une adresse");
        }

        @Test
        @DisplayName("refuse une adresse qui n'est pas celle d'un relais TURN")
        void adresseQuiNEstPasUnRelais() {
            assertThatThrownBy(() -> acces(List.of("stun:relais.exemple.quebec:443")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("turns:");
            assertThatThrownBy(() -> acces(Arrays.asList(RELAIS_443, null)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige des identifiants et une expiration")
        void identifiantsEtExpiration() {
            List<String> adresses = List.of(RELAIS_443);
            assertThatThrownBy(() -> new AccesRelaisMedia(adresses, null, "m", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesRelaisMedia(adresses, " ", "m", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesRelaisMedia(adresses, "u", null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesRelaisMedia(adresses, "u", " ", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesRelaisMedia(adresses, "u", "m", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("permanent");
        }

        @Test
        @DisplayName("fige ses adresses : la liste remise ne change plus après coup")
        void adressesFigees() {
            List<String> adresses = new ArrayList<>(List.of(RELAIS_443));
            AccesRelaisMedia acces = acces(adresses);

            adresses.add("turn:ailleurs.exemple:3478");

            assertThat(acces.adresses()).containsExactly(RELAIS_443);
        }
    }

    @Nested
    @DisplayName("Traversée d'un pare-feu limité au 443")
    class Traversee {

        @ParameterizedTest
        @ValueSource(strings = {
            "turns:relais.exemple.quebec:443?transport=tcp",
            "turns:relais.exemple.quebec:443"})
        @DisplayName("est assurée par une adresse TURN sur TLS au port 443")
        void assureeParTls443(String adresse) {
            assertThat(acces(List.of("turn:relais.exemple.quebec:3478?transport=udp", adresse))
                    .traverseUnPareFeuLimiteAu443()).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {
            "turn:relais.exemple.quebec:443?transport=tcp",
            "turns:relais.exemple.quebec:5349?transport=tcp",
            "turns:relais.exemple.quebec",
            "turns:relais.exemple.quebec:443?transport=udp"})
        @DisplayName("n'est pas assurée sans TLS, hors du port 443, ou sur UDP")
        void nonAssuree(String adresse) {
            assertThat(acces(List.of(adresse)).traverseUnPareFeuLimiteAu443()).isFalse();
        }
    }

    @Test
    @DisplayName("ne laisse jamais paraître son mot de passe dans une trace")
    void motDePasseHorsDesTraces() {
        assertThat(acces(List.of(RELAIS_443)).toString())
                .contains("1763650800:inf.tremblay").contains(RELAIS_443)
                .doesNotContain("c2VjcmV0");
    }

    @Nested
    @DisplayName("Remis avec le jeton d'entrée")
    class AvecLeJeton {

        @Test
        @DisplayName("un jeton sans relais n'en porte aucun, et la liste ne peut manquer")
        void jetonSansRelais() {
            JetonAccesMedia jeton = new JetonAccesMedia("j", "salle", T0, "wss://x", true);

            assertThat(jeton.relais()).isEmpty();
            assertThatThrownBy(() -> new JetonAccesMedia("j", "salle", T0, "wss://x", true, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("même vide");
        }

        @Test
        @DisplayName("le même jeton, remis avec les accès au relais de son participant")
        void avecRelais() {
            JetonAccesMedia jeton = new JetonAccesMedia("j", "salle", T0, "wss://x", false);
            AccesRelaisMedia acces = acces(List.of(RELAIS_443));

            JetonAccesMedia complete = jeton.avecRelais(List.of(acces));

            assertThat(complete.relais()).containsExactly(acces);
            assertThat(complete).usingRecursiveComparison().ignoringFields("relais")
                    .isEqualTo(jeton);
        }
    }
}
