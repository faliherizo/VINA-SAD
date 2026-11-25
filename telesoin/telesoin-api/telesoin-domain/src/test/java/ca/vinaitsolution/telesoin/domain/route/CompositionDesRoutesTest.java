package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.1 (ADR-0119) : profession et prestataire externe dans la composition des routes. */
@DisplayName("Composition des routes (critère 6.1, ADR-0119)")
class CompositionDesRoutesTest {

    private static final IdentifiantValeur INFIRMIERE = new IdentifiantValeur(new UUID(1, 1));
    private static final IdentifiantValeur AUXILIAIRE = new IdentifiantValeur(new UUID(1, 2));
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(2, 1));
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(2, 2));
    private static final IdentifiantValeur PANSEMENT = new IdentifiantValeur(new UUID(3, 1));
    private static final CompositionDesRoutes.Categorie INTERNE_INFIRMIERE =
            new CompositionDesRoutes.Categorie(Optional.of(INFIRMIERE), false);
    private static final CompositionDesRoutes.Categorie EXTERNE = new CompositionDesRoutes.Categorie(null, true);

    @Test
    @DisplayName("éteinte, la composition laisse tout comme avant")
    void libre() {
        CompositionDesRoutes libre = CompositionDesRoutes.LIBRE;
        assertThat(libre.admet(EXTERNE)).isTrue();
        assertThat(libre.competencesDe(Set.of(PANSEMENT), INTERNE_INFIRMIERE)).containsExactly(PANSEMENT);
        assertThat(libre.exigencesDe(Set.of(), SOINS)).isEmpty();
        assertThat(new CompositionDesRoutes(false, false, null).professionsParService()).isEmpty();
        assertThat(EXTERNE.profession()).isEmpty();
    }

    @Test
    @DisplayName("un service réservé devient une exigence que seule sa profession porte")
    void parProfession() {
        CompositionDesRoutes regle = new CompositionDesRoutes(true, false, Map.of(SOINS, Set.of(INFIRMIERE)));
        assertThat(regle.exigencesDe(Set.of(PANSEMENT), SOINS)).containsExactlyInAnyOrder(PANSEMENT, SOINS);
        assertThat(regle.exigencesDe(Set.of(), AIDE)).as("service ouvert à tous").isEmpty();
        assertThat(regle.competencesDe(Set.of(PANSEMENT), INTERNE_INFIRMIERE)).containsExactlyInAnyOrder(PANSEMENT, SOINS);
        assertThat(regle.competencesDe(Set.of(), new CompositionDesRoutes.Categorie(Optional.of(AUXILIAIRE), false)))
                .isEmpty();
        assertThat(regle.competencesDe(Set.of(), CompositionDesRoutes.Categorie.INCONNUE)).isEmpty();
        assertThat(regle.admet(EXTERNE)).isTrue();
    }

    @Test
    @DisplayName("les prestataires externes sont écartés si l'établissement le règle")
    void sansExternes() {
        CompositionDesRoutes regle = new CompositionDesRoutes(false, true, Map.of());
        assertThat(regle.admet(EXTERNE)).isFalse();
        assertThat(regle.admet(INTERNE_INFIRMIERE)).isTrue();
    }
}
