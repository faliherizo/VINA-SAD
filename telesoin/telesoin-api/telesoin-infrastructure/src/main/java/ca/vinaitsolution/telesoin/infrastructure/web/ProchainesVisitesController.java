package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.ConsulterMesProchainesVisites;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les prochaines visites de la personne suivie, dans son espace (US-594, maquette M11; Devis 5.8; écart E-M1) : jour,
 * heure approximative, durée, service, mode et métier — sans adresse ni nom de l'intervenante. La personne elle-même et
 * son proche consenti la lisent; c'est la portée du dossier qui tranche, à partir des consentements en base.
 */
@RestController
@RequestMapping("/api/espace-usager")
public class ProchainesVisitesController {

    private final ConsulterMesProchainesVisites prochainesVisites;
    private final FournisseurContexte fournisseurContexte;

    public ProchainesVisitesController(ConsulterMesProchainesVisites prochainesVisites,
                                       FournisseurContexte fournisseurContexte) {
        this.prochainesVisites = prochainesVisites;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/{identifiantUsager}/prochaines-visites")
    public List<ConsulterMesProchainesVisites.ProchaineVisite> prochainesVisites(HttpServletRequest requete,
                                                                                @PathVariable UUID identifiantUsager) {
        return prochainesVisites.pourLaPersonne(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager));
    }
}
