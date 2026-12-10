package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.application.questionnaire.RetirerUneVersion;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.StructurerUnFormulaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.EvaluationDuFormulaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Concepteur enrichi des formulaires (lot A3, ADR-0032) : sections et validations croisées, sources de
 * préremplissage, règle d'applicabilité, essai en bac à sable et retrait daté d'une version.
 */
@RestController
@RequestMapping("/api/questionnaires")
public class FormulairesEnrichisController {

    private final StructurerUnFormulaire structurer;
    private final CiblerUnFormulaire cibler;
    private final RetirerUneVersion retirer;
    private final FournisseurContexte fournisseurContexte;

    public FormulairesEnrichisController(StructurerUnFormulaire structurer, CiblerUnFormulaire cibler,
                                         RetirerUneVersion retirer, FournisseurContexte fournisseurContexte) {
        this.structurer = structurer;
        this.cibler = cibler;
        this.retirer = retirer;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeStructure(@Size(max = 50) List<QuestionnaireController.@Valid SectionSaisie> sections,
                                   @Size(max = 50) List<QuestionnaireController.@Valid ValidationSaisie> validations) {
    }

    public record DemandeEssai(@Size(max = 500) Map<String, @Size(max = 1024) String> reponses) {
    }

    public record DemandeRetrait(Instant effectifA, @NotBlank @Size(max = 500) String motif) {
    }

    /** L'essai : la version qui serait publiée, et ce que le serveur a évalué de la saisie d'exemple. */
    public record VueEssai(FormulairesController.VueFormulaire formulaire, LocalDate aujourdhui,
                           List<String> posees, Map<String, String> retenues, Map<String, Integer> occurrences,
                           List<VueAnomalie> anomalies) {
    }

    /**
     * Ce qui empêche d'enregistrer la saisie d'exemple, sous le champ en cause, avec le message français de
     * l'évaluateur : le contrat de l'essai reste celui d'avant US-604, où l'anomalie ne portait que son texte.
     */
    public record VueAnomalie(String cle, String nature, String code, String message) {

        static VueAnomalie de(EvaluationDuFormulaire.Anomalie anomalie) {
            return new VueAnomalie(anomalie.cle(), anomalie.nature(), anomalie.code(), anomalie.message());
        }
    }

    public record VueRetrait(String code, int numeroVersion, Instant effectifA, Instant consigneA, String auteur,
                             String motif) {
    }

    @GetMapping("/sources-de-preremplissage")
    public List<SourcesDuDossier.SourceDeclaree> sources(HttpServletRequest requete) {
        return structurer.sources(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/{code}/structure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void structurer(HttpServletRequest requete, @PathVariable String code,
                           @Valid @RequestBody DemandeStructure demande) {
        structurer.structurer(fournisseurContexte.depuis(requete), code,
                demande.sections() == null ? List.of() : demande.sections().stream()
                        .map(section -> new Section(section.code(), section.libelle(), section.repetable(),
                                section.maximum())).toList(),
                demande.validations() == null ? List.of() : demande.validations().stream()
                        .map(validation -> ValidationCroisee.depuis(validation.code(), validation.expression(),
                                validation.message(), validation.codeQuestion())).toList());
    }

    @GetMapping("/applicabilite/dimensions")
    public Map<String, List<DimensionsDeCiblage.Option>> dimensions(HttpServletRequest requete) {
        return cibler.dimensions(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/{code}/applicabilite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rendreApplicable(HttpServletRequest requete, @PathVariable String code,
                                 @Valid @RequestBody QuestionnaireController.ApplicabiliteSaisie demande) {
        cibler.rendreApplicable(fournisseurContexte.depuis(requete), code, new Applicabilite(demande.professions(),
                demande.roles(), demande.services(), demande.programmes(), demande.territoires(),
                demande.contextes()));
    }

    /** Essai en bac à sable (critère 4.10) : rien n'est enregistré, ni version ni fiche. */
    @PostMapping("/{code}/essai")
    public VueEssai essayer(HttpServletRequest requete, @PathVariable String code,
                            @Valid @RequestBody DemandeEssai demande) {
        StructurerUnFormulaire.Essai essai = structurer.essayer(fournisseurContexte.depuis(requete), code,
                demande.reponses() == null ? Map.of() : demande.reponses());
        EvaluationDuFormulaire evaluation = essai.evaluation();
        return new VueEssai(FormulairesController.versVue(essai.version()), essai.aujourdhui(), evaluation.posees(),
                evaluation.retenues(), evaluation.occurrences(),
                evaluation.anomalies().stream().map(VueAnomalie::de).toList());
    }

    @PostMapping("/{code}/versions/{numero}/retrait")
    @ResponseStatus(HttpStatus.CREATED)
    public VueRetrait retirer(HttpServletRequest requete, @PathVariable String code, @PathVariable int numero,
                              @Valid @RequestBody DemandeRetrait demande) {
        return versVue(retirer.retirer(fournisseurContexte.depuis(requete),
                new RetirerUneVersion.Commande(code, numero, demande.effectifA(), demande.motif())));
    }

    @GetMapping("/{code}/retraits")
    public List<VueRetrait> retraits(HttpServletRequest requete, @PathVariable String code) {
        return retirer.retraits(fournisseurContexte.depuis(requete), code).stream()
                .map(FormulairesEnrichisController::versVue).toList();
    }

    private static VueRetrait versVue(RetraitDeVersion retrait) {
        return new VueRetrait(retrait.code(), retrait.numeroVersion(), retrait.effectifA(), retrait.consigneA(),
                retrait.auteur(), retrait.motif());
    }
}
