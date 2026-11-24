package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.servicerendu.RelierLesConsultations;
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

/** Les consultations consignées qui réalisent une occurrence planifiée (critère 5.8; ADR-0076). */
@RestController
@RequestMapping("/api/services-rendus/occurrences/{occurrence}/consultations")
public class ConsultationsDesOccurrencesController {

    private final RelierLesConsultations relier;
    private final FournisseurContexte fournisseurContexte;

    public ConsultationsDesOccurrencesController(RelierLesConsultations relier, FournisseurContexte fournisseurContexte) {
        this.relier = relier;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Relier cette consultation, tenue avec l'usager le jour de l'occurrence. */
    public record DemandeLiaison(@NotNull UUID consultation) {
    }

    @GetMapping
    public RelierLesConsultations.VueConsultationsDeLOccurrence consultations(HttpServletRequest requete,
                                                                              @PathVariable String occurrence) {
        return relier.consultations(fournisseurContexte.depuis(requete), occurrence);
    }

    @PostMapping
    public RelierLesConsultations.VueConsultationsDeLOccurrence relier(HttpServletRequest requete,
                                                                       @PathVariable String occurrence,
                                                                       @Valid @RequestBody DemandeLiaison demande) {
        return relier.relier(fournisseurContexte.depuis(requete), occurrence, demande.consultation());
    }
}
