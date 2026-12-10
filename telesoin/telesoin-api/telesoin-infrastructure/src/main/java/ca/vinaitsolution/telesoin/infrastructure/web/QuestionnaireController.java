package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Éditeur de questionnaires (section 8 et 10.3 de l'avis).
 *
 * <p>Même forme que l'éditeur de protocoles : un brouillon librement modifiable, puis une
 * publication qui fige une version. Les réponses déjà recueillies demeurent attachées à la version
 * qui leur a été présentée.
 */
@RestController
@RequestMapping("/api/questionnaires")
public class QuestionnaireController {

    private final RedigerQuestionnaire redigerQuestionnaire;
    private final FournisseurContexte fournisseurContexte;
    /** Critère 1.2 (ADR-0123) : les types de question dans la langue demandée. */
    private final LibellesDesValeurs valeurs;
    /** Le nom de chaque référentiel, que le pilote lit à la place de sa clé. */
    private final TraductionDesLibelles traduction;

    public QuestionnaireController(RedigerQuestionnaire redigerQuestionnaire,
                                   FournisseurContexte fournisseurContexte,
                                   LibellesDesValeurs valeurs, TraductionDesLibelles traduction) {
        this.redigerQuestionnaire = redigerQuestionnaire;
        this.fournisseurContexte = fournisseurContexte;
        this.valeurs = valeurs;
        this.traduction = traduction;
    }

    /** Un référentiel dont un champ peut tirer ses options : sa clé, que le serveur retient, et son nom. */
    public record ReferentielUtilisable(String type, String libelle) {
    }

    public record DemandeCreation(@NotBlank String code, @NotBlank String titre) {
    }

    public record OptionSaisie(@NotBlank String code, @NotBlank String libelle) {
    }

    /** Condition d'affichage saisie par l'auteur : « ne poser que si … ». */
    public record ConditionSaisie(@NotBlank String codeQuestion, List<String> valeursAttendues) {
    }

    /**
     * Question saisie ou relue. Les quatre derniers champs viennent du lot A3 (ADR-0032) et sont
     * facultatifs : section, condition et calcul déclaratifs (langage d'expressions), source de
     * préremplissage au catalogue.
     */
    public record QuestionSaisie(@NotBlank String code, @NotBlank String libelle, String aide,
                                 @NotNull TypeQuestion type, List<OptionSaisie> choix,
                                 boolean obligatoire, ConditionSaisie condition,
                                 @Size(max = 64) String section, @Size(max = 500) String afficherSi,
                                 @Size(max = 500) String calcul, @Size(max = 64) String source) {
    }

    public record SectionSaisie(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 200) String libelle,
                                boolean repetable, int maximum) {
    }

    public record ValidationSaisie(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 500) String expression,
                                   @NotBlank @Size(max = 300) String message, @NotBlank @Size(max = 64) String codeQuestion) {
    }

    /** Règle d'applicabilité (critère 4.9) : par dimension, les codes nommés; vide, rien n'est restreint. */
    public record ApplicabiliteSaisie(Set<@Size(max = 64) String> professions, Set<@Size(max = 64) String> roles,
                                      Set<@Size(max = 64) String> services, Set<@Size(max = 64) String> programmes,
                                      Set<@Size(max = 64) String> territoires, Set<@Size(max = 64) String> contextes) {
    }

    public record DemandeRedaction(@NotBlank String titre, List<QuestionSaisie> questions) {
    }

    public record VueBrouillon(String code, String titre, String modifiePar, Instant modifieA,
                               List<QuestionSaisie> questions, Destination destination, List<SectionSaisie> sections,
                               List<ValidationSaisie> validations, ApplicabiliteSaisie applicabilite) {
    }

    public record VueVersion(int numeroVersion, String titre, Instant entreeEnVigueur,
                             int nombreDeQuestions, Destination destination) {
    }

    public record DemandeDestination(@NotNull Destination destination) {
    }

    public record DemandeChampReferentiel(@NotBlank String codeQuestion, @NotBlank String libelle,
                                          @NotBlank String typeDeReferentiel, boolean obligatoire) {
    }

    public record VueTypeQuestion(String code, String libelle, boolean exigeDesChoix) {
    }

    /** Types offerts au pilote, avec leur libellé : l'écran n'a pas à les recopier. */
    @GetMapping("/types-de-question")
    public List<VueTypeQuestion> typesDeQuestion(HttpServletRequest requete) {
        return redigerQuestionnaire.typesDeQuestion(contexte(requete)).stream()
                .map(type -> new VueTypeQuestion(type.name(), valeurs.libelle(type, type.libelle()),
                        type.exigeDesChoix()))
                .toList();
    }

    public record VueSerie(String code, String titre, String intention, int nombreDeQuestions,
                           List<QuestionSaisie> questions) {
    }

    /**
     * Catalogue des séries prêtes à l'emploi.
     *
     * <p>Chaque série expose son <strong>intention</strong> — ce qu'elle cherche à repérer — plutôt
     * qu'un simple titre. C'est la seule information qui permette à un pilote de choisir entre deux
     * séries sans les lire ligne à ligne.
     */
    /**
     * Provenances déclarées.
     *
     * <p>Lisible par l'intervenante : c'est elle qui présente l'instrument, et savoir s'il s'agit
     * d'une échelle validée ou d'un questionnaire maison change la façon d'en lire les réponses.
     */
    @GetMapping("/provenances")
    public List<RedigerQuestionnaire.VueProvenance> provenances(HttpServletRequest requete) {
        return redigerQuestionnaire.provenances(contexte(requete));
    }

    @PutMapping("/{code}/provenance")
    public RedigerQuestionnaire.VueProvenance declarerLaProvenance(
            HttpServletRequest requete, @PathVariable String code,
            @Valid @RequestBody DemandeProvenance corps) {
        return redigerQuestionnaire.declarerLaProvenance(contexte(requete),
                new RedigerQuestionnaire.CommandeProvenance(code, corps.licence(), corps.source(),
                        corps.reference()));
    }

    @PostMapping("/{code}/provenance/droit-d-usage")
    public RedigerQuestionnaire.VueProvenance confirmerLeDroitDUsage(HttpServletRequest requete,
                                                                     @PathVariable String code) {
        return redigerQuestionnaire.confirmerLeDroitDUsage(contexte(requete), code);
    }

    @DeleteMapping("/{code}/provenance/droit-d-usage")
    public RedigerQuestionnaire.VueProvenance retirerLeDroitDUsage(HttpServletRequest requete,
                                                                    @PathVariable String code) {
        return redigerQuestionnaire.retirerLeDroitDUsage(contexte(requete), code);
    }

    /** Le détenteur n'est exigé que pour un instrument sous licence — le domaine tranche. */
    public record DemandeProvenance(@NotNull Licence licence, String source, String reference) {
    }

    @GetMapping("/series")
    public List<VueSerie> series(HttpServletRequest requete) {
        return redigerQuestionnaire.series(contexte(requete)).stream()
                .map(serie -> new VueSerie(serie.codeSuggere(), serie.titre(), serie.intention(),
                        serie.questions().size(),
                        serie.questions().stream().map(QuestionnaireController::versSaisie).toList()))
                .toList();
    }

    @PostMapping("/{code}/series/{codeSerie}")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse insererUneSerie(HttpServletRequest requete,
                                                         @PathVariable String code,
                                                         @PathVariable String codeSerie) {
        int ajoutees = redigerQuestionnaire.insererUneSerie(contexte(requete), code, codeSerie);
        return new EspaceUsagerController.Accuse(String.valueOf(ajoutees),
                ajoutees == 0
                        ? "Aucune question ajoutée : toutes portaient un code déjà présent."
                        : "%d question(s) ajoutée(s) au brouillon.".formatted(ajoutees));
    }

    @GetMapping
    public Page<VueBrouillon> lister(HttpServletRequest requete,
                                     @RequestParam(required = false) Integer page,
                                     @RequestParam(required = false) Integer taille) {
        return redigerQuestionnaire.lister(contexte(requete), Pagination.de(page, taille))
                .transformer(QuestionnaireController::versVue);
    }

    @GetMapping("/{code}")
    public VueBrouillon consulter(HttpServletRequest requete, @PathVariable String code) {
        return versVue(redigerQuestionnaire.consulter(contexte(requete), code));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse creer(HttpServletRequest requete,
                                               @Valid @RequestBody DemandeCreation demande) {
        String code = redigerQuestionnaire.creer(contexte(requete),
                new RedigerQuestionnaire.CommandeCreation(demande.code(), demande.titre()));
        return new EspaceUsagerController.Accuse(code, "Brouillon de questionnaire créé.");
    }

    @PutMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enregistrer(HttpServletRequest requete, @PathVariable String code,
                            @Valid @RequestBody DemandeRedaction demande) {
        List<Question> questions = demande.questions() == null ? List.of()
                : demande.questions().stream().map(QuestionnaireController::versQuestion).toList();

        redigerQuestionnaire.enregistrer(contexte(requete),
                new RedigerQuestionnaire.CommandeRedaction(code, demande.titre(), questions));
    }

    /** US-608 : un brouillon jamais publié s'abandonne; publié, il prépare la version suivante (422). */
    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void abandonner(HttpServletRequest requete, @PathVariable String code) {
        redigerQuestionnaire.abandonner(contexte(requete), code);
    }

    @PostMapping("/{code}/publication")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse publier(HttpServletRequest requete,
                                                 @PathVariable String code) {
        int numero = redigerQuestionnaire.publier(contexte(requete), code);
        return new EspaceUsagerController.Accuse(String.valueOf(numero),
                "Version %d publiée. Les réponses déjà recueillies restent sur leur version."
                        .formatted(numero));
    }

    /** DYN-07 : référentiels dont un champ peut tirer ses options. */
    @GetMapping("/referentiels")
    public List<ReferentielUtilisable> referentielsUtilisables(HttpServletRequest requete) {
        return redigerQuestionnaire.referentielsUtilisables(contexte(requete)).stream()
                .map(type -> new ReferentielUtilisable(type,
                        traduction.traduire("referentiel." + type + ".libelle").orElse(type)))
                .toList();
    }

    /** DYN-07 : à qui la prochaine version publiée sera destinée. */
    @PutMapping("/{code}/destination")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void destiner(HttpServletRequest requete, @PathVariable String code,
                         @Valid @RequestBody DemandeDestination demande) {
        redigerQuestionnaire.destiner(contexte(requete), code, demande.destination());
    }

    /** DYN-07 : question à choix unique dont les options sont copiées d'un référentiel. */
    @PostMapping("/{code}/champs-referentiel")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse insererUnReferentiel(HttpServletRequest requete,
                                                              @PathVariable String code,
                                                              @Valid @RequestBody DemandeChampReferentiel demande) {
        int options = redigerQuestionnaire.insererUnReferentiel(contexte(requete), code,
                new RedigerQuestionnaire.ChampReferentiel(demande.codeQuestion(), demande.libelle(),
                        demande.typeDeReferentiel(), demande.obligatoire()));
        return new EspaceUsagerController.Accuse(String.valueOf(options),
                "Question ajoutée avec %d option(s) tirée(s) du référentiel.".formatted(options));
    }

    @GetMapping("/{code}/versions")
    public List<VueVersion> versions(HttpServletRequest requete, @PathVariable String code) {
        return redigerQuestionnaire.versions(contexte(requete), code).stream()
                .map(QuestionnaireController::versVueVersion).toList();
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }

    private static Question versQuestion(QuestionSaisie saisie) {
        Question question = new Question(saisie.code(), saisie.libelle(), saisie.aide(), saisie.type(),
                saisie.choix() == null ? List.of()
                        : saisie.choix().stream()
                                .map(option -> new Choix(option.code(), option.libelle())).toList(),
                saisie.obligatoire(), null, ProprietesDuChamp.depuis(saisie.section(), saisie.afficherSi(),
                        saisie.calcul(), saisie.source()));

        if (saisie.condition() == null) {
            return question;
        }
        // La validation du parcours — question antérieure, option existante — appartient au
        // domaine : elle est refaite au moment où le brouillon est reconstitué, quel que soit le
        // chemin par lequel la question est arrivée.
        return question.conditionnee(new ConditionAffichage(saisie.condition().codeQuestion(),
                new java.util.LinkedHashSet<>(saisie.condition().valeursAttendues() == null
                        ? List.of() : saisie.condition().valeursAttendues())));
    }

    static QuestionSaisie versSaisie(Question question) {
        return new QuestionSaisie(question.code(), question.libelle(), question.aide(),
                question.type(),
                question.choix().stream()
                        .map(choix -> new OptionSaisie(choix.code(), choix.libelle())).toList(),
                question.obligatoire(),
                question.conditionEventuelle()
                        .map(condition -> new ConditionSaisie(condition.codeQuestion(),
                                List.copyOf(condition.valeursAttendues())))
                        .orElse(null),
                question.proprietes().section(), texte(question.proprietes().afficherSi()),
                texte(question.proprietes().calcul()), question.proprietes().source());
    }

    private static String texte(Expression expression) {
        return expression == null ? null : expression.source();
    }

    static SectionSaisie versSaisie(Section section) {
        return new SectionSaisie(section.code(), section.libelle(), section.repetable(), section.maximum());
    }

    static ValidationSaisie versSaisie(ValidationCroisee validation) {
        return new ValidationSaisie(validation.code(), validation.expression().source(), validation.message(),
                validation.codeQuestion());
    }

    static ApplicabiliteSaisie versSaisie(Applicabilite applicabilite) {
        return new ApplicabiliteSaisie(applicabilite.professions(), applicabilite.roles(), applicabilite.services(),
                applicabilite.programmes(), applicabilite.territoires(), applicabilite.contextes());
    }

    private static VueBrouillon versVue(BrouillonQuestionnaire brouillon) {
        return new VueBrouillon(brouillon.code(), brouillon.titre(), brouillon.modifiePar(),
                brouillon.modifieA(),
                brouillon.questions().stream().map(QuestionnaireController::versSaisie).toList(),
                brouillon.destination(),
                brouillon.sections().stream().map(QuestionnaireController::versSaisie).toList(),
                brouillon.validations().stream().map(QuestionnaireController::versSaisie).toList(),
                versSaisie(brouillon.applicabilite()));
    }

    private static VueVersion versVueVersion(VersionQuestionnaire version) {
        return new VueVersion(version.numeroVersion(), version.titre(), version.entreeEnVigueur(),
                version.questions().size(), version.destination());
    }
}
