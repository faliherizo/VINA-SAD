package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Versions publiées des réglages d'un module (FONC-T05) et fuseau typé (DYN-05)")
class VersionDeReglagesTest {

    private static final CleDeModule RAPPORTS = new CleDeModule("rapports");
    private static final SignatureDeVersion SIGNATURE = new SignatureDeVersion("exploitation", Instant.EPOCH);
    private static final SchemaDeConfiguration SCHEMA = new SchemaDeConfiguration(java.util.List.of(
            ChampDeConfiguration.entier("periodeJours", 7, 366, 30),
            ChampDeConfiguration.fuseau("fuseauHoraire", "America/Toronto")));

    @Test
    @DisplayName("la première version porte le numéro 1; la suivante, le numéro d'après; les valeurs sont figées")
    void publication() {
        ConfigurationDeModule parDefaut = SCHEMA.parDefaut(RAPPORTS);
        VersionDeReglages premiere = VersionDeReglages.publier(parDefaut, null, SIGNATURE);
        ConfigurationDeModule modifiee = SCHEMA.appliquer(RAPPORTS, Map.of("periodeJours", "90"));
        VersionDeReglages seconde = VersionDeReglages.publier(modifiee, premiere, SIGNATURE);

        assertThat(premiere.numero()).isEqualTo(1);
        assertThat(premiere.valeurs()).containsEntry("periodeJours", "30");
        assertThat(premiere.signature()).isEqualTo(SIGNATURE);
        assertThat(seconde.numero()).isEqualTo(2);
        assertThat(seconde.module()).isEqualTo(RAPPORTS);
        assertThatThrownBy(() -> seconde.valeurs().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("une version décrit la configuration identique, non une autre valeur ni un autre module")
    void comparaison() {
        VersionDeReglages version = VersionDeReglages.publier(SCHEMA.parDefaut(RAPPORTS), null, SIGNATURE);

        assertThat(version.decrit(SCHEMA.parDefaut(RAPPORTS))).isTrue();
        assertThat(version.decrit(SCHEMA.appliquer(RAPPORTS, Map.of("periodeJours", "31")))).isFalse();
        assertThat(version.decrit(SCHEMA.parDefaut(new CleDeModule("autre")))).isFalse();
    }

    @Test
    @DisplayName("une version porte son module, sa signature et un numéro ≥ 1; sans valeurs, elle n'en a aucune")
    void invariantes() {
        assertThat(new VersionDeReglages(RAPPORTS, 1, null, SIGNATURE).valeurs()).isEmpty();
        assertThatThrownBy(() -> new VersionDeReglages(null, 1, new TreeMap<>(), SIGNATURE))
                .isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new VersionDeReglages(RAPPORTS, 1, new TreeMap<>(), null))
                .isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> new VersionDeReglages(RAPPORTS, 0, new TreeMap<>(), SIGNATURE))
                .isInstanceOf(ConfigurationInvalide.class).hasMessageContaining("à partir de 1");
    }

    @Test
    @DisplayName("un fuseau se valide comme une région IANA, se canonise et se lit typé")
    void fuseau() {
        ConfigurationDeModule configuration = SCHEMA.appliquer(RAPPORTS, Map.of("fuseauHoraire", " America/Vancouver "));

        assertThat(configuration.texte("fuseauHoraire")).isEqualTo("America/Vancouver");
        assertThat(configuration.fuseau("fuseauHoraire")).isEqualTo(ZoneId.of("America/Vancouver"));
        assertThat(SCHEMA.parDefaut(RAPPORTS).fuseau("fuseauHoraire")).isEqualTo(ZoneId.of("America/Toronto"));
        assertThat(SCHEMA.champ("fuseauHoraire").orElseThrow().type()).isEqualTo(TypeDeChamp.FUSEAU);
    }

    @Test
    @DisplayName("un fuseau inconnu, mal formé ou réduit à un décalage fixe est refusé avec un exemple")
    void fuseauRefuse() {
        for (String refuse : new String[] {"Mars/Olympus", "pas un fuseau", "-05:00", "UTC"}) {
            assertThatThrownBy(() -> SCHEMA.appliquer(RAPPORTS, Map.of("fuseauHoraire", refuse)))
                    .as(refuse).isInstanceOf(ConfigurationInvalide.class).hasMessageContaining("America/Toronto");
        }
        assertThatThrownBy(() -> ChampDeConfiguration.fuseau("fuseauHoraire", "+01:00"))
                .isInstanceOf(ConfigurationInvalide.class);
    }
}
