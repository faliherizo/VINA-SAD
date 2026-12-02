package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.travaux.ConsulterLesTravauxAnnonces;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Devis 14.8 (US-586, ADR-0187) — les travaux annoncés que le bandeau de l'application montre à toute personne
 * connectée : ceux de l'environnement servi qui touchent son établissement, dans les trente jours, et ceux en cours.
 */
@RestController
public class TravauxAnnoncesController {

    private final ConsulterLesTravauxAnnonces annonces;
    private final FournisseurContexte fournisseurContexte;

    public TravauxAnnoncesController(ConsulterLesTravauxAnnonces annonces, FournisseurContexte fournisseurContexte) {
        this.annonces = annonces;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/api/travaux-annonces")
    public List<ConsulterLesTravauxAnnonces.TravauxAnnonces> consulter(HttpServletRequest requete) {
        return annonces.consulter(fournisseurContexte.depuis(requete));
    }
}
