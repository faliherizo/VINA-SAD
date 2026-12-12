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
    @DisplayName("Consultation d'une tâche (US-632)")
    class ConsultationDeTache {

        private final java.util.UUID tache = java.util.UUID.fromString("c0000632-0000-4000-8000-000000000001");

        @Test
        void egalesSiMemeTacheEtMemePersonne() {
            var a = new ConsultationDeTacheJpa.Cle(tache, "inf.roy");
            var b = new ConsultationDeTacheJpa.Cle(tache, "inf.roy");
            assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isEqualTo(a);
            assertThat(new ConsultationDeTacheJpa.Cle()).isEqualTo(new ConsultationDeTacheJpa.Cle());
        }

        @Test
        void differentesSiAutreTacheOuAutrePersonne() {
            // Confondre deux personnes ferait tomber la pastille de l'une quand l'autre ouvre la tâche.
            var a = new ConsultationDeTacheJpa.Cle(tache, "inf.roy");
            assertThat(a).isNotEqualTo(new ConsultationDeTacheJpa.Cle(tache, "inf.cote"))
                    .isNotEqualTo(new ConsultationDeTacheJpa.Cle(java.util.UUID.randomUUID(), "inf.roy"))
                    .isNotEqualTo("inf.roy")
                    .isNotEqualTo(null);
        }
    }

    @Nested
    @DisplayName("Module d'un établissement (US-104)")
    class ModuleDuTenant {

        @Test
        void egalesSiMemeEtablissementEtMemeModule() {
            var a = new ModuleDuTenantJpa.Cle("SQ-GAS", "education");
            var b = new ModuleDuTenantJpa.Cle("SQ-GAS", "education");
            assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isEqualTo(a);
            assertThat(new ModuleDuTenantJpa.Cle()).isEqualTo(new ModuleDuTenantJpa.Cle());
        }

        @Test
        void differentesSiAutreEtablissementOuAutreModule() {
            // Une activation de la Gaspésie confondue avec celle du Bas-Saint-Laurent ouvrirait ou
            // fermerait des fonctions dans le mauvais établissement.
            var a = new ModuleDuTenantJpa.Cle("SQ-GAS", "education");
            assertThat(a).isNotEqualTo(new ModuleDuTenantJpa.Cle("SQ-BSL", "education"))
                    .isNotEqualTo(new ModuleDuTenantJpa.Cle("SQ-GAS", "usager"))
                    .isNotEqualTo("SQ-GAS/education")
                    .isNotEqualTo(null);
        }
    }

    @Nested
    @DisplayName("Valeur d'un paramètre")
    class Parametre {

        private static final java.time.Instant SAISIE = java.time.Instant.parse("2027-01-15T12:00:00Z");

        @Test
        void egalesSiQuatreComposantesIdentiques() {
            var a = new ParametreEtablissementJpa.Cle("SQ-GAS", "identite", "motDePasseLongueurMinimale", SAISIE);
            assertThat(a).isEqualTo(new ParametreEtablissementJpa.Cle("SQ-GAS", "identite", "motDePasseLongueurMinimale", SAISIE))
                    .hasSameHashCodeAs(new ParametreEtablissementJpa.Cle("SQ-GAS", "identite", "motDePasseLongueurMinimale", SAISIE));
            assertThat(new ParametreEtablissementJpa.Cle()).isEqualTo(new ParametreEtablissementJpa.Cle());
        }

        @Test
        void differentesSiUneComposanteDiffere() {
            // Deux saisies confondues effaceraient l'historique : la seconde passerait pour la première.
            var a = new ParametreEtablissementJpa.Cle("SQ-GAS", "identite", "m", SAISIE);
            assertThat(a).isNotEqualTo(new ParametreEtablissementJpa.Cle("SQ-BSL", "identite", "m", SAISIE))
                    .isNotEqualTo(new ParametreEtablissementJpa.Cle("SQ-GAS", "plateforme", "m", SAISIE))
                    .isNotEqualTo(new ParametreEtablissementJpa.Cle("SQ-GAS", "identite", "autre", SAISIE))
                    .isNotEqualTo(new ParametreEtablissementJpa.Cle("SQ-GAS", "identite", "m", SAISIE.plusSeconds(1)))
                    .isNotEqualTo("SQ-GAS/identite/m")
                    .isNotEqualTo(null);
        }
    }

    @Nested
    @DisplayName("Décision sur une autorisation d'IA")
    class DecisionIa {

        private static final java.util.UUID AUTORISATION = java.util.UUID.fromString("0000000c-0000-4000-8000-000000000001");
        private static final java.time.Instant SAISIE = java.time.Instant.parse("2027-01-15T12:00:00Z");

        @Test
        void egalesSiDeuxComposantesIdentiques() {
            assertThat(new DecisionAutorisationIaJpa.Cle(AUTORISATION, SAISIE))
                    .isEqualTo(new DecisionAutorisationIaJpa.Cle(AUTORISATION, SAISIE))
                    .hasSameHashCodeAs(new DecisionAutorisationIaJpa.Cle(AUTORISATION, SAISIE));
            assertThat(new DecisionAutorisationIaJpa.Cle()).isEqualTo(new DecisionAutorisationIaJpa.Cle());
        }

        @Test
        void differentesSiUneComposanteDiffere() {
            // Un retrait confondu avec une restriction de la même autorisation changerait ce qui est permis.
            var a = new DecisionAutorisationIaJpa.Cle(AUTORISATION, SAISIE);
            assertThat(a).isNotEqualTo(new DecisionAutorisationIaJpa.Cle(java.util.UUID.randomUUID(), SAISIE))
                    .isNotEqualTo(new DecisionAutorisationIaJpa.Cle(AUTORISATION, SAISIE.plusSeconds(1)))
                    .isNotEqualTo(AUTORISATION)
                    .isNotEqualTo(null);
        }
    }

    @Nested
    @DisplayName("Attribution d'un rôle")
    class Attribution {

        private static final java.util.UUID ROLE = java.util.UUID.fromString("0000000b-0000-4000-8000-000000000001");

        @Test
        void egalesSiTroisComposantesIdentiques() {
            var a = new AttributionRoleJpa.Cle("SQ-GAS", "inf.roy", ROLE);
            assertThat(a).isEqualTo(new AttributionRoleJpa.Cle("SQ-GAS", "inf.roy", ROLE))
                    .hasSameHashCodeAs(new AttributionRoleJpa.Cle("SQ-GAS", "inf.roy", ROLE));
            assertThat(new AttributionRoleJpa.Cle()).isEqualTo(new AttributionRoleJpa.Cle());
        }

        @Test
        void differentesSiUneComposanteDiffere() {
            // Confondre deux attributions donnerait les permissions d'un rôle à la mauvaise personne.
            var a = new AttributionRoleJpa.Cle("SQ-GAS", "inf.roy", ROLE);
            assertThat(a).isNotEqualTo(new AttributionRoleJpa.Cle("SQ-BSL", "inf.roy", ROLE))
                    .isNotEqualTo(new AttributionRoleJpa.Cle("SQ-GAS", "inf.ouellet", ROLE))
                    .isNotEqualTo(new AttributionRoleJpa.Cle("SQ-GAS", "inf.roy", java.util.UUID.randomUUID()))
                    .isNotEqualTo("SQ-GAS/inf.roy")
                    .isNotEqualTo(null);
        }
    }

    @Nested
    @DisplayName("Réglage d'un module")
    class Reglage {

        @Test
        void egalesSiTroisComposantesIdentiques() {
            var a = new ReglageDeModuleJpa.Cle("SQ-GAS", "ia-assistance", "moteur");
            assertThat(a).isEqualTo(new ReglageDeModuleJpa.Cle("SQ-GAS", "ia-assistance", "moteur"))
                    .hasSameHashCodeAs(new ReglageDeModuleJpa.Cle("SQ-GAS", "ia-assistance", "moteur"));
            assertThat(new ReglageDeModuleJpa.Cle()).isEqualTo(new ReglageDeModuleJpa.Cle());
        }

        @Test
        void differentesSiUneComposanteDiffere() {
            // Le réglage d'un établissement appliqué à un autre changerait son comportement sans
            // que personne ne l'ait décidé.
            var a = new ReglageDeModuleJpa.Cle("SQ-GAS", "ia-assistance", "moteur");
            assertThat(a).isNotEqualTo(new ReglageDeModuleJpa.Cle("SQ-BSL", "ia-assistance", "moteur"))
                    .isNotEqualTo(new ReglageDeModuleJpa.Cle("SQ-GAS", "rapports", "moteur"))
                    .isNotEqualTo(new ReglageDeModuleJpa.Cle("SQ-GAS", "ia-assistance", "autre"))
                    .isNotEqualTo("SQ-GAS/ia-assistance/moteur")
                    .isNotEqualTo(null);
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
