package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les gardes du détail des délais (critère 11.2, ADR-0034), éprouvées avant toute requête : la base n'est
 * jamais interrogée pour un rapport sans détail, un intervalle inconnu, ou une portée d'équipe vide. La
 * requête elle-même est éprouvée sur PostgreSQL ({@code RapportsVuesEtDictionnairesSurPostgresTest}).
 */
@DisplayName("Détail des délais des demandes : gardes avant la requête")
class DetailDesRapportsJdbcTest {

    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(new IdentifiantEtablissement("X"));
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(7,
            Instant.parse("2026-11-19T00:00:00Z"));
    private static final Map<String, String> LIGNE = Map.of("service", "S", "territoire", "",
            "intervalle", "RECEPTION_ASSIGNATION");

    /** Sans gabarit JDBC : toute requête échouerait, ce qui prouve qu'aucune n'est partie. */
    private final DetailDesRapportsJdbc detail = new DetailDesRapportsJdbc(null, null);

    @Test
    @DisplayName("refuse un rapport qui n'offre pas de détail, et un intervalle inconnu")
    void refus() {
        DetailOffert parc = new DetailOffert(TypeRapport.PARC, List.of("famille"), List.of(), "/parc");
        DetailOffert delais = DetailOffert.exiger(TypeRapport.DELAIS_DES_DEMANDES);

        assertThatThrownBy(() -> detail.detail(CONTEXTE, parc, PERIODE, LIGNE, PorteeDeLecture.toutLEtablissement()))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("parc");
        assertThatThrownBy(() -> detail.detail(CONTEXTE, delais, PERIODE, Map.of("intervalle", "AU_HASARD"),
                PorteeDeLecture.toutLEtablissement())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("AU_HASARD");
    }

    @Test
    @DisplayName("une portée d'équipe vide ne voit rien, sans interroger la base")
    void porteeVide() {
        assertThat(detail.detail(CONTEXTE, DetailOffert.exiger(TypeRapport.DELAIS_DES_DEMANDES), PERIODE, LIGNE,
                PorteeDeLecture.equipes(Set.of()))).isEmpty();
    }
}
