package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.interfacage.SuivreLesInterfaces;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Le tableau de suivi des interfaces et la reprise des messages (critères 19.5, 19.6 et 19.12, ADR-0063). */
@RestController
@RequestMapping("/api/interfaces")
public class InterfacesController {

    private final SuivreLesInterfaces suivre;
    private final FournisseurContexte fournisseurContexte;

    public InterfacesController(SuivreLesInterfaces suivre, FournisseurContexte fournisseurContexte) {
        this.suivre = suivre;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/suivi")
    public SuivreLesInterfaces.VueTableau tableau(HttpServletRequest requete,
                                                  @RequestParam(defaultValue = "7") int jours) {
        return suivre.tableau(fournisseurContexte.depuis(requete), jours);
    }

    @GetMapping("/messages")
    public List<SuivreLesInterfaces.VueMessage> messages(HttpServletRequest requete,
                                                         @RequestParam(required = false) String flux,
                                                         @RequestParam(required = false) StatutDeMessage statut,
                                                         @RequestParam(defaultValue = "7") int jours) {
        return suivre.messages(fournisseurContexte.depuis(requete), flux, statut, jours);
    }

    @GetMapping("/messages/{message}")
    public SuivreLesInterfaces.VueDetail message(HttpServletRequest requete, @PathVariable UUID message) {
        return suivre.message(fournisseurContexte.depuis(requete), message);
    }

    @GetMapping("/messages/{message}/contenu")
    public SuivreLesInterfaces.VueContenu contenu(HttpServletRequest requete, @PathVariable UUID message) {
        return suivre.contenu(fournisseurContexte.depuis(requete), message);
    }

    @PostMapping("/messages/{message}/reprise")
    public SuivreLesInterfaces.VueDetail reprendre(HttpServletRequest requete, @PathVariable UUID message) {
        return suivre.reprendre(fournisseurContexte.depuis(requete), message);
    }
}
