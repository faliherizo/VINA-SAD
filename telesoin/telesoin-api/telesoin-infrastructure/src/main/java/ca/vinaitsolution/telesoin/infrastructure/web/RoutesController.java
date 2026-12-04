package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.AppliquerLePlanDeRoutes;
import ca.vinaitsolution.telesoin.application.planification.AssignationRefusee;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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
 * Routes d'une équipe pour un jour (critères 6.1, 6.2, 6.3, 6.5, 6.6, 6.7; ADR-0062) : la dernière version du plan,
 * une nouvelle optimisation (relance ou réaffectation motivée), son application aux assignations, et les verrous du
 * répartiteur.
 */
@RestController
@RequestMapping("/api/planification/equipes/{equipe}/routes")
public class RoutesController {

    private final PlanifierLesRoutes routes;
    private final AppliquerLePlanDeRoutes application;
    private final FournisseurContexte fournisseurContexte;

    public RoutesController(PlanifierLesRoutes routes, AppliquerLePlanDeRoutes application,
                            FournisseurContexte fournisseurContexte) {
        this.routes = routes;
        this.application = application;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * Appliquer la dernière version du plan aux assignations (critère 6.5) : le motif de la réaffectation, sa
     * précision, le motif qui accepte les avertissements des contrôles, et la dérogation aux conflits bloquants
     * (US-585).
     */
    public record DemandeApplication(@NotNull LocalDate jour, UUID motif, @Size(max = 500) String precision,
                                     @Size(max = 512) String motifDAcceptation, boolean derogation) {
    }

    /** Une optimisation; un motif en fait une réaffectation (absence, urgence, imprévu). */
    public record DemandeOptimisation(@NotNull LocalDate jour, @Size(max = 500) String motif) {
    }

    /** La route d'un intervenant dans cet ordre, à la main (critère 6.2, ADR-0073), avec un motif facultatif. */
    public record DemandeModification(@NotNull LocalDate jour, @NotBlank String intervenant,
                                      @NotEmpty List<@NotNull UUID> ordre, @Size(max = 500) String motif) {
    }

    /** Verrouiller une intervention chez un intervenant de l'équipe; sans intervenant, la libérer. */
    public record DemandeVerrou(@NotNull UUID occurrence, String intervenant) {
    }

    @GetMapping
    public ResponseEntity<PlanifierLesRoutes.VuePlan> plan(HttpServletRequest requete, @PathVariable UUID equipe,
                                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                           LocalDate jour) {
        return routes.plan(fournisseurContexte.depuis(requete), equipe, jour).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/optimisation")
    @ResponseStatus(HttpStatus.CREATED)
    public PlanifierLesRoutes.VuePlan optimiser(HttpServletRequest requete, @PathVariable UUID equipe,
                                                @Valid @RequestBody DemandeOptimisation demande) {
        return routes.optimiser(fournisseurContexte.depuis(requete), equipe, demande.jour(), demande.motif());
    }

    @PostMapping("/application")
    public AppliquerLePlanDeRoutes.VueApplication appliquer(HttpServletRequest requete, @PathVariable UUID equipe,
                                                            @Valid @RequestBody DemandeApplication demande) {
        return application.appliquer(fournisseurContexte.depuis(requete), equipe,
                new AppliquerLePlanDeRoutes.CommandeApplication(demande.jour(), demande.motif(), demande.precision(),
                        demande.motifDAcceptation(), demande.derogation()));
    }

    @PostMapping("/modification")
    @ResponseStatus(HttpStatus.CREATED)
    public PlanifierLesRoutes.VuePlan modifier(HttpServletRequest requete, @PathVariable UUID equipe,
                                               @Valid @RequestBody DemandeModification demande) {
        return routes.modifier(fournisseurContexte.depuis(requete), equipe, demande.jour(), demande.intervenant(),
                demande.ordre(), demande.motif());
    }

    @PostMapping("/verrous")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verrouiller(HttpServletRequest requete, @PathVariable UUID equipe,
                            @Valid @RequestBody DemandeVerrou demande) {
        routes.verrouiller(fournisseurContexte.depuis(requete), equipe, demande.occurrence(), demande.intervenant());
    }

    /** 409 : des avertissements attendent un motif d'acceptation; 422 : un conflit bloque. Les conflits suivent. */
    @ExceptionHandler(AssignationRefusee.class)
    public ResponseEntity<ProblemDetail> enConflit(AssignationRefusee refus) {
        HttpStatus statut = refus.estBloquee() ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.CONFLICT;
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, refus.getMessage());
        probleme.setTitle(refus.estBloquee() ? "Application bloquée" : "Avertissements à accepter");
        probleme.setProperty("conflits", refus.conflits());
        return ResponseEntity.status(statut).body(probleme);
    }
}
