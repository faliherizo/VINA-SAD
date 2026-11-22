package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;

/**
 * Traduction des erreurs en réponses HTTP.
 *
 * <p>Ce qui est protégé : le statut et le message disent à la personne quoi faire, sans exposer
 * le détail interne — un refus du cadre de sécurité ne dit pas quelle règle a refusé.
 */
@DisplayName("Gestionnaire des erreurs HTTP")
class GestionnaireErreursTest {

    private final GestionnaireErreurs gestionnaire = new GestionnaireErreurs();

    @Test
    @DisplayName("un refus du cadre de sécurité devient un 403 sans détail interne")
    void accesRefuse() {
        ProblemDetail probleme = gestionnaire.accesRefuseParLeCadre(
                new AccessDeniedException("règle interne : expression SpEL hasRole(...)"));

        assertThat(probleme.getStatus()).isEqualTo(403);
        assertThat(probleme.getDetail()).doesNotContain("SpEL").contains("habilitations");
    }

    @Test
    @DisplayName("un contenu dont la clé a été détruite devient un 410 : il a existé, illisible à dessein (ADR-0060)")
    void cleDetruite() {
        ProblemDetail probleme = gestionnaire.cleDetruite(
                new ca.vinaitsolution.telesoin.domain.cles.CleDetruite("La clé de l'établissement SQ-AT a été détruite."));

        assertThat(probleme.getStatus()).isEqualTo(410);
        assertThat(probleme.getTitle()).isEqualTo("Contenu détruit");
        assertThat(probleme.getDetail()).contains("SQ-AT");
    }

    @Test
    @DisplayName("une aide à l'interprétation indisponible devient un 503 qui dit quoi faire")
    void interpretationIndisponible() {
        ProblemDetail probleme = gestionnaire.interpretationIndisponible(
                new InterpretationIndisponible("Le rédacteur distant n'a pas répondu."));

        assertThat(probleme.getStatus()).isEqualTo(503);
        assertThat(probleme.getDetail()).startsWith("Le rédacteur distant n'a pas répondu.")
                .contains("réessayer").contains("dossier reste consultable");
    }

    @Test
    @DisplayName("une erreur globale de corps est rangée sous « requête », un champ sous son nom")
    void erreurGlobaleEtErreurDeChamp() throws NoSuchMethodException {
        var resultat = new BeanPropertyBindingResult(new Object(), "demande");
        resultat.addError(new ObjectError("demande", "Les dates sont incohérentes."));
        resultat.addError(new FieldError("demande", "nom", "Le nom est obligatoire."));
        var parametre = new MethodParameter(
                GestionnaireErreursTest.class.getDeclaredMethod("erreurGlobaleEtErreurDeChamp"), -1);

        ProblemDetail probleme = gestionnaire.corpsInvalide(
                new MethodArgumentNotValidException(parametre, resultat));

        assertThat(probleme.getStatus()).isEqualTo(400);
        assertThat(probleme.getProperties()).extractingByKey("champs")
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("requête", "Les dates sont incohérentes.")
                .containsEntry("nom", "Le nom est obligatoire.");
    }

    @Test
    @DisplayName("un fichier au-delà du plafond global devient un 413 qui dit que c'est la taille")
    void fichierTropGros() {
        ProblemDetail probleme = gestionnaire.fichierTropGros(
                new org.springframework.web.multipart.MaxUploadSizeExceededException(9_437_184L));

        assertThat(probleme.getStatus()).isEqualTo(413);
        assertThat(probleme.getDetail()).contains("taille permise");
    }
}
