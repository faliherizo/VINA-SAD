package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Nouveautés : version servie et notes de livraison (FONC-S12)")
class NouveautesTest {

    private static final LocalDate LE_16 = LocalDate.of(2026, 11, 16);
    private static final LocalDate LE_17 = LocalDate.of(2026, 11, 17);
    private static final VersionDeLApplication VERSION = new VersionDeLApplication("0.1.0",
            Optional.of("5354a8b"), Optional.of(Instant.parse("2026-11-17T19:48:43Z")));

    private static NoteDeLivraison note(LocalDate date, String commit) {
        return new NoteDeLivraison(date, commit, "Livraison " + commit, List.of("FONC-S12"));
    }

    @Nested
    @DisplayName("Version de l'application")
    class Version {

        @Test
        @DisplayName("porte son numéro, et son commit et sa date quand la construction les connaît")
        void complete() {
            assertThat(VERSION.numero()).isEqualTo("0.1.0");
            assertThat(VERSION.commit()).contains("5354a8b");
            assertThat(VERSION.construiteLe()).contains(Instant.parse("2026-11-17T19:48:43Z"));
        }

        @Test
        @DisplayName("dit inconnus le commit et la date que la construction ignore")
        void sansDepot() {
            VersionDeLApplication version = new VersionDeLApplication("0.1.0", Optional.empty(), Optional.empty());

            assertThat(version.commit()).isEmpty();
            assertThat(version.construiteLe()).isEmpty();
        }

        @Test
        @DisplayName("refuse une version sans numéro")
        void sansNumero() {
            assertThatThrownBy(() -> new VersionDeLApplication(null, Optional.empty(), Optional.empty()))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("numéro");
            assertThatThrownBy(() -> new VersionDeLApplication(" ", Optional.empty(), Optional.empty()))
                    .isInstanceOf(LivraisonInvalide.class);
        }

        @Test
        @DisplayName("refuse un inconnu dit par nul plutôt que par vide")
        void nulPlutotQueVide() {
            assertThatThrownBy(() -> new VersionDeLApplication("0.1.0", null, Optional.empty()))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> new VersionDeLApplication("0.1.0", Optional.empty(), null))
                    .isInstanceOf(LivraisonInvalide.class);
        }

        @Test
        @DisplayName("refuse un commit qui n'en est pas un")
        void commitInvalide() {
            assertThatThrownBy(() -> new VersionDeLApplication("0.1.0", Optional.of("main"), Optional.empty()))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("« main »");
        }
    }

    @Nested
    @DisplayName("Note de livraison")
    class Note {

        @Test
        @DisplayName("garde ses références telles qu'à la lecture")
        void immuable() {
            List<String> references = new ArrayList<>(List.of("FONC-S08"));
            NoteDeLivraison note = new NoteDeLivraison(LE_17, "cd2ac48", "Événements de sécurité", references);
            references.add("FONC-S13");

            assertThat(note.references()).containsExactly("FONC-S08");
            assertThat(new NoteDeLivraison(LE_17, "cd2ac48", "Sans référence", List.of()).references()).isEmpty();
        }

        @Test
        @DisplayName("refuse une note sans date")
        void sansDate() {
            assertThatThrownBy(() -> new NoteDeLivraison(null, "cd2ac48", "Titre", List.of()))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("date");
        }

        @Test
        @DisplayName("refuse une note qui ne nomme pas de commit vérifiable")
        void sansCommit() {
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, null, "Titre", List.of()))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("commit");
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, "abc", "Titre", List.of()))
                    .isInstanceOf(LivraisonInvalide.class);
        }

        @Test
        @DisplayName("refuse une note sans titre")
        void sansTitre() {
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, "cd2ac48", null, List.of()))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("titre");
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, "cd2ac48", "  ", List.of()))
                    .isInstanceOf(LivraisonInvalide.class);
        }

        @Test
        @DisplayName("refuse des références absentes ou vides")
        void referencesVides() {
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, "cd2ac48", "Titre", null))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("références");
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, "cd2ac48", "Titre", Arrays.asList("US-1", null)))
                    .isInstanceOf(LivraisonInvalide.class);
            assertThatThrownBy(() -> new NoteDeLivraison(LE_17, "cd2ac48", "Titre", List.of(" ")))
                    .isInstanceOf(LivraisonInvalide.class);
        }
    }

    @Nested
    @DisplayName("Nouveautés")
    class Ensemble {

        @Test
        @DisplayName("présentent la livraison la plus récente d'abord, l'ordre du fichier entre deux du même jour")
        void plusRecenteDAbord() {
            Nouveautes nouveautes = new Nouveautes(VERSION, List.of(
                    note(LE_16, "aaaaaaa"), note(LE_17, "bbbbbbb"), note(LE_17, "ccccccc")));

            assertThat(nouveautes.version()).isEqualTo(VERSION);
            assertThat(nouveautes.notes()).extracting(NoteDeLivraison::commit)
                    .containsExactly("bbbbbbb", "ccccccc", "aaaaaaa");
        }

        @Test
        @DisplayName("refusent un même commit noté deux fois")
        void commitEnDouble() {
            assertThatThrownBy(() -> new Nouveautes(VERSION, List.of(note(LE_16, "aaaaaaa"), note(LE_17, "aaaaaaa"))))
                    .isInstanceOf(LivraisonInvalide.class).hasMessageContaining("aaaaaaa");
        }

        @Test
        @DisplayName("exigent une version et une liste de notes")
        void incompletes() {
            assertThatThrownBy(() -> new Nouveautes(null, List.of()))
                    .isInstanceOf(LivraisonInvalide.class);
            assertThatThrownBy(() -> new Nouveautes(VERSION, null))
                    .isInstanceOf(LivraisonInvalide.class);
        }
    }
}
