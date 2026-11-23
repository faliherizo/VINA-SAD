package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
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

/** La file des doublons d'usagers : fusionner, écarter, annuler une fusion (critère 19.7, ADR-0065). */
@RestController
@RequestMapping("/api/registre-usagers/doublons")
public class DoublonsDUsagersController {

    private final GererLesDoublonsDUsagers gerer;
    private final FournisseurContexte fournisseurContexte;

    public DoublonsDUsagersController(GererLesDoublonsDUsagers gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Toute décision est motivée. */
    public record DemandeDecision(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping
    public List<GererLesDoublonsDUsagers.VueDoublon> doublons(HttpServletRequest requete,
                                                              @RequestParam(defaultValue = "true") boolean aDecider) {
        return gerer.doublons(fournisseurContexte.depuis(requete), aDecider);
    }

    @PostMapping("/{doublon}/fusion")
    public GererLesDoublonsDUsagers.VueDoublon fusionner(HttpServletRequest requete, @PathVariable UUID doublon,
                                                         @Valid @RequestBody DemandeDecision demande) {
        return gerer.fusionner(fournisseurContexte.depuis(requete), doublon, demande.motif());
    }

    @PostMapping("/{doublon}/ecart")
    public GererLesDoublonsDUsagers.VueDoublon ecarter(HttpServletRequest requete, @PathVariable UUID doublon,
                                                       @Valid @RequestBody DemandeDecision demande) {
        return gerer.ecarter(fournisseurContexte.depuis(requete), doublon, demande.motif());
    }

    @PostMapping("/{doublon}/annulation")
    public GererLesDoublonsDUsagers.VueDoublon annuler(HttpServletRequest requete, @PathVariable UUID doublon,
                                                       @Valid @RequestBody DemandeDecision demande) {
        return gerer.annuler(fournisseurContexte.depuis(requete), doublon, demande.motif());
    }
}
