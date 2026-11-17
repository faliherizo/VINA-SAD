package ca.vinaitsolution.telesoin.domain.cyclevie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Cycle de vie configurable (DYN-08, ADR-0011)")
class DefinitionDeCycleDeVieTest {

    private static final String P = "module.objets.gerer";
    private static final Instant T0 = Instant.parse("2027-01-01T00:00:00Z");

    private static final EtatDuCycle OUVERTE = new EtatDuCycle("OUVERTE", "Ouverte", "OUVERT");
    private static final EtatDuCycle CLOSE = new EtatDuCycle("CLOSE", "Close", "CLOS");
    private static final EtatDuCycle EN_ATTENTE = new EtatDuCycle("EN_ATTENTE", "En attente", "SUSPENDU");
    private static final TransitionDuCycle CLORE = new TransitionDuCycle("CLORE", "Clore", "OUVERTE", "CLOSE", P, false);

    private static final DefinitionDeCycleDeVie.Contenu SIMPLE =
            new DefinitionDeCycleDeVie.Contenu("OUVERTE", List.of(OUVERTE, CLOSE), List.of(CLORE));

    private static final ObjetACycleDeVie OBJET =
            new ObjetACycleDeVie("objet", Set.of("OUVERT", "CLOS", "SUSPENDU"), Set.of("CLOS"), "OUVERT", SIMPLE);

    private static DefinitionDeCycleDeVie publier(DefinitionDeCycleDeVie.Contenu contenu) {
        return DefinitionDeCycleDeVie.publier(OBJET, contenu,
                new DefinitionDeCycleDeVie.Publication(2, "admin", T0, P::equals));
    }

    private static DefinitionDeCycleDeVie.Contenu avec(List<EtatDuCycle> etats, TransitionDuCycle... transitions) {
        return new DefinitionDeCycleDeVie.Contenu("OUVERTE", etats, List.of(transitions));
    }

    @Test
    @DisplayName("un cycle valide se publie; l'état initial, les états et les transitions se relisent")
    void publication() {
        DefinitionDeCycleDeVie cycle = publier(avec(List.of(OUVERTE, EN_ATTENTE, CLOSE), CLORE,
                new TransitionDuCycle("ATTENDRE", "Mettre en attente", "OUVERTE", "EN_ATTENTE", P, true),
                new TransitionDuCycle("CLORE", "Clore", "EN_ATTENTE", "CLOSE", P, false)));

        assertThat(cycle.version()).isEqualTo(2);
        assertThat(cycle.etatInitial()).isEqualTo(OUVERTE);
        assertThat(cycle.offertes("OUVERTE", P::equals)).extracting(TransitionDuCycle::code)
                .containsExactly("CLORE", "ATTENDRE");
        assertThat(cycle.offertes("OUVERTE", permission -> false)).isEmpty();
        assertThat(cycle.transition("CLORE", "EN_ATTENTE").de()).isEqualTo("EN_ATTENTE");
        assertThat(PositionDansLeCycle.initiale(cycle)).isEqualTo(new PositionDansLeCycle("OUVERTE", 2));
        assertThat(OBJET.estTerminale("CLOS")).isTrue();
    }

    @Test
    @DisplayName("une transition absente ou un état inconnu se refusent en nommant l'état")
    void transitionInconnue() {
        DefinitionDeCycleDeVie cycle = publier(SIMPLE);
        assertThatThrownBy(() -> cycle.transition("ROUVRIR", "CLOSE")).isInstanceOf(CycleDeVieInvalide.class)
                .hasMessageContaining("depuis « Close »");
        assertThatThrownBy(() -> cycle.transition("ATTENDRE", "OUVERTE")).isInstanceOf(CycleDeVieInvalide.class);
        assertThatThrownBy(() -> cycle.etat("INCONNU")).hasMessageContaining("n'existe pas dans la version 2");
    }

    @Nested
    @DisplayName("la publication refuse, avec la raison")
    class Refus {

