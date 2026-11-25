package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.interfacage.TraiterLesFaitsDICLSC;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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

/** Les faits reçus d'I-CLSC, et la décision de l'équipe (critère 19.8, ADR-0112). */
@RestController
@RequestMapping("/api/interfaces/iclsc/faits")
public class FaitsICLSCController {

    private final TraiterLesFaitsDICLSC traiter;
    private final FournisseurContexte fournisseurContexte;

    public FaitsICLSCController(TraiterLesFaitsDICLSC traiter, FournisseurContexte fournisseurContexte) {
        this.traiter = traiter;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le motif : facultatif pour accepter, exigé pour écarter (le domaine le vérifie). */
    public record Demande(@Size(max = 500) String motif) {
    }

    @GetMapping
    public List<TraiterLesFaitsDICLSC.VueFait> faits(HttpServletRequest requete,
            @RequestParam(defaultValue = "true") boolean aDecider) {
        return traiter.faits(fournisseurContexte.depuis(requete), aDecider);
    }

    @PostMapping("/{fait}/acceptation")
    public TraiterLesFaitsDICLSC.VueFait accepter(HttpServletRequest requete, @PathVariable UUID fait,
            @Valid @RequestBody Demande demande) {
        return traiter.accepter(fournisseurContexte.depuis(requete), fait, demande.motif());
    }

    @PostMapping("/{fait}/ecart")
    public TraiterLesFaitsDICLSC.VueFait ecarter(HttpServletRequest requete, @PathVariable UUID fait,
            @Valid @RequestBody Demande demande) {
        return traiter.ecarter(fournisseurContexte.depuis(requete), fait, demande.motif());
    }
}
