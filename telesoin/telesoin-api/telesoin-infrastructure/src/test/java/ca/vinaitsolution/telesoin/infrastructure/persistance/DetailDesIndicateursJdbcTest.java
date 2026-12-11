package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les gardes des sources JDBC du détail des indicateurs (critère 11.2, ADR-0034 et ADR-0220), éprouvées avant toute
 * requête : la base n'est jamais interrogée pour un intervalle inconnu ou une portée d'équipe vide. Les requêtes
 * elles-mêmes sont éprouvées sur PostgreSQL ({@code RapportsVuesEtDictionnairesSurPostgresTest},
 * {@code DetailDesIndicateursSurPostgresTest}).
 */
@DisplayName("Détail des indicateurs : gardes avant la requête")
class DetailDesIndicateursJdbcTest {

    private static final DialectePostgres POSTGRES = new DialectePostgres();

    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(new IdentifiantEtablissement("X"));
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(7,
            Instant.parse("2026-11-19T00:00:00Z"));
    private static final Map<String, String> LIGNE = Map.of("service", "S", "territoire", "",
            "intervalle", "RECEPTION_ASSIGNATION");

    /* Sans gabarit JDBC : toute requête échouerait, ce qui prouve qu'aucune n'est partie. */
    private final DetailDesDelaisDesDemandesJdbc delais = new DetailDesDelaisDesDemandesJdbc(null, POSTGRES);
    private final List<SourceDuDetail> bornees = List.of(delais, new DetailDeLActiviteCliniqueJdbc(null, POSTGRES),
            new DetailDeLAdhesionJdbc(null, POSTGRES), new DetailDesAlertesJdbc(null, POSTGRES));

    @Test
    @DisplayName("refuse un intervalle inconnu")
    void intervalleInconnu() {
        assertThatThrownBy(() -> delais.detail(CONTEXTE, PERIODE, Map.of("intervalle", "AU_HASARD"),
                PorteeDeLecture.toutLEtablissement())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("AU_HASARD");
    }

    @Test
    @DisplayName("une portée d'équipe vide ne voit rien, sans interroger la base")
    void porteeVide() {
        assertThat(bornees).allSatisfy(source -> assertThat(source.detail(CONTEXTE, PERIODE, LIGNE,
                PorteeDeLecture.equipes(Set.of()))).isEmpty());
    }

    @Test
    @DisplayName("chaque source sert la déclaration de son rapport")
    void declarations() {
        assertThat(List.of(delais, new DetailDeLActiviteCliniqueJdbc(null, POSTGRES), new DetailDeLAdhesionJdbc(null, POSTGRES),
                new DetailDesAlertesJdbc(null, POSTGRES), new DetailDuParcJdbc(null, POSTGRES), new DetailDeLUtilisationJdbc(null, POSTGRES),
                new DetailDesUsagersEnAttente(null), new DetailDeLaDureeDeLAttente(null)))
                .extracting(source -> source.offert().type()).containsExactlyInAnyOrder(TypeRapport.values());
    }
}
