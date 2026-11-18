package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Un document de modèle illisible ou impossible à écrire est une panne, non une absence : elle
 * remonte, au lieu de laisser croire qu'un modèle n'existe pas ou qu'il a été enregistré.
 */
@DisplayName("Dépôt des modèles : documents illisibles (DYN-06)")
class DepotModelesJpaTest {

    private static final class JsonRefuse extends JsonProcessingException {
        JsonRefuse() {
            super("document refusé");
        }
    }

    private final Repositories.ModeleParametrageRepository modeles = mock(Repositories.ModeleParametrageRepository.class);
    private final Repositories.RapportApplicationModeleRepository rapports =
            mock(Repositories.RapportApplicationModeleRepository.class);
    private final ObjectMapper json = mock(ObjectMapper.class);
    private final DepotModelesJpa depot = new DepotModelesJpa(modeles, rapports, json);

    @Test
    @DisplayName("un modèle qui ne s'écrit pas en JSON fait échouer l'enregistrement")
    void ecritureImpossible() throws Exception {
        when(json.writeValueAsString(any())).thenThrow(new JsonRefuse());

        assertThatThrownBy(() -> depot.enregistrer(new ModeleDeParametrage("est", "Est", List.of(), List.of(), List.of(), List.of(), List.of(),
                "exploitation", Instant.EPOCH))).isInstanceOf(UncheckedIOException.class);
    }

    @Test
    @DisplayName("un document stocké illisible fait échouer la lecture")
    void lectureImpossible() throws Exception {
        when(modeles.findById("est")).thenReturn(Optional.of(
                new ModeleParametrageJpa("est", "Est", "{corrompu", "exploitation", Instant.EPOCH)));
        when(json.readValue("{corrompu", ModeleDeParametrage.class)).thenThrow(new JsonRefuse());

        assertThatThrownBy(() -> depot.parCode("est")).isInstanceOf(UncheckedIOException.class);
    }
}
