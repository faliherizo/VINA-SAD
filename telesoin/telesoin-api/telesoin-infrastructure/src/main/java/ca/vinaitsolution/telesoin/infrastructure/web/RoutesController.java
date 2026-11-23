package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
 * une nouvelle optimisation (relance ou réaffectation motivée), et les verrous du répartiteur.
 */
@RestController
@RequestMapping("/api/planification/equipes/{equipe}/routes")
public class RoutesController {

    private final PlanifierLesRoutes routes;
    private final FournisseurContexte fournisseurContexte;

    public RoutesController(PlanifierLesRoutes routes, FournisseurContexte fournisseurContexte) {
        this.routes = routes;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Une optimisation; un motif en fait une réaffectation (absence, urgence, imprévu). */
    public record DemandeOptimisation(@NotNull LocalDate jour, @Size(max = 500) String motif) {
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

    @PostMapping("/verrous")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verrouiller(HttpServletRequest requete, @PathVariable UUID equipe,
                            @Valid @RequestBody DemandeVerrou demande) {
        routes.verrouiller(fournisseurContexte.depuis(requete), equipe, demande.occurrence(), demande.intervenant());
    }
}
