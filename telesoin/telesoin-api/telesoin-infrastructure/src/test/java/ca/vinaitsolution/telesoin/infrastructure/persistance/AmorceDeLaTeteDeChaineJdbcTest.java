package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

@DisplayName("Amorce de la tête de chaîne du journal (ADR-0013, ADR-0267)")
class AmorceDeLaTeteDeChaineJdbcTest {

    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private final DialecteSql dialecte = mock(DialecteSql.class);
    private final AmorceDeLaTeteDeChaineJdbc amorce = new AmorceDeLaTeteDeChaineJdbc(jdbc, dialecte);

    @Test
    @DisplayName("l'upsert du dialecte reçoit l'établissement et l'empreinte d'origine")
    void amorce() {
        when(dialecte.upsert(any())).thenReturn("upsert");

        amorce.amorcer("ETAB-A", "origine");

        verify(jdbc).update(eq("upsert"), argThat((SqlParameterSource parametres) ->
                "ETAB-A".equals(parametres.getValue("etablissement"))
                        && "origine".equals(parametres.getValue("origine"))));
    }

    @Test
    @DisplayName("la clé heurtée par un premier acte simultané (Oracle) vaut amorce faite")
    void amorceeParUnActeSimultane() {
        when(dialecte.upsert(any())).thenReturn("upsert");
        when(jdbc.update(anyString(), any(MapSqlParameterSource.class)))
                .thenThrow(new DuplicateKeyException("ORA-00001"));

        assertThatCode(() -> amorce.amorcer("ETAB-A", "origine")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("toute autre violation d'intégrité remonte")
    void autreViolation() {
        when(dialecte.upsert(any())).thenReturn("upsert");
        when(jdbc.update(anyString(), any(MapSqlParameterSource.class)))
                .thenThrow(new DataIntegrityViolationException("ORA-01400"));

        assertThatThrownBy(() -> amorce.amorcer("ETAB-A", "origine"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