        @Test
        @DisplayName("des codes en double, d'état ou de transition depuis un même état")
        void doublons() {
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, OUVERTE, CLOSE), CLORE)))
                    .hasMessageContaining("Deux états portent le code « OUVERTE »");
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, CLOSE), CLORE, CLORE)))
                    .hasMessageContaining("part deux fois de « OUVERTE »");
        }

        @Test
        @DisplayName("une nature inconnue, ou aucune nature terminale")
        void natures() {
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, new EtatDuCycle("CLOSE", "Close", "FINI")), CLORE)))
                    .hasMessageContaining("« FINI »").hasMessageContaining("CLOS, OUVERT, SUSPENDU");
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, EN_ATTENTE),
                    new TransitionDuCycle("ATTENDRE", "Attendre", "OUVERTE", "EN_ATTENTE", P, false),
                    new TransitionDuCycle("REPRENDRE", "Reprendre", "EN_ATTENTE", "OUVERTE", P, false))))
                    .hasMessageContaining("Au moins un état doit clore");
        }

        @Test
        @DisplayName("un état initial absent ou de la mauvaise nature")
        void etatInitial() {
            assertThatThrownBy(() -> publier(new DefinitionDeCycleDeVie.Contenu("NULLE", List.of(OUVERTE, CLOSE),
                    List.of(CLORE)))).hasMessageContaining("L'état initial doit être l'un des états");
            assertThatThrownBy(() -> publier(new DefinitionDeCycleDeVie.Contenu("EN_ATTENTE",
                    List.of(OUVERTE, EN_ATTENTE, CLOSE), List.of(CLORE))))
                    .hasMessageContaining("de nature « OUVERT »");
        }

        @Test
        @DisplayName("une transition vers ou depuis un état inconnu, depuis un état terminal, sans permission déclarée")
        void transitions() {
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, CLOSE), CLORE,
                    new TransitionDuCycle("X", "X", "OUVERTE", "AILLEURS", P, false))))
                    .hasMessageContaining("relie des états inconnus");
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, CLOSE), CLORE,
                    new TransitionDuCycle("X", "X", "INCONNU", "CLOSE", P, false))))
                    .hasMessageContaining("relie des états inconnus");
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, CLOSE), CLORE,
                    new TransitionDuCycle("ROUVRIR", "Rouvrir", "CLOSE", "OUVERTE", P, false))))
                    .hasMessageContaining("« Close » clôt le cycle");
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, CLOSE),
                    new TransitionDuCycle("CLORE", "Clore", "OUVERTE", "CLOSE", "autre.chose.faire", false))))
                    .hasMessageContaining("n'est déclarée par aucun module");
        }

        @Test
        @DisplayName("un état inatteignable, ou un état non terminal sans sortie")
        void accessibilite() {
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, EN_ATTENTE, CLOSE), CLORE)))
                    .hasMessageContaining("« En attente » est inatteignable");
            assertThatThrownBy(() -> publier(avec(List.of(OUVERTE, EN_ATTENTE, CLOSE), CLORE,
                    new TransitionDuCycle("ATTENDRE", "Attendre", "OUVERTE", "EN_ATTENTE", P, false))))
                    .hasMessageContaining("« En attente » ne clôt pas le cycle mais n'a aucune sortie");
        }

        @Test
        @DisplayName("les éléments mal formés : codes, libellés, natures, permission, boucle, version")
        void forme() {
            assertThatThrownBy(() -> new EtatDuCycle("minuscule", "X", "OUVERT")).hasMessageContaining("Code d'état invalide");
            assertThatThrownBy(() -> new EtatDuCycle(null, "X", "OUVERT")).isInstanceOf(CycleDeVieInvalide.class);
            assertThatThrownBy(() -> new EtatDuCycle("A", " ", "OUVERT")).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new EtatDuCycle("A", null, "OUVERT")).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new EtatDuCycle("A", "A", " ")).hasMessageContaining("nature");
            assertThatThrownBy(() -> new EtatDuCycle("A", "A", null)).hasMessageContaining("nature");
            assertThat(new EtatDuCycle("A", "  À faire ", "OUVERT").libelle()).isEqualTo("À faire");
            assertThatThrownBy(() -> new TransitionDuCycle("T", null, "A", "B", P, false)).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new TransitionDuCycle("T", " ", "A", "B", P, false)).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new TransitionDuCycle("T", "T", "A", "A", P, false)).hasMessageContaining("distincts");
            assertThatThrownBy(() -> new TransitionDuCycle("T", "T", null, "A", P, false)).hasMessageContaining("distincts");
            assertThatThrownBy(() -> new TransitionDuCycle("T", "T", "A", null, P, false)).hasMessageContaining("distincts");
            assertThatThrownBy(() -> new TransitionDuCycle("T", "T", "A", "B", " ", false)).hasMessageContaining("permission");
            assertThatThrownBy(() -> new TransitionDuCycle("T", "T", "A", "B", null, false)).hasMessageContaining("permission");
            assertThat(new TransitionDuCycle("T", " Valider ", "A", "B", P, true).libelle()).isEqualTo("Valider");
            assertThatThrownBy(() -> new PositionDansLeCycle("A", 0)).hasMessageContaining("version publiée");
            assertThatThrownBy(() -> new DefinitionDeCycleDeVie("o", 0, SIMPLE, "a", T0)).hasMessageContaining("numéro");
            assertThatThrownBy(() -> new DefinitionDeCycleDeVie("o", 1, null, "a", T0)).isInstanceOf(CycleDeVieInvalide.class);
            assertThatThrownBy(() -> new DefinitionDeCycleDeVie("o", 1, SIMPLE, null, T0)).isInstanceOf(CycleDeVieInvalide.class);
            assertThatThrownBy(() -> new DefinitionDeCycleDeVie("o", 1, SIMPLE, "a", null)).isInstanceOf(CycleDeVieInvalide.class);
        }

        @Test
        @DisplayName("un objet aux natures incohérentes")
        void objetIncoherent() {
            assertThatThrownBy(() -> new ObjetACycleDeVie("o", Set.of("OUVERT", "CLOS"), Set.of("AUTRE"), "OUVERT", SIMPLE))
                    .hasMessageContaining("incohérentes");
            assertThatThrownBy(() -> new ObjetACycleDeVie("o", Set.of("OUVERT", "CLOS"), Set.of("CLOS"), "AUTRE", SIMPLE))
                    .hasMessageContaining("incohérentes");
            assertThatThrownBy(() -> new ObjetACycleDeVie("o", Set.of("OUVERT", "CLOS"), Set.of("OUVERT"), "OUVERT", SIMPLE))
                    .hasMessageContaining("incohérentes");
            assertThat(OBJET.naturesTriees()).containsExactly("CLOS", "OUVERT", "SUSPENDU");
        }
    }
}
