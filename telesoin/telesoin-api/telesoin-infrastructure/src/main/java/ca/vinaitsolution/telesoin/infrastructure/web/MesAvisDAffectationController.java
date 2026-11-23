package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.ConsulterMesAvisDAffectation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les avis d'affectation de l'intervenant connecté et leur prise de connaissance (critère 6.5, ADR-0069). */
@RestController
@RequestMapping("/api/planification/mes-avis-d-affectation")
public class MesAvisDAffectationController {

    private final ConsulterMesAvisDAffectation avis;
    private final FournisseurContexte fournisseurContexte;

    public MesAvisDAffectationController(ConsulterMesAvisDAffectation avis, FournisseurContexte fournisseurContexte) {
        this.avis = avis;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public List<ConsulterMesAvisDAffectation.VueAvis> mesAvis(HttpServletRequest requete) {
        return avis.mesAvis(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/{identifiant}/prise-de-connaissance")
    public ConsulterMesAvisDAffectation.VueAvis prendreConnaissance(HttpServletRequest requete,
                                                                    @PathVariable UUID identifiant) {
        return avis.prendreConnaissance(fournisseurContexte.depuis(requete), identifiant);
    }
}
