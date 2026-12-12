package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;

/**
 * Identifiants et clés composites des entités du lot h-2 (US-609-h2, ADR-0229) : l'identifiant que Spring Data voit
 * est celui de la colonne {@code identifiant}; Hibernate range et retrouve une ligne par sa clé composite, qui doit
 * valoir par ses seules composantes. La relecture et les factories, elles, sont éprouvées par les suites de contrat
 * sur les deux SGBD.
 */
@DisplayName("Entités JPA de la documentation clinique : identifiant, clés composites")
class EntitesDeLaDocumentationCliniqueJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();

    private static final List<Supplier<? extends Persistable<UUID>>> A_IDENTIFIANT = List.of(
            AddendaDeNoteJpa::new, BrouillonDeNoteJpa::new, CiblageDuTypeDePlanJpa::new, CorrectionDeFicheJpa::new,
            GabaritDeNoteJpa::new, GabaritDePlanJpa::new, PlanDInterventionJpa::new, RegleDeConsignationJpa::new,
            RetraitDeGabaritDeNoteJpa::new, RetraitDeQuestionnaireJpa::new, SaisieEnCoursJpa::new,
            VersionDuPlanJpa::new);

    @Test
    @DisplayName("chaque entité à identifiant attribué rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        for (Supplier<? extends Persistable<UUID>> neuve : A_IDENTIFIANT) {
            Persistable<UUID> ligne = neuve.get();
            Field cle = ligne.getClass().getDeclaredField("identifiant");
            cle.setAccessible(true);
            cle.set(ligne, UN);

            assertThat(ligne.getId()).as(ligne.getClass().getSimpleName()).isEqualTo(UN);
        }
    }

    @Test
    @DisplayName("la clé d'un code de ciblage vaut par son ciblage, sa dimension et son code")
    void cleDUnCodeDeCiblage() {
        CodeDeCiblageJpa.Cle cle = new CodeDeCiblageJpa.Cle(UN, "professions", "INF");

        assertThat(cle).isEqualTo(new CodeDeCiblageJpa.Cle(UN, "professions", "INF"))
                .hasSameHashCodeAs(new CodeDeCiblageJpa.Cle(UN, "professions", "INF"))
                .isNotEqualTo(new CodeDeCiblageJpa.Cle(DEUX, "professions", "INF"))
                .isNotEqualTo(new CodeDeCiblageJpa.Cle(UN, "roles", "INF"))
                .isNotEqualTo(new CodeDeCiblageJpa.Cle(UN, "professions", "TS"))
                .isNotEqualTo(new CodeDeCiblageJpa.Cle())
                .isNotEqualTo("INF");
        assertThat(new CodeDeCiblageJpa(UN, "A", "professions", "INF").getId()).isEqualTo(cle);
    }

    @Test
    @DisplayName("la clé d'un champ de règle vaut par sa règle et son champ d'exercice")
    void cleDUnChampDeRegle() {
        ChampDeRegleDeConsignationJpa.Cle cle = new ChampDeRegleDeConsignationJpa.Cle(UN, DEUX);

        assertThat(cle).isEqualTo(new ChampDeRegleDeConsignationJpa.Cle(UN, DEUX))
                .hasSameHashCodeAs(new ChampDeRegleDeConsignationJpa.Cle(UN, DEUX))
                .isNotEqualTo(new ChampDeRegleDeConsignationJpa.Cle(DEUX, DEUX))
                .isNotEqualTo(new ChampDeRegleDeConsignationJpa.Cle(UN, UN))
                .isNotEqualTo(new ChampDeRegleDeConsignationJpa.Cle())
                .isNotEqualTo(UN);
        assertThat(new ChampDeRegleDeConsignationJpa().getId()).isEqualTo(new ChampDeRegleDeConsignationJpa.Cle());
    }

    @Test
    @DisplayName("le rang dans une version vaut par sa version et son rang")
    void rangDansLaVersion() {
        RangDansLaVersion rang = new RangDansLaVersion(UN, 1);

        assertThat(rang).isEqualTo(new RangDansLaVersion(UN, 1))
                .hasSameHashCodeAs(new RangDansLaVersion(UN, 1))
                .isNotEqualTo(new RangDansLaVersion(DEUX, 1))
                .isNotEqualTo(new RangDansLaVersion(UN, 2))
                .isNotEqualTo(new RangDansLaVersion())
                .isNotEqualTo(UN);
        assertThat(new ElementDuPlanJpa().getId()).isEqualTo(new RangDansLaVersion());
        assertThat(new InscriptionDuPlanJpa().getId()).isEqualTo(new RangDansLaVersion());
    }

    @Test
    @DisplayName("la clé d'un responsable vaut par sa version, son élément et son rang")
    void cleDUnResponsable() {
        ResponsableDuPlanJpa.Cle cle = new ResponsableDuPlanJpa.Cle(UN, DEUX, 1);

        assertThat(cle).isEqualTo(new ResponsableDuPlanJpa.Cle(UN, DEUX, 1))
                .hasSameHashCodeAs(new ResponsableDuPlanJpa.Cle(UN, DEUX, 1))
                .isNotEqualTo(new ResponsableDuPlanJpa.Cle(DEUX, DEUX, 1))
                .isNotEqualTo(new ResponsableDuPlanJpa.Cle(UN, UN, 1))
                .isNotEqualTo(new ResponsableDuPlanJpa.Cle(UN, DEUX, 2))
                .isNotEqualTo(new ResponsableDuPlanJpa.Cle())
                .isNotEqualTo(UN);
        assertThat(new ResponsableDuPlanJpa().getId()).isEqualTo(new ResponsableDuPlanJpa.Cle());
    }
}
