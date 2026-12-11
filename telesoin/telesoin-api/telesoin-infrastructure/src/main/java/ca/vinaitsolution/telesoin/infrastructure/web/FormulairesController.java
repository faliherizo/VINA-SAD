package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Formulaires de l'intervenant (DYN-07) : ceux qu'il peut remplir, leur saisie au sujet d'un usager,
 * et les fiches déjà remplies, relues avec la version qui les a recueillies.
 */
@RestController
@RequestMapping("/api/formulaires")
public class FormulairesController {

    private final RemplirUnFormulaire remplirUnFormulaire;
    private final FournisseurContexte fournisseurContexte;

    public FormulairesController(RemplirUnFormulaire remplirUnFormulaire, FournisseurContexte fournisseurContexte) {
        this.remplirUnFormulaire = remplirUnFormulaire;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le formulaire tel qu'un rendu générique le présente : questions, options et conditions. */
    public record VueFormulaire(String code, int numeroVersion, String titre,
                                List<QuestionnaireController.QuestionSaisie> questions,
                                List<QuestionnaireController.SectionSaisie> sections,
                                List<QuestionnaireController.ValidationSaisie> validations) {
    }

    public record DemandeSaisie(Map<String, String> reponses) {
    }

    @GetMapping
    public List<VueFormulaire> offerts(HttpServletRequest requete) {
        return remplirUnFormulaire.offerts(fournisseurContexte.depuis(requete)).stream()
                .map(FormulairesController::versVue).toList();
    }

    @PostMapping("/{code}/usagers/{usager}")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse remplir(HttpServletRequest requete, @PathVariable String code,
                                                 @PathVariable UUID usager,
                                                 @Valid @RequestBody DemandeSaisie demande) {
        UUID fiche = remplirUnFormulaire.remplir(fournisseurContexte.depuis(requete), new RemplirUnFormulaire.Commande(
                new IdentifiantUsager(usager), code, demande.reponses() == null ? Map.of() : demande.reponses()));
        return new EspaceUsagerController.Accuse(fiche.toString(), "Fiche enregistrée.");
    }

    @GetMapping("/usagers/{usager}/fiches")
    public List<RemplirUnFormulaire.VueFiche> fiches(HttpServletRequest requete, @PathVariable UUID usager) {
        return remplirUnFormulaire.fiches(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager));
    }

    /**
     * La version qui a recueilli la fiche, même retirée ou remplacée depuis : l'écran y remplit la correction
     * (Devis 4.6, US-620).
     */
    @GetMapping("/usagers/{usager}/fiches/{fiche}/version")
    public VueFormulaire versionDeLaFiche(HttpServletRequest requete, @PathVariable UUID usager,
                                          @PathVariable UUID fiche) {
        return versVue(remplirUnFormulaire.versionDeLaFiche(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(usager), fiche));
    }

    /**
     * Les réponses qui corrigent une fiche, et pourquoi (Devis 4.6, 4.7) : la règle du formulaire dit si
     * le motif est exigé.
     */
    public record DemandeCorrection(@NotNull Map<String, String> reponses, @Size(max = 512) String motif) {
    }

    /** Corrige une fiche par une fiche nouvelle, liée à l'originale qui reste lisible (Devis 4.6). */
    @PostMapping("/usagers/{usager}/fiches/{fiche}/correction")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse corriger(HttpServletRequest requete, @PathVariable UUID usager,
                                                  @PathVariable UUID fiche,
                                                  @Valid @RequestBody DemandeCorrection demande) {
        UUID corrective = remplirUnFormulaire.corriger(fournisseurContexte.depuis(requete),
                new RemplirUnFormulaire.Correction(new IdentifiantUsager(usager), fiche, demande.reponses(),
                        demande.motif()));
        return new EspaceUsagerController.Accuse(corrective.toString(),
                "Fiche corrigée. La fiche d'origine demeure lisible.");
    }

    static VueFormulaire versVue(VersionQuestionnaire version) {
        return new VueFormulaire(version.code(), version.numeroVersion(), version.titre(),
                version.questions().stream().map(QuestionnaireController::versSaisie).toList(),
                version.sections().stream().map(QuestionnaireController::versSaisie).toList(),
                version.validations().stream().map(QuestionnaireController::versSaisie).toList());
    }
}
