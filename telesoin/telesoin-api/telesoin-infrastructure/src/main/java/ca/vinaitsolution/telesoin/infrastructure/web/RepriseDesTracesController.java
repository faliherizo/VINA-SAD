package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reprise des tracés manquants des plans de routes antérieurs au tracé (critère 6.3, ADR-0144) : un passage, un lot
 * borné, dans l'établissement de la personne qui détient {@code planification.traces.reconstituer}; le bilan dit ce
 * qui a été reconstitué, ce qui reste, ou qu'aucun service d'itinéraires n'est configuré.
 */
@RestController
@RequestMapping("/api/planification/routes/traces/reprise")
public class RepriseDesTracesController {

    private final ReconstituerLesTraces reprise;
    private final FournisseurContexte fournisseurContexte;

    public RepriseDesTracesController(ReconstituerLesTraces reprise, FournisseurContexte fournisseurContexte) {
        this.reprise = reprise;
        this.fournisseurContexte = fournisseurContexte;
    }

    @PostMapping
    public ReconstituerLesTraces.VueBilan reprendre(HttpServletRequest requete) {
        return reprise.reconstituer(fournisseurContexte.depuis(requete));
    }
}
