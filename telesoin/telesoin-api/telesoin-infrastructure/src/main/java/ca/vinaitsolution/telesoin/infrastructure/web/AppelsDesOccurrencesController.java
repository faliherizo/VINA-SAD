package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.servicerendu.RelierLesAppels;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les appels qui réalisent une occurrence planifiée (critère 5.8; ADR-0074). */
@RestController
@RequestMapping("/api/services-rendus/occurrences/{occurrence}/appels")
public class AppelsDesOccurrencesController {

    private final RelierLesAppels relier;
    private final FournisseurContexte fournisseurContexte;

    public AppelsDesOccurrencesController(RelierLesAppels relier, FournisseurContexte fournisseurContexte) {
        this.relier = relier;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Relier cet appel, tenu avec l'usager le jour de l'occurrence. */
    public record DemandeLiaison(@NotNull UUID appel) {
    }

    @GetMapping
    public RelierLesAppels.VueAppelsDeLOccurrence appels(HttpServletRequest requete, @PathVariable String occurrence) {
        return relier.appels(fournisseurContexte.depuis(requete), occurrence);
    }

    @PostMapping
    public RelierLesAppels.VueAppelsDeLOccurrence relier(HttpServletRequest requete, @PathVariable String occurrence,
                                                         @Valid @RequestBody DemandeLiaison demande) {
        return relier.relier(fournisseurContexte.depuis(requete), occurrence, demande.appel());
    }
}
