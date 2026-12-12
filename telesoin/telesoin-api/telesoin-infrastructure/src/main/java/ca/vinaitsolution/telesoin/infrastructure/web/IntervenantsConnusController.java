package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.IntervenantsConnus;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Suggestions du personnel de l'établissement, dès trois caractères (US-635, ADR-0239). Le droit se décide dans le
 * cas d'utilisation; la porte du transport admet toute personne authentifiée sur {@code /api/organisation/**}.
 */
@RestController
@RequestMapping("/api/organisation/intervenants-connus")
public class IntervenantsConnusController {

    private final IntervenantsConnus intervenantsConnus;
    private final FournisseurContexte fournisseurContexte;

    public IntervenantsConnusController(IntervenantsConnus intervenantsConnus,
                                        FournisseurContexte fournisseurContexte) {
        this.intervenantsConnus = intervenantsConnus;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Dix intervenants actifs au plus; une saisie de moins de trois caractères ne rend rien. */
    @GetMapping
    public List<IntervenantsConnus.IntervenantPropose> chercher(HttpServletRequest requete,
                                                               @RequestParam(required = false) String saisie) {
        return intervenantsConnus.chercher(fournisseurContexte.depuis(requete), saisie);
    }
}
