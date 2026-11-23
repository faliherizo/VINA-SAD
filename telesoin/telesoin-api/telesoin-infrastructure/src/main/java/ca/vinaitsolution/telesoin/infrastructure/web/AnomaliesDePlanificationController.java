package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.SignalerLesAnomaliesDePlanification;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Les anomalies de planification d'une équipe, signalées à ses responsables (critère 6.7; ADR-0072). */
@RestController
@RequestMapping("/api/planification/equipes/{equipe}/anomalies")
public class AnomaliesDePlanificationController {

    private final SignalerLesAnomaliesDePlanification signaler;
    private final FournisseurContexte fournisseurContexte;

    public AnomaliesDePlanificationController(SignalerLesAnomaliesDePlanification signaler,
                                              FournisseurContexte fournisseurContexte) {
        this.signaler = signaler;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public SignalerLesAnomaliesDePlanification.VueAnomalies anomalies(
            HttpServletRequest requete, @PathVariable UUID equipe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return signaler.anomalies(fournisseurContexte.depuis(requete), equipe, du, au);
    }
}
