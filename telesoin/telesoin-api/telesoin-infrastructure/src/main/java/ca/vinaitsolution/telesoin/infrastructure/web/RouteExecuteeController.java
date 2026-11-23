package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Route exécutée d'une équipe pour un jour (critère 6.6; ADR-0070) : la dernière version du plan comparée aux visites
 * réellement faites, et les motifs des écarts.
 */
@RestController
@RequestMapping("/api/planification/equipes/{equipe}/routes/execution")
public class RouteExecuteeController {

    private final SuivreLaRouteExecutee suivre;
    private final FournisseurContexte fournisseurContexte;

    public RouteExecuteeController(SuivreLaRouteExecutee suivre, FournisseurContexte fournisseurContexte) {
        this.suivre = suivre;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le motif d'un écart (référentiel « motif-d-ecart-de-route ») pour une visite du plan du jour. */
    public record DemandeJustification(@NotNull LocalDate jour, @NotNull UUID occurrence, UUID motif,
                                       @Size(max = 600) String precision) {
    }

    @GetMapping
    public SuivreLaRouteExecutee.VueExecution executee(HttpServletRequest requete, @PathVariable UUID equipe,
                                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                       LocalDate jour) {
        return suivre.executee(fournisseurContexte.depuis(requete), equipe, jour);
    }

    @PostMapping("/justifications")
    public SuivreLaRouteExecutee.VueExecution justifier(HttpServletRequest requete, @PathVariable UUID equipe,
                                                        @Valid @RequestBody DemandeJustification demande) {
        return suivre.justifier(fournisseurContexte.depuis(requete), equipe, new SuivreLaRouteExecutee
                .CommandeJustification(demande.jour(), demande.occurrence(), demande.motif(), demande.precision()));
    }
}
