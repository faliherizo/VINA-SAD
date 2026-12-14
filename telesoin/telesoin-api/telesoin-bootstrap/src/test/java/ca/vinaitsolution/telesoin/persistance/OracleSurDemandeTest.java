package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Les essais Oracle ne s'exécutent que demandés (US-609-i-1, ADR-0260). */
@DisplayName("Essais Oracle sur demande seulement")
class OracleSurDemandeTest {

    @ParameterizedTest
    @ValueSource(strings = {"oracle", " Oracle ", "sqlserver,oracle", "integration, ORACLE"})
    @DisplayName("le groupe d'Oracle est nommé, seul ou parmi d'autres, casse et blancs ignorés")
    void demande(String groupes) {
        assertThat(OracleSurDemande.demande(groupes)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "sqlserver", "integration", "oracle23", "oracle-free"})
    @DisplayName("absent, vide, ou un autre groupe : non demandé")
    void nonDemande(String groupes) {
        assertThat(OracleSurDemande.demande(groupes)).isFalse();
    }

    @Test
    @DisplayName("la condition lit la ligne de commande : non demandé, ignoré; demandé, exécuté")
    void condition() {
        String avant = System.getProperty(OracleSurDemande.PROPRIETE);
        try {
            System.clearProperty(OracleSurDemande.PROPRIETE);
            assertThat(new OracleSurDemande().evaluateExecutionCondition(null).isDisabled()).isTrue();

            System.setProperty(OracleSurDemande.PROPRIETE, "integration,oracle");
            assertThat(new OracleSurDemande().evaluateExecutionCondition(null).isDisabled()).isFalse();
        } finally {
            if (avant == null) {
                System.clearProperty(OracleSurDemande.PROPRIETE);
            } else {
                System.setProperty(OracleSurDemande.PROPRIETE, avant);
            }
        }
    }
}
