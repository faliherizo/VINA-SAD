package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.application.signature.SourceDeDocuments;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-653 (ADR-0273) — tout type de document signable a sa règle d'horodatage. Ajouter une source de documents sans
 * décider si elle s'horodate se découvrirait sinon à la première signature, en production.
 */
@DisplayName("US-653 — chaque type de document signable a sa règle d'horodatage (ADR-0273)")
class HorodatageDesDocumentsArchitectureTest {

    @Test
    @DisplayName("chaque type que déclare une source de documents a été analysé")
    void typesAnalyses() throws IllegalAccessException {
        List<TypeDeDocument> types = new ArrayList<>();
        for (JavaClass source : new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("ca.vinaitsolution.telesoin.application")) {
            if (source.isAssignableTo(SourceDeDocuments.class) && !source.isInterface()) {
                // Une source peut être une classe interne : ses types sont les constantes de la classe qui la porte.
                List<TypeDeDocument> declares = types(source.reflect().getNestHost());
                assertThat(declares).as("%s nomme ses types en constantes", source.getSimpleName()).isNotEmpty();
                types.addAll(declares);
            }
        }

        assertThat(types).extracting(TypeDeDocument::code).contains("version-de-plan", "fiche-de-formulaire",
                "note-d-intervention", "addenda-de-note");
        assertThat(types).allSatisfy(type -> assertThatCode(() -> DocumentAHorodater.duType(type))
                .doesNotThrowAnyException());
    }

    private static List<TypeDeDocument> types(Class<?> source) throws IllegalAccessException {
        List<TypeDeDocument> types = new ArrayList<>();
        for (Field champ : Arrays.stream(source.getFields()).filter(champ -> champ.getType() == TypeDeDocument.class)
                .toList()) {
            types.add((TypeDeDocument) champ.get(null));
        }
        return types;
    }
}
