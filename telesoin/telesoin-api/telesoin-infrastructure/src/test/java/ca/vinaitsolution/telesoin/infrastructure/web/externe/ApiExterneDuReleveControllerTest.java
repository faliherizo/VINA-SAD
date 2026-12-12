package ca.vinaitsolution.telesoin.infrastructure.web.externe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.DemandeDeReleve;
import ca.vinaitsolution.telesoin.infrastructure.web.PointDeReleveDesHoraires;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

@DisplayName("API externe v1, relevé des horaires : la façade transmet la demande telle quelle (17.6, ADR-0231)")
class ApiExterneDuReleveControllerTest {

    private final PointDeReleveDesHoraires point = mock(PointDeReleveDesHoraires.class);
    private final ApiExterneDuReleveController api = new ApiExterneDuReleveController(point);

    @Test
    @DisplayName("JSON, CSV et schéma passent au point de relevé, fenêtre et page comprises")
    void delegation() {
        LocalDate du = LocalDate.of(2026, 12, 11);
        LocalDate au = LocalDate.of(2026, 12, 26);
        DemandeDeReleve demande = new DemandeDeReleve(du, au, 2, 500);
        ReleveDesHoraires releve = mock(ReleveDesHoraires.class);
        ResponseEntity<String> csv = ResponseEntity.ok("csv");
        ResponseEntity<String> schema = ResponseEntity.ok("schema");
        when(point.json(demande)).thenReturn(releve);
        when(point.csv(demande)).thenReturn(csv);
        when(point.schema()).thenReturn(schema);

        assertThat(api.json(du, au, 2, 500)).isSameAs(releve);
        assertThat(api.csv(du, au, 2, 500)).isSameAs(csv);
        assertThat(api.schema()).isSameAs(schema);
    }
}
