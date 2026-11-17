package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Schéma et configuration d'un module (DYN-SA-05)")
class SchemaDeConfigurationTest {

    private static final CleDeModule MODULE = new CleDeModule("telesurveillance");
    private static final SchemaDeConfiguration SCHEMA = new SchemaDeConfiguration(List.of(
            ChampDeConfiguration.entier("delai", 5, 60, 30),
            ChampDeConfiguration.booleen("actif", true),
            ChampDeConfiguration.choix("moteur", "local", "local", "distant"),
            ChampDeConfiguration.texteFacultatif("signature")));

    @Nested
    @DisplayName("champ")
    class Champ {

        @Test
        @DisplayName("canonise entier, booléen, choix et texte")
        void canonise() {
            assertThat(SCHEMA.champ("delai").orElseThrow().valider(" 042 ")).isEqualTo("42");
            assertThat(SCHEMA.champ("actif").orElseThrow().valider("TRUE")).isEqualTo("true");
            assertThat(SCHEMA.champ("actif").orElseThrow().valider("False")).isEqualTo("false");
            assertThat(SCHEMA.champ("moteur").orElseThrow().valider("distant")).isEqualTo("distant");
            assertThat(SCHEMA.champ("signature").orElseThrow().valider(" Équipe ")).isEqualTo("Équipe");
        }

        @Test
        @DisplayName("refuse avec la raison : hors bornes, non numérique, non booléen, hors choix, trop long, vide")
        void refuse() {
            ChampDeConfiguration delai = SCHEMA.champ("delai").orElseThrow();
            assertThatThrownBy(() -> delai.valider("61")).isInstanceOf(ConfigurationInvalide.class)
                    .hasMessageContaining("entre 5 et 60");
            assertThatThrownBy(() -> delai.valider("4")).isInstanceOf(ConfigurationInvalide.class);
            assertThatThrownBy(() -> delai.valider("trente")).hasMessageContaining("nombre entier");
            // Une borne absente se lit comme l'extrême de l'entier, non comme zéro.
            assertThatThrownBy(() -> new ChampDeConfiguration("plafond", TypeDeChamp.ENTIER, false, null, null, 10L,
                    List.of()).valider("11")).hasMessageContaining(String.valueOf(Long.MIN_VALUE));
            assertThatThrownBy(() -> new ChampDeConfiguration("plancher", TypeDeChamp.ENTIER, false, null, 3L, null,
                    List.of()).valider("2")).hasMessageContaining(String.valueOf(Long.MAX_VALUE));
            assertThatThrownBy(() -> SCHEMA.champ("actif").orElseThrow().valider("oui"))
                    .hasMessageContaining("vrai ou faux");
            assertThatThrownBy(() -> SCHEMA.champ("moteur").orElseThrow().valider("autre"))
                    .hasMessageContaining("[local, distant]");
            assertThatThrownBy(() -> SCHEMA.champ("signature").orElseThrow().valider("x".repeat(501)))
                    .hasMessageContaining("500 caractères");
            assertThatThrownBy(() -> delai.valider(" ")).hasMessageContaining("vide");
            assertThatThrownBy(() -> delai.valider(null)).isInstanceOf(ConfigurationInvalide.class);
        }

        @Test
        @DisplayName("un entier borné d'un seul côté accepte au-delà de l'autre")
        void borneUnique() {
            ChampDeConfiguration plancher = new ChampDeConfiguration("n", TypeDeChamp.ENTIER, false, null,
                    0L, null, null);
            assertThat(plancher.valider("999999")).isEqualTo("999999");
            assertThatThrownBy(() -> plancher.valider("-1")).isInstanceOf(ConfigurationInvalide.class);
            ChampDeConfiguration plafond = new ChampDeConfiguration("n", TypeDeChamp.ENTIER, false, null,
                    null, 10L, null);
            assertThat(plafond.valider("-5")).isEqualTo("-5");
        }

