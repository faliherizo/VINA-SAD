package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.interfacage.GererLesChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Les changements de situation reçus des systèmes sources, et la décision de l'équipe (critère 5.4, ADR-0063). */
@RestController
@RequestMapping("/api/interfaces/changements-de-situation")
public class ChangementsDeSituationController {

    private final GererLesChangementsDeSituation gerer;
    private final FournisseurContexte fournisseurContexte;

    public ChangementsDeSituationController(GererLesChangementsDeSituation gerer,
                                            FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Écarter un changement : le motif est exigé. */
    public record DemandeEcart(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping
    public List<GererLesChangementsDeSituation.VueChangement> changements(HttpServletRequest requete,
            @RequestParam(defaultValue = "true") boolean aDecider) {
        return gerer.changements(fournisseurContexte.depuis(requete), aDecider);
    }

    @PostMapping("/{changement}/suspension")
    public GererLesChangementsDeSituation.VueChangement suspendre(HttpServletRequest requete,
            @PathVariable UUID changement, @RequestBody SuspendreLesServices.CommandeSuspension commande) {
        return gerer.suspendre(fournisseurContexte.depuis(requete), changement, commande);
    }

    /** Prendre acte de l'annulation par la source (US-465) : le motif est exigé. */
    @PostMapping("/{changement}/prise-en-acte")
    public GererLesChangementsDeSituation.VueChangement prendreActe(HttpServletRequest requete,
            @PathVariable UUID changement, @Valid @RequestBody DemandeEcart demande) {
        return gerer.prendreActe(fournisseurContexte.depuis(requete), changement, demande.motif());
    }

    @PostMapping("/{changement}/ecart")
    public GererLesChangementsDeSituation.VueChangement ecarter(HttpServletRequest requete,
            @PathVariable UUID changement, @Valid @RequestBody DemandeEcart demande) {
        return gerer.ecarter(fournisseurContexte.depuis(requete), changement, demande.motif());
    }
}
