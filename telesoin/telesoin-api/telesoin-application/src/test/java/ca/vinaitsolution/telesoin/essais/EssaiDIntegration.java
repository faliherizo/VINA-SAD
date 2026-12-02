package ca.vinaitsolution.telesoin.essais;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;

/**
 * Essai d'intégration : il démarre un conteneur (Testcontainers) ou un contexte Spring complet. La chaîne de livraison
 * l'exécute dans l'étape « intégration », répartie en tranches, et non avec les essais unitaires (ADR-0183).
 *
 * <p>Héritée : posée sur un socle ({@code SurPostgresReel}), elle vaut pour toutes ses sous-classes. Le classement
 * est vérifié par {@code CategoriesDesEssaisTest} : un essai qui démarre un conteneur ou un contexte Spring sans
 * cette marque fait échouer la construction.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@Tag(EssaiDIntegration.ETIQUETTE)
public @interface EssaiDIntegration {

    /** L'étiquette JUnit que Surefire filtre ({@code groups}, {@code excludedGroups}). */
    String ETIQUETTE = "integration";
}
