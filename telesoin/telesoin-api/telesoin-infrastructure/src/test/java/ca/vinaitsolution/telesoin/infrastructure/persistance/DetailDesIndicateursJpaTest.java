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
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les gardes des sources JPA du détail des indicateurs (critère 11.2, ADR-0034, ADR-0220; ADR-0229), éprouvées avant
 * toute requête : la base n'est jamais interrogée pour un intervalle inconnu, une portée d'équipe vide ou une équipe
 * de ligne qui n'est pas un identifiant. Les requêtes elles-mêmes sont éprouvées sur PostgreSQL et SQL
 * Server ({@code ContratDesRapportsEtDesIndicateurs}).
 */
@DisplayName("Détail des indicateurs : gardes avant la requête")
class DetailDesIndicateursJpaTest {

    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(new IdentifiantEtablissement("X"));
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(7,
            Instant.parse("2026-11-19T00:00:00Z"));
    private static final Map<String, String> LIGNE = Map.of("service", "S", "territoire", "",
            "intervalle", "RECEPTION_ASSIGNATION", "equipe", "SANS_EQUIPE", "niveau", "URGENTE");

    /* Sans dépôt Spring Data : toute requête échouerait, ce qui prouve qu'aucune n'est partie. */
    private final DetailDesDelaisDesDemandesJpa delais = new DetailDesDelaisDesDemandesJpa(null);
    private final List<SourceDuDetail> bornees = List.of(delais, new DetailDeLActiviteCliniqueJpa(null),
            new DetailDeLAdhesionJpa(null), new DetailDesAlertesJpa(null));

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
    @DisplayName("une équipe de ligne qui n'est pas un identifiant ne désigne rien, sans interroger la base")
    void valeursInconnues() {
        PorteeDeLecture tout = PorteeDeLecture.toutLEtablissement();
        Map<String, String> sansValeur = new HashMap<>();
        sansValeur.put("equipe", null);

        assertThat(new DetailDeLActiviteCliniqueJpa(null).detail(CONTEXTE, PERIODE,
                Map.of("equipe", "pas-un-identifiant", "type_intervention", "VISITE"), tout)).isEmpty();
        assertThat(new DetailDeLActiviteCliniqueJpa(null).detail(CONTEXTE, PERIODE, sansValeur, tout)).isEmpty();
    }

    @Test
    @DisplayName("un identifiant se lit en minuscules comme en majuscules, mais seulement écrit en entier")
    void identifiantsDesLignes() {
        UUID equipe = UUID.fromString("0a1b2c3d-4e5f-6071-8293-a4b5c6d7e8f9");

        assertThat(LectureDuDetail.identifiant(equipe.toString())).contains(equipe);
        assertThat(LectureDuDetail.identifiant(equipe.toString().toUpperCase())).contains(equipe);
        assertThat(LectureDuDetail.identifiant("1-2-3-4-5")).as("forme abrégée").isEmpty();
        assertThat(LectureDuDetail.identifiant("pas-un-identifiant")).isEmpty();
        assertThat(LectureDuDetail.identifiant(null)).isEmpty();
        assertThat(LectureDuDetail.instant(null)).isEmpty();
        assertThat(LectureDuDetail.equipe(null)).isNull();
    }

    @Test
    @DisplayName("chaque source sert la déclaration de son rapport")
    void declarations() {
        assertThat(List.of(delais, new DetailDeLActiviteCliniqueJpa(null), new DetailDeLAdhesionJpa(null),
                new DetailDesAlertesJpa(null), new DetailDuParcJpa(null), new DetailDeLUtilisationJpa(null),
                new DetailDesUsagersEnAttente(null), new DetailDeLaDureeDeLAttente(null)))
                .extracting(source -> source.offert().type()).containsExactlyInAnyOrder(TypeRapport.values());
    }
}
