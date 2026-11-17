package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Clés composites des entités cloisonnées.
 *
 * <p>Hibernate se sert de {@code equals}/{@code hashCode} pour retrouver une entité dans son cache
 * de premier niveau. Si deux clés qui ne diffèrent que par l'établissement étaient égales, la
 * lecture d'un établissement pourrait rendre la ligne d'un autre : l'établissement fait donc
 * partie de l'identité, et c'est la décision que ces essais protègent.
 */
@DisplayName("Clés composites cloisonnées par établissement")
class ClesCompositesTest {

    @Nested
    @DisplayName("Provenance d'un questionnaire")
    class Provenance {

        @Test
        void egalesSiMemeEtablissementEtMemeCode() {
            var a = new ProvenanceQuestionnaireJpa.Cle("SQ-GAS", "KCCQ");
            var b = new ProvenanceQuestionnaireJpa.Cle("SQ-GAS", "KCCQ");
            assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isEqualTo(a);
            assertThat(a.getEtablissement()).isEqualTo("SQ-GAS");
            assertThat(a.getCode()).isEqualTo("KCCQ");
        }

        @Test
        void differentesSiAutreEtablissementOuAutreCode() {
            var a = new ProvenanceQuestionnaireJpa.Cle("SQ-GAS", "KCCQ");
            assertThat(a).isNotEqualTo(new ProvenanceQuestionnaireJpa.Cle("SQ-BSL", "KCCQ"))
                    .isNotEqualTo(new ProvenanceQuestionnaireJpa.Cle("SQ-GAS", "AUTRE"))
                    .isNotEqualTo("SQ-GAS/KCCQ")
                    .isNotEqualTo(null);
        }

        @Test
        void mutateursUtilisesParHibernate() {
            var cle = new ProvenanceQuestionnaireJpa.Cle();
            cle.setEtablissement("SQ-BSL");
            cle.setCode("Q1");
            assertThat(cle).isEqualTo(new ProvenanceQuestionnaireJpa.Cle("SQ-BSL", "Q1"));
        }
    }

    @Nested
    @DisplayName("Fiche éducative versionnée")
    class Fiche {

        @Test
        void egalesSiTroisComposantesIdentiques() {
            var a = new FicheEducativeJpa.Cle("MPOC-1", 2, "SQ-GAS");
            var b = new FicheEducativeJpa.Cle("MPOC-1", 2, "SQ-GAS");
            assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isEqualTo(a);
            assertThat(new FicheEducativeJpa.Cle()).isEqualTo(new FicheEducativeJpa.Cle());
        }

        @Test
        void differentesSurChaqueComposante() {
            var a = new FicheEducativeJpa.Cle("MPOC-1", 2, "SQ-GAS");
            assertThat(a).isNotEqualTo(new FicheEducativeJpa.Cle("MPOC-1", 2, "SQ-BSL"))
                    .isNotEqualTo(new FicheEducativeJpa.Cle("MPOC-1", 3, "SQ-GAS"))
                    .isNotEqualTo(new FicheEducativeJpa.Cle("MPOC-2", 2, "SQ-GAS"))
                    .isNotEqualTo("MPOC-1")
                    .isNotEqualTo(null);
        }
    }

    @Nested
    @DisplayName("Territoire")
    class Territoires {

        @Test
        void egalesSiMemeCodeEtMemeEtablissement() {
            var a = new TerritoireJpa.Cle("RIMOUSKI", "SQ-BSL");
            assertThat(a).isEqualTo(new TerritoireJpa.Cle("RIMOUSKI", "SQ-BSL"))
                    .hasSameHashCodeAs(new TerritoireJpa.Cle("RIMOUSKI", "SQ-BSL"))
                    .isEqualTo(a);
            assertThat(new TerritoireJpa.Cle()).isEqualTo(new TerritoireJpa.Cle());
        }

        @Test
        void differentesSiAutreEtablissementOuAutreCode() {
            var a = new TerritoireJpa.Cle("RIMOUSKI", "SQ-BSL");
            assertThat(a).isNotEqualTo(new TerritoireJpa.Cle("RIMOUSKI", "SQ-GAS"))
                    .isNotEqualTo(new TerritoireJpa.Cle("MATANE", "SQ-BSL"))
                    .isNotEqualTo("RIMOUSKI")
                    .isNotEqualTo(null);
        }
    }
}
