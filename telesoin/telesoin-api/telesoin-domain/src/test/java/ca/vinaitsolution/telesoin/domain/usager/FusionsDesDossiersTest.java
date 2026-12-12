package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 19.7, US-637 (ADR-0243) — la présentation des dossiers fusionnés et le réseau des fusions en vigueur. */
@DisplayName("Fusions des dossiers : présentation et réseau (US-637)")
class FusionsDesDossiersTest {

    private static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");
    private static final IdentifiantUsager A = new IdentifiantUsager(new UUID(0, 1));
    private static final IdentifiantUsager B = new IdentifiantUsager(new UUID(0, 2));
    private static final IdentifiantUsager C = new IdentifiantUsager(new UUID(0, 3));
    private static final IdentifiantUsager D = new IdentifiantUsager(new UUID(0, 4));

    private static DoublonDUsagers propose(IdentifiantUsager conserve, IdentifiantUsager verse) {
        return new DoublonDUsagers(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(), conserve, verse,
                DoublonDUsagers.Origine.FUSION_A40, Optional.empty(), LE, List.of());
    }

    private static DoublonDUsagers fusion(IdentifiantUsager conserve, IdentifiantUsager verse) {
        return propose(conserve, verse).fusionner("Même personne", "pilote", LE);
    }

    @Nested
    @DisplayName("Présentation")
    class Presentation {

        @Test
        @DisplayName("deux présentations, la redirection d'abord : leurs codes sont ceux du paramètre")
        void codes() {
            assertThat(PresentationDesFusions.codes()).containsExactly("redirection", "vue-regroupee");
            assertThat(PresentationDesFusions.deCode("vue-regroupee")).isEqualTo(PresentationDesFusions.VUE_REGROUPEE);
            assertThat(PresentationDesFusions.deCode("redirection")).isEqualTo(PresentationDesFusions.REDIRECTION);
        }

        @Test
        @DisplayName("un code inconnu est refusé, traduisible et nommé")
        void inconnue() {
            assertThatThrownBy(() -> PresentationDesFusions.deCode("fusion-physique"))
                    .isInstanceOf(PresentationDesFusionsInconnue.class).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« fusion-physique »")
                    .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                            .isEqualTo("refus.domaine.usager.presentation-des-fusions-inconnue"));
        }

        @Test
        @DisplayName("la vue regroupée non retenue se refuse sous sa clé")
        void vueNonRetenue() {
            assertThat(new VueRegroupeeNonRetenue().motif().orElseThrow().cle())
                    .isEqualTo("refus.domaine.usager.vue-regroupee-non-retenue");
            assertThat(new VueRegroupeeNonRetenue()).hasMessageContaining("dossier conservé");
        }
    }

    @Nested
    @DisplayName("Réseau")
    class Reseau {

        @Test
        @DisplayName("sans fusion, un dossier est son propre dossier conservé, et rien n'y est versé")
        void aucune() {
            ReseauDesFusions reseau = new ReseauDesFusions(null);

            assertThat(reseau.conserveDe(A)).isEqualTo(A);
            assertThat(reseau.estVerse(A)).isFalse();
            assertThat(reseau.versesDans(A)).isEmpty();
            assertThat(reseau.voisinsDe(A)).isEmpty();
        }

        @Test
        @DisplayName("seules comptent les fusions en vigueur : proposée, écartée ou annulée, rien n'est versé")
        void seulementFusionnees() {
            DoublonDUsagers annulee = fusion(A, B).annuler("Jumeaux", "pilote", LE);
            DoublonDUsagers ecarte = propose(A, C).ecarter("Deux personnes", "pilote", LE);
            ReseauDesFusions reseau = new ReseauDesFusions(List.of(annulee, ecarte, propose(A, D)));

            assertThat(reseau.fusions()).isEmpty();
            assertThat(reseau.estVerse(B)).isFalse();
            assertThat(reseau.versesDans(A)).isEmpty();
        }

        @Test
        @DisplayName("le dossier versé mène au dossier conservé, qui nomme ses versés")
        void directe() {
            ReseauDesFusions reseau = new ReseauDesFusions(List.of(fusion(A, B)));

            assertThat(reseau.conserveDe(B)).isEqualTo(A);
            assertThat(reseau.estVerse(B)).isTrue();
            assertThat(reseau.estVerse(A)).isFalse();
            assertThat(reseau.versesDans(A)).containsExactly(B);
            assertThat(reseau.voisinsDe(A)).containsExactly(B);
            assertThat(reseau.voisinsDe(B)).containsExactly(A);
        }

        @Test
        @DisplayName("un dossier versé dans un dossier versé mène au dernier conservé, qui les nomme tous")
        void enChaine() {
            DoublonDUsagers ab = fusion(A, B);
            ReseauDesFusions reseau = new ReseauDesFusions(List.of(ab, fusion(B, C), fusion(A, D), ab));

            assertThat(reseau.fusions()).hasSize(3);
            assertThat(reseau.conserveDe(C)).isEqualTo(A);
            assertThat(reseau.versesDans(A)).containsExactly(B, D, C);
            assertThat(reseau.versesDans(B)).containsExactly(C);
            assertThat(reseau.voisinsDe(B)).isEqualTo(Set.of(A, C));
        }

        @Test
        @DisplayName("une boucle, que rien ne devrait produire, s'arrête au premier dossier revu")
        void boucle() {
            ReseauDesFusions reseau = new ReseauDesFusions(List.of(fusion(A, B), fusion(B, A)));

            assertThat(reseau.conserveDe(B)).isIn(A, B);
            assertThat(reseau.versesDans(A)).containsExactly(B);
        }
    }
}