        @Test
        @DisplayName("refuse une déclaration incohérente")
        void declarationIncoherente() {
            assertThatThrownBy(() -> ChampDeConfiguration.entier("Delai", 1, 2, 1))
                    .hasMessageContaining("Clé de champ invalide");
            assertThatThrownBy(() -> new ChampDeConfiguration(null, TypeDeChamp.TEXTE, false, null, null, null, null))
                    .isInstanceOf(ConfigurationInvalide.class);
            assertThatThrownBy(() -> new ChampDeConfiguration("a", null, false, null, null, null, null))
                    .hasMessageContaining("type");
            assertThatThrownBy(() -> new ChampDeConfiguration("a", TypeDeChamp.CHOIX, false, null, null, null, null))
                    .hasMessageContaining("choix");
            assertThatThrownBy(() -> ChampDeConfiguration.entier("a", 10, 1, 5))
                    .hasMessageContaining("Bornes inversées");
            assertThatThrownBy(() -> new ChampDeConfiguration("a", TypeDeChamp.TEXTE, true, null, null, null, null))
                    .hasMessageContaining("valeur par défaut");
            assertThatThrownBy(() -> ChampDeConfiguration.entier("a", 1, 10, 11))
                    .isInstanceOf(ConfigurationInvalide.class);
            assertThatThrownBy(() -> new SchemaDeConfiguration(List.of(
                    ChampDeConfiguration.booleen("a", true), ChampDeConfiguration.booleen("a", false))))
                    .hasMessageContaining("deux fois");
        }
    }

    @Nested
    @DisplayName("application d'une saisie")
    class Application {

        @Test
        @DisplayName("complète les omissions par les défauts; un texte facultatif omis reste absent")
        void defauts() {
            ConfigurationDeModule configuration = SCHEMA.parDefaut(MODULE);
            assertThat(configuration.valeurs())
                    .containsExactlyEntriesOf(new TreeMap<>(Map.of("actif", "true", "delai", "30", "moteur", "local")));
            assertThat(configuration.entier("delai")).isEqualTo(30);
            assertThat(configuration.booleen("actif")).isTrue();
            assertThat(configuration.texte("moteur")).isEqualTo("local");
            assertThat(configuration.valeur("signature")).isEmpty();
            assertThatThrownBy(() -> configuration.texte("signature"))
                    .hasMessageContaining("n'a pas de réglage « signature »");
        }

        @Test
        @DisplayName("retient la saisie canonisée; une valeur vide revient au défaut")
        void saisie() {
            Map<String, String> saisie = new java.util.HashMap<>();
            saisie.put("delai", "45");
            saisie.put("actif", "");
            saisie.put("signature", "Équipe Est");
            ConfigurationDeModule configuration = SCHEMA.appliquer(MODULE, saisie);
            assertThat(configuration.entier("delai")).isEqualTo(45);
            assertThat(configuration.booleen("actif")).isTrue();
            assertThat(configuration.texte("signature")).isEqualTo("Équipe Est");
            assertThat(SCHEMA.appliquer(MODULE, null).valeurs()).hasSize(3);
        }

        @Test
        @DisplayName("refuse un réglage que le module ne connaît pas")
        void inconnu() {
            assertThatThrownBy(() -> SCHEMA.appliquer(MODULE, Map.of("couleur", "bleu")))
                    .isInstanceOf(ConfigurationInvalide.class)
                    .hasMessageContaining("ne connaît pas le réglage « couleur »");
        }

        @Test
        @DisplayName("une configuration est immuable et porte son module")
        void immuable() {
            ConfigurationDeModule configuration = SCHEMA.parDefaut(MODULE);
            assertThatThrownBy(() -> configuration.valeurs().put("x", "y"))
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> new ConfigurationDeModule(null, null))
                    .isInstanceOf(ConfigurationInvalide.class);
            assertThat(new ConfigurationDeModule(MODULE, null).valeurs()).isEmpty();
            assertThat(SchemaDeConfiguration.vide().champs()).isEmpty();
            assertThat(new SchemaDeConfiguration(null).champs()).isEmpty();
        }
    }
}
