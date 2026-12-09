package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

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
    @DisplayName("un moteur des routes absent devient un 503 qui laisse la main ouverte, sans nommer le réglage")
    void moteurDeRoutesIndisponible() {
        ProblemDetail probleme = gestionnaire.moteurDeRoutesIndisponible(new MoteurDeRoutesIndisponible(
                "Le moteur de routes « géocodeur » n'est pas configuré (telesoin.routes.geocodeur)."));

        assertThat(probleme.getStatus()).isEqualTo(503);
        assertThat(probleme.getTitle()).isEqualTo("Planification des routes indisponible");
        assertThat(probleme.getDetail()).contains("à la main").doesNotContain("telesoin.routes");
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

    @Test
    @DisplayName("TI-INFO-01 : argument illisible, corps non multipart, contrainte de la base — 400, 400, 409, sans "
            + "un mot de l'exception")
    void entreesHostilesSansPanne() {
        ProblemDetail argument = gestionnaire.argumentInvalide(
                new IllegalArgumentException("Invalid UUID string: ' OR '1'='1"));
        assertThat(argument.getStatus()).isEqualTo(400);
        assertThat(argument.getTitle()).isEqualTo("Requête invalide");
        assertThat(argument.getDetail()).isEqualTo("La requête est invalide.").doesNotContain("UUID");

        ProblemDetail multipart = gestionnaire.corpsNonMultipart(
                new org.springframework.web.multipart.MultipartException("Current request is not a multipart request"));
        assertThat(multipart.getStatus()).isEqualTo(400);
        assertThat(multipart.getDetail()).doesNotContain("multipart");

        ProblemDetail conflit = gestionnaire.conflit(new org.springframework.dao.DataIntegrityViolationException(
                "ERROR: duplicate key value violates unique constraint \"uq_valeur_referentiel_code\""));
        assertThat(conflit.getStatus()).isEqualTo(409);
        assertThat(conflit.getTitle()).isEqualTo("Conflit avec les données existantes");
        assertThat(conflit.getDetail()).doesNotContain("uq_").doesNotContain("ERROR").contains("Vérifiez la saisie");

        requeteEn("en");
        assertThat(gestionnaire.conflit(new org.springframework.dao.DataIntegrityViolationException("x")).getTitle())
                .isEqualTo("Conflict with existing data");
    }

    @AfterEach
    void sansRequete() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void requeteEn(String langue) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        if (langue != null) {
            requete.addHeader("Accept-Language", langue);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    }

    @Test
    @DisplayName("ADR-0121 : en anglais, les titres et les refus rédigés ici le sont en anglais, et le disent")
    void refusEnAnglais() {
        requeteEn("en-CA,en;q=0.9");

        ProblemDetail cadre = gestionnaire.accesRefuseParLeCadre(new AccessDeniedException("x"));
        assertThat(cadre.getTitle()).isEqualTo("Access denied");
        assertThat(cadre.getDetail()).isEqualTo("Your authorizations do not allow this operation.");
        assertThat(cadre.getProperties()).containsEntry("langue", "en");

        ProblemDetail fichier = gestionnaire.fichierTropGros(
                new org.springframework.web.multipart.MaxUploadSizeExceededException(1L));
        assertThat(fichier.getTitle()).isEqualTo("File too large");
        assertThat(fichier.getProperties()).containsEntry("langue", "en");
    }

    @Test
    @DisplayName("ADR-0121 : un refus du domaine garde son texte français, sous un titre traduit, et s'annonce en français")
    void refusDuDomaineEnAnglais() {
        requeteEn("en");

        ProblemDetail regle = gestionnaire.regleMetierViolee(new RegleMetierViolee("La date est passée."));
        assertThat(regle.getTitle()).isEqualTo("Business rule not met");
        assertThat(regle.getDetail()).isEqualTo("La date est passée.");
        assertThat(regle.getProperties()).containsEntry("langue", "fr");
        assertThat(gestionnaire.accesRefuse(new AccesRefuse("Non.")).getTitle()).isEqualTo("Access denied");
        assertThat(gestionnaire.ressourceIntrouvable(new RessourceIntrouvable("Absent.")).getTitle())
                .isEqualTo("Resource not found");
    }

    @Test
    @DisplayName("ADR-0121 : sans en-tête, ou dans une langue non livrée, le français; un corps vide de message reçoit le refus général")
    void langueParDefaut() throws NoSuchMethodException {
        requeteEn("es-MX");
        assertThat(gestionnaire.accesRefuseParLeCadre(new AccessDeniedException("x")).getTitle()).isEqualTo("Accès refusé");
        requeteEn(null);
        var resultat = new BeanPropertyBindingResult(new Object(), "demande");
        resultat.addError(new FieldError("demande", "nom", null));
        var parametre = new MethodParameter(GestionnaireErreursTest.class.getDeclaredMethod("langueParDefaut"), -1);

        ProblemDetail probleme = gestionnaire.corpsInvalide(new MethodArgumentNotValidException(parametre, resultat));

        assertThat(probleme.getTitle()).isEqualTo("Données invalides");
        assertThat(probleme.getDetail()).isEqualTo("La requête est invalide.");
        assertThat(probleme.getProperties()).containsEntry("langue", "fr");
    }

    @Test
    @DisplayName("ADR-0123 : un refus du domaine passé aux clés se traduit dans la langue demandée, et le dit")
    void refusDuDomaineParCle() {
        RegleMetierViolee refus = new RegleMetierViolee("refus.domaine.partage.identifiant-usager-obligatoire",
                "L'identifiant d'usager est obligatoire.");

        requeteEn("en-CA");
        ProblemDetail enAnglais = gestionnaire.regleMetierViolee(refus);
        assertThat(enAnglais.getDetail()).isEqualTo("The patient identifier is required.");
        assertThat(enAnglais.getProperties()).containsEntry("langue", "en");

        requeteEn("fr-CA");
        ProblemDetail enFrancais = gestionnaire.regleMetierViolee(refus);
        assertThat(enFrancais.getDetail()).isEqualTo("L'identifiant d'usager est obligatoire.");
        assertThat(enFrancais.getProperties()).containsEntry("langue", "fr");
    }

    @Test
    @DisplayName("ADR-0123 : les données citées prennent la forme de la langue; une clé non traduite reste en français")
    void refusDuDomaineAvecDonnees() {
        var catalogue = CatalogueDesLibelles.constituer(Map.of(
                LangueDeLibelle.FRANCAIS, Map.of(
                        new CleDeLibelle("refus.titre.introuvable"), "Introuvable",
                        new CleDeLibelle("refus.titre.acces-refuse"), "Refusé",
                        new CleDeLibelle("refus.domaine.essai.limite"),
                        "{{code}} : {{maximum}} au plus avant le {{jour}}.",
                        new CleDeLibelle("refus.domaine.essai.seul"), "Seul."),
                new LangueDeLibelle("en"), Map.of(
                        new CleDeLibelle("refus.domaine.essai.limite"),
                        "{{code}}: at most {{maximum}} before {{jour}}.")));
        GestionnaireErreurs traducteur = new GestionnaireErreurs(catalogue);
        requeteEn("en");

        ProblemDetail introuvable = traducteur.ressourceIntrouvable(new RessourceIntrouvable("refus.domaine.essai.limite",
                "{{code}} : {{maximum}} au plus avant le {{jour}}.",
                ParametreDeRefus.texte("code", "AB"),
                ParametreDeRefus.nombre("maximum", 1500),
                ParametreDeRefus.jour("jour", LocalDate.of(2026, 3, 9))));
        assertThat(introuvable.getDetail()).isEqualTo("AB: at most 1,500 before March 9, 2026.");
        assertThat(introuvable.getProperties()).containsEntry("langue", "en");

        ProblemDetail seul = traducteur.accesRefuse(new AccesRefuse("refus.domaine.essai.seul", "Seul."));
        assertThat(seul.getDetail()).isEqualTo("Seul.");
        assertThat(seul.getProperties()).containsEntry("langue", "fr");
    }
}
