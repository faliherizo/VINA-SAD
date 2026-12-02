package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.AssignationRefusee;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.planification.GererLesCompetences;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.Writer;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Planification des interventions, contrôles à l'assignation et agenda unifié (critères 5.2, 5.3 et 5.8
 * du Devis, ADR-0040). Les droits et la portée d'équipe se décident dans les cas d'utilisation; les
 * saisies se valident dans le domaine, qui dit quoi corriger. Les heures sont locales à l'établissement.
 *
 * <p>Une assignation en conflit répond <strong>409</strong> si ses conflits ne sont que des avertissements
 * — la même requête, avec un motif, les accepte — et <strong>422</strong> si l'un d'eux la bloque; dans
 * les deux cas, la réponse énumère les conflits en toutes lettres.
 */
@RestController
@RequestMapping("/api/planification")
public class PlanificationController {

    private final ConsulterLAgenda agenda;
    private final PlanifierLesInterventions planifier;
    private final AssignerLesIntervenants assigner;
    private final GererLesCompetences competences;
    private final FournisseurContexte fournisseurContexte;

    public PlanificationController(ConsulterLAgenda agenda, PlanifierLesInterventions planifier,
                                   AssignerLesIntervenants assigner, GererLesCompetences competences,
                                   FournisseurContexte fournisseurContexte) {
        this.agenda = agenda;
        this.planifier = planifier;
        this.assigner = assigner;
        this.competences = competences;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeMotif(String motif) {
    }

    /** La compétence à reconnaître, et son dernier jour de validité s'il y en a un (US-582). */
    public record DemandeCompetence(UUID competence, LocalDate valideJusquau) {
    }

    /** Son agenda, ou celui d'un intervenant de ses équipes s'il est nommé. */
    @GetMapping("/agenda")
    public VuesDeLaPlanification.VueAgenda agenda(HttpServletRequest requete,
                                                  @RequestParam(required = false) ConsulterLAgenda.Etendue vue,
                                                  @RequestParam(required = false)
                                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jour,
                                                  @RequestParam(required = false) String intervenant) {
        ContexteAutorisation contexte = contexte(requete);
        return intervenant == null || intervenant.isBlank() ? agenda.monAgenda(contexte, vue, jour)
                : agenda.agendaDe(contexte, intervenant, vue, jour);
    }

    @GetMapping("/equipes")
    public List<VuesDeLaPlanification.VueEquipe> equipes(HttpServletRequest requete) {
        return agenda.equipes(contexte(requete));
    }

    @GetMapping("/equipes/{equipe}/agenda")
    public VuesDeLaPlanification.VueAgenda agendaDeLEquipe(HttpServletRequest requete, @PathVariable UUID equipe,
                                                           @RequestParam(required = false) ConsulterLAgenda.Etendue vue,
                                                           @RequestParam(required = false)
                                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jour) {
        return agenda.agendaDeLEquipe(contexte(requete), equipe, vue, jour);
    }

    /** Le lieu d'intervention par défaut d'un usager au jour dit : l'adresse de son milieu de vie (ADR-0172). */
    @GetMapping("/usagers/{usager}/lieu-par-defaut")
    public PlanifierLesInterventions.VueLieuParDefaut lieuParDefaut(HttpServletRequest requete,
                                                                    @PathVariable UUID usager,
                                                                    @RequestParam(required = false)
                                                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                                    LocalDate jour) {
        return planifier.lieuParDefaut(contexte(requete), usager, jour);
    }

    @PostMapping("/interventions")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDeLaPlanification.VueIntervention planifier(HttpServletRequest requete,
                                                           @RequestBody PlanifierLesInterventions.CommandeIntervention
                                                                   commande) {
        return planifier.planifier(contexte(requete), commande);
    }

    @PostMapping("/occurrences/{occurrence}/assignation")
    public VuesDeLaPlanification.VueAssignation assigner(HttpServletRequest requete, @PathVariable String occurrence,
                                                         @RequestBody AssignerLesIntervenants.CommandeAssignation
                                                                 commande) {
        return assigner.assigner(contexte(requete), occurrence, commande);
    }

    @PostMapping("/occurrences/{occurrence}/deplacement")
    public VuesDeLaPlanification.VueOccurrence deplacer(HttpServletRequest requete, @PathVariable String occurrence,
                                                        @RequestBody AssignerLesIntervenants.CommandeDeplacement
                                                                commande) {
        return assigner.deplacer(contexte(requete), occurrence, commande).occurrence();
    }

    @PostMapping("/occurrences/{occurrence}/annulation")
    public VuesDeLaPlanification.VueOccurrence annuler(HttpServletRequest requete, @PathVariable String occurrence,
                                                       @RequestBody DemandeMotif demande) {
        return planifier.annuler(contexte(requete), occurrence, demande.motif());
    }

    @GetMapping("/intervenants/{intervenant}/competences")
    public VuesDeLaPlanification.VueCompetences competences(HttpServletRequest requete,
                                                            @PathVariable String intervenant) {
        return competences.competencesDe(contexte(requete), intervenant);
    }

    @PostMapping("/intervenants/{intervenant}/competences")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDeLaPlanification.VueCompetences attribuer(HttpServletRequest requete, @PathVariable String intervenant,
                                                          @RequestBody DemandeCompetence demande) {
        return competences.attribuer(contexte(requete), intervenant, demande.competence(), demande.valideJusquau());
    }

    /** Le relevé des échéances des compétences de sa portée (US-582); sans {@code jours}, l'horizon de l'établissement. */
    @GetMapping("/competences/echeances")
    public VuesDeLaPlanification.VueEcheances echeances(HttpServletRequest requete,
                                                        @RequestParam(required = false) Integer jours) {
        return competences.echeances(contexte(requete), jours);
    }

    /** Le même relevé pour le tableur (US-582) : une ligne par échéance, cellules neutralisées. */
    @GetMapping(value = "/competences/echeances/csv", produces = "text/csv;charset=UTF-8")
    public void echeancesEnCsv(HttpServletRequest requete, HttpServletResponse reponse,
                               @RequestParam(required = false) Integer jours) throws IOException {
        VuesDeLaPlanification.VueEcheances releve = competences.echeances(contexte(requete), jours);
        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition",
                "attachment; filename=\"echeances-des-competences-%s.csv\"".formatted(releve.aujourdHui()));
        Writer sortie = reponse.getWriter();
        sortie.write(CsvSimple.ligne(List.of("intervenant", "competence", "valide_jusqu_au", "etat", "jours")));
        for (VuesDeLaPlanification.VueEcheance echeance : releve.echeances()) {
            sortie.write(CsvSimple.ligne(List.of(echeance.intervenant(), echeance.libelle(), echeance.valideJusquau(),
                    echeance.etat(), Long.toString(echeance.jours()))));
        }
        sortie.flush();
    }

    @DeleteMapping("/intervenants/{intervenant}/competences/{competence}")
    public VuesDeLaPlanification.VueCompetences retirer(HttpServletRequest requete, @PathVariable String intervenant,
                                                        @PathVariable String competence) {
        return competences.retirer(contexte(requete), intervenant, competence);
    }

    /**
     * 409 : des avertissements attendent un motif; 422 : un conflit bloque. Les conflits suivent, en clair, et
     * {@code derogeable} dit si la personne peut lever le blocage par une dérogation motivée (US-585).
     */
    @ExceptionHandler(AssignationRefusee.class)
    public ResponseEntity<ProblemDetail> enConflit(AssignationRefusee refus) {
        HttpStatus statut = refus.estBloquee() ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.CONFLICT;
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, refus.getMessage());
        probleme.setTitle(refus.estBloquee() ? "Assignation bloquée" : "Avertissements à accepter");
        probleme.setProperty("conflits", refus.conflits());
        probleme.setProperty("derogeable", refus.estDerogeable());
        return ResponseEntity.status(statut).body(probleme);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
