package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.MappedSuperclass;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0252 — une heure du jour persistée par JPA est liée telle quelle, sans passer par le fuseau de la JVM.
 *
 * <p>{@code hibernate.jdbc.time_zone: UTC} convertit par un calendrier UTC tout ce qui passe par {@code java.sql.Time}
 * ou {@code java.sql.Timestamp}. Une heure murale ({@code LocalTime}) en sortait décalée de l'écart entre UTC et le
 * fuseau de la JVM. Cet essai en fait une règle :
 *
 * <ul>
 *   <li>tout champ {@code LocalTime} d'une entité, d'un embarqué ou d'une superclasse mappée porte
 *       {@code @JdbcType(LocalTimeJdbcType.class)} : une entité ajoutée demain sans lui fait échouer l'essai;</li>
 *   <li>aucun de ces types n'a de champ dont la liaison n'a pas été tranchée par l'ADR ({@code LocalDateTime},
 *       {@code OffsetTime}, {@code java.sql.Time}, {@code java.sql.Timestamp}, {@code java.util.Date}) : le premier
 *       qui en aura besoin décidera de sa liaison et la prouvera sur les deux SGBD avant de lever ce refus.</li>
 * </ul>
 *
 * <p>Les dates ({@code LocalDate}) ne sont pas concernées : Hibernate les lie par {@code java.sql.Date} sans
 * calendrier, et {@code ContratDesHeuresMurales} le vérifie en base.
 */
@DisplayName("Une heure du jour persistée par JPA ne dépend pas du fuseau de la JVM (ADR-0252)")
class HeuresMuralesArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(emplacement -> !emplacement.contains("-tests.jar")
                    && !emplacement.contains("/test-classes/"))
            .importPackages("ca.vinaitsolution.telesoin");

    /** Types dont la liaison passerait par le fuseau de la JVM sous hibernate.jdbc.time_zone, et non tranchée. */
    private static final Set<Class<?>> LIAISONS_NON_TRANCHEES = Set.of(LocalDateTime.class, OffsetTime.class,
            java.sql.Time.class, java.sql.Timestamp.class, java.util.Date.class);

    private static Stream<JavaField> champsPersistes() {
        return CLASSES.stream()
                .filter(classe -> classe.isAnnotatedWith(Entity.class) || classe.isAnnotatedWith(Embeddable.class)
                        || classe.isAnnotatedWith(MappedSuperclass.class))
                .flatMap(classe -> classe.getFields().stream());
    }

    private static boolean lieTelQuel(JavaField champ) {
        return champ.tryGetAnnotationOfType(JdbcType.class.getName())
                .flatMap(annotation -> annotation.get("value"))
                .filter(JavaClass.class::isInstance)
                .map(valeur -> ((JavaClass) valeur).isEquivalentTo(LocalTimeJdbcType.class))
                .orElse(false);
    }

    private static String nom(JavaField champ) {
        return champ.getOwner().getSimpleName() + "." + champ.getName();
    }

    @Test
    @DisplayName("tout champ LocalTime d'une entité porte @JdbcType(LocalTimeJdbcType.class)")
    void heuresLieesTellesQuelles() {
        List<JavaField> heures = champsPersistes()
                .filter(champ -> champ.getRawType().isEquivalentTo(LocalTime.class)).toList();

        assertThat(heures).as("le périmètre n'est pas vide : réglage des rappels, horaires, interventions")
                .hasSizeGreaterThanOrEqualTo(10);
        assertThat(heures.stream().filter(champ -> !lieTelQuel(champ)).map(HeuresMuralesArchitectureTest::nom))
                .as("heures du jour liées par java.sql.Time, donc décalées du fuseau de la JVM").isEmpty();
    }

    @Test
    @DisplayName("aucune entité ne persiste un type temporel dont la liaison n'est pas tranchée")
    void aucuneLiaisonNonTranchee() {
        assertThat(champsPersistes()
                .filter(champ -> LIAISONS_NON_TRANCHEES.stream().anyMatch(champ.getRawType()::isEquivalentTo))
                .map(HeuresMuralesArchitectureTest::nom))
                .as("champs temporels à trancher dans l'ADR-0252 avant d'être persistés").isEmpty();
    }
}
