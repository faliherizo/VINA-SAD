package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La liste d'une clause {@code in} n'est jamais vide, et ne se modifie plus une fois rendue (US-609-h1). */
@DisplayName("Clause « in » jamais vide : un identifiant qui ne désigne rien remplace la liste vide")
class ClauseInJamaisVideTest {

    @Test
    @DisplayName("une liste vide devient l'identifiant nul, qu'aucune ligne ne porte")
    void listeVide() {
        assertThat(ClauseInJamaisVide.ouAucune(Set.of())).containsExactly(new UUID(0L, 0L));
    }

    @Test
    @DisplayName("une liste remplie est rendue telle quelle, en copie non modifiable")
    void listeRemplie() {
        UUID un = UUID.randomUUID();
        List<UUID> rendue = ClauseInJamaisVide.ouAucune(List.of(un));

        assertThat(rendue).containsExactly(un);
        assertThatThrownBy(() -> rendue.add(UUID.randomUUID())).isInstanceOf(UnsupportedOperationException.class);
    }
}
